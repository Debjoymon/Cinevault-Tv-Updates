#!/usr/bin/env bash
set -euo pipefail

# Builds the AndroidX Media3 FFmpeg audio decoder AAR matching the app's Media3 version.
# Output: android/app/libs/lib-decoder-ffmpeg-release.aar (arm64-v8a and armeabi-v7a only).
#
# Environment flags:
#   ENABLE_EXTRA_AUDIO_DECODERS=true   Also enable dca (DTS) and truehd decoders (default: false -> ac3 eac3 only)
#   MEDIA3_VERSION=1.8.0               Must match media3Version in android/app/build.gradle.kts
#   FFMPEG_BRANCH=release/6.0          FFmpeg LGPLv2.1 branch
#   NDK_VERSION=26.1.10909125          Android NDK version to use
#   CMAKE_VERSION=3.22.1               Android SDK CMake version to use
#   MIN_API=24                         Must match or be <= minSdk in android/app/build.gradle.kts
#   WORK_DIR=.ffmpeg-build             Temporary checkout/build directory

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

MEDIA3_VERSION="${MEDIA3_VERSION:-1.8.0}"
FFMPEG_BRANCH="${FFMPEG_BRANCH:-release/6.0}"
NDK_VERSION="${NDK_VERSION:-26.1.10909125}"
CMAKE_VERSION="${CMAKE_VERSION:-3.22.1}"
MIN_API="${MIN_API:-24}"
ENABLE_EXTRA_AUDIO_DECODERS="${ENABLE_EXTRA_AUDIO_DECODERS:-false}"
WORK_DIR="${WORK_DIR:-${REPO_ROOT}/.ffmpeg-build}"
OUTPUT_AAR="${REPO_ROOT}/android/app/libs/lib-decoder-ffmpeg-release.aar"

ANDROID_SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "${ANDROID_SDK_DIR}" || ! -d "${ANDROID_SDK_DIR}" ]]; then
    echo "Error: Set ANDROID_HOME (or ANDROID_SDK_ROOT) to your Android SDK path." >&2
    exit 1
fi

NDK_PATH="${NDK_PATH:-${ANDROID_SDK_DIR}/ndk/${NDK_VERSION}}"
if [[ ! -d "${NDK_PATH}" && -n "${ANDROID_NDK_HOME:-}" && -d "${ANDROID_NDK_HOME}" ]]; then
    NDK_PATH="${ANDROID_NDK_HOME}"
fi
if [[ ! -d "${NDK_PATH}" ]]; then
    echo "Error: Android NDK not found at ${NDK_PATH}." >&2
    echo "Install it with: sdkmanager \"ndk;${NDK_VERSION}\" \"cmake;${CMAKE_VERSION}\"" >&2
    exit 1
fi

if [[ -z "${HOST_PLATFORM:-}" ]]; then
    case "$(uname -s)" in
        Linux) HOST_PLATFORM="linux-x86_64" ;;
        Darwin) HOST_PLATFORM="darwin-x86_64" ;;
        *)
            echo "Error: Unsupported host OS $(uname -s). Set HOST_PLATFORM explicitly." >&2
            exit 1
            ;;
    esac
fi

ENABLED_DECODERS=(ac3 eac3)
if [[ "${ENABLE_EXTRA_AUDIO_DECODERS}" == "true" ]]; then
    ENABLED_DECODERS+=(dca truehd)
fi

echo "==> Media3 version : ${MEDIA3_VERSION}"
echo "==> FFmpeg branch  : ${FFMPEG_BRANCH} (LGPLv2.1 only, no GPL/nonfree)"
echo "==> NDK path       : ${NDK_PATH}"
echo "==> Host platform  : ${HOST_PLATFORM}"
echo "==> Min Android API: ${MIN_API}"
echo "==> Decoders       : ${ENABLED_DECODERS[*]}"
echo "==> Target ABIs    : arm64-v8a armeabi-v7a"

rm -rf "${WORK_DIR}"
mkdir -p "${WORK_DIR}"

MEDIA3_DIR="${WORK_DIR}/media3"
echo "==> Cloning androidx/media tag ${MEDIA3_VERSION}..."
git clone --depth 1 --branch "${MEDIA3_VERSION}" https://github.com/androidx/media.git "${MEDIA3_DIR}"

FFMPEG_MODULE_PATH="${MEDIA3_DIR}/libraries/decoder_ffmpeg/src/main"
echo "==> Cloning FFmpeg branch ${FFMPEG_BRANCH}..."
git clone --depth 1 --branch "${FFMPEG_BRANCH}" https://github.com/FFmpeg/FFmpeg.git "${FFMPEG_MODULE_PATH}/jni/ffmpeg"

BUILD_SCRIPT="${FFMPEG_MODULE_PATH}/jni/build_ffmpeg.sh"
echo "==> Patching Media3 build_ffmpeg.sh for LGPL-only flags and ARM-only ABIs..."
python3 - "${BUILD_SCRIPT}" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
text = path.read_text()

if "--disable-everything" in text:
    text = text.replace("--disable-everything", "--disable-everything --disable-gpl --disable-nonfree", 1)
else:
    text = text.replace("--enable-static", "--enable-static --disable-gpl --disable-nonfree", 1)

if "--disable-gpl" not in text:
    raise SystemExit("Failed to inject --disable-gpl --disable-nonfree into build_ffmpeg.sh")

lines = text.splitlines(keepends=True)
out = []
skip = False
for i, line in enumerate(lines):
    stripped = line.strip()
    if stripped.startswith("./configure"):
        end = i
        while end < len(lines) and lines[end].rstrip().endswith("\\"):
            end += 1
        cmd = "".join(lines[i : end + 1])
        if "android-libs/x86" in cmd:
            skip = True
    if not skip:
        out.append(line)
    elif stripped == "make clean" or stripped.endswith("make clean"):
        skip = False

result = "".join(out)
for required in ("android-libs/armeabi-v7a", "android-libs/arm64-v8a"):
    if required not in result:
        raise SystemExit(f"Expected {required} block missing after patching build_ffmpeg.sh")
if "android-libs/x86" in result:
    raise SystemExit("Failed to strip x86/x86_64 blocks from build_ffmpeg.sh")

path.write_text(result)
PY

chmod +x "${BUILD_SCRIPT}" "${MEDIA3_DIR}/gradlew"

echo "==> Compiling FFmpeg static libraries for armeabi-v7a and arm64-v8a..."
"${BUILD_SCRIPT}" \
    "${FFMPEG_MODULE_PATH}" \
    "${NDK_PATH}" \
    "${HOST_PLATFORM}" \
    "${MIN_API}" \
    "${ENABLED_DECODERS[@]}"

for abi in armeabi-v7a arm64-v8a; do
    for lib in libavcodec.a libavutil.a libswresample.a; do
        lib_path="${FFMPEG_MODULE_PATH}/jni/ffmpeg/android-libs/${abi}/${lib}"
        if [[ ! -f "${lib_path}" ]]; then
            echo "Error: Expected FFmpeg static library missing: ${lib_path}" >&2
            exit 1
        fi
    done
done

printf 'sdk.dir=%s\n' "${ANDROID_SDK_DIR}" > "${MEDIA3_DIR}/local.properties"

cat >> "${MEDIA3_DIR}/libraries/decoder_ffmpeg/build.gradle" <<EOF

android {
    ndkVersion = "${NDK_VERSION}"
    defaultConfig {
        minSdk = ${MIN_API}
        ndk {
            abiFilters.clear()
            abiFilters.addAll(["arm64-v8a", "armeabi-v7a"])
        }
    }
    externalNativeBuild {
        cmake {
            version = "${CMAKE_VERSION}"
        }
    }
}
EOF

echo "==> Building :lib-decoder-ffmpeg:assembleRelease..."
(
    cd "${MEDIA3_DIR}"
    ANDROID_HOME="${ANDROID_SDK_DIR}" ./gradlew :lib-decoder-ffmpeg:assembleRelease --no-daemon
)

BUILT_AAR="$(find "${MEDIA3_DIR}/libraries/decoder_ffmpeg" -name "lib-decoder-ffmpeg-release.aar" -type f | head -n 1 || true)"
if [[ -z "${BUILT_AAR}" || ! -f "${BUILT_AAR}" ]]; then
    echo "Error: Could not find built lib-decoder-ffmpeg-release.aar" >&2
    exit 1
fi

mkdir -p "$(dirname "${OUTPUT_AAR}")"
cp "${BUILT_AAR}" "${OUTPUT_AAR}"

python3 - "${OUTPUT_AAR}" <<'PY'
import sys, zipfile

aar_path = sys.argv[1]
with zipfile.ZipFile(aar_path) as zf:
    names = zf.namelist()

required = [
    "jni/arm64-v8a/libffmpegJNI.so",
    "jni/armeabi-v7a/libffmpegJNI.so",
]
for item in required:
    if item not in names:
        raise SystemExit(f"Missing {item} inside {aar_path}")

forbidden = [n for n in names if n.startswith("jni/x86")]
if forbidden:
    raise SystemExit(f"Unexpected x86 binaries inside {aar_path}: {forbidden}")

print("Verified native libraries in AAR:")
for n in sorted(n for n in names if n.startswith("jni/")):
    print(f"  - {n}")
PY

echo "==> Saved FFmpeg decoder AAR to ${OUTPUT_AAR}"
