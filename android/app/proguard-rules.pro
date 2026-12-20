-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.cinevault.tv.model.** { *; }
-keep,includedescriptorclasses class com.cinevault.tv.network.** { *; }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-keepclassmembers class com.pierfrancescosoffritti.** { *; }

# Media3 FFmpeg audio decoder extension (reflection from DefaultRenderersFactory & JNI from libffmpegJNI.so)
-keep class androidx.media3.decoder.ffmpeg.FfmpegLibrary { *; }
-keep,includedescriptorclasses class androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer {
    <init>(...);
    *;
}
-keep,includedescriptorclasses class androidx.media3.decoder.ffmpeg.FfmpegAudioDecoder {
    native <methods>;
    java.nio.ByteBuffer growOutputBuffer(androidx.media3.decoder.SimpleDecoderOutputBuffer, int);
    *;
}
-keep class androidx.media3.decoder.ffmpeg.FfmpegDecoderException { *; }
-keep class androidx.media3.decoder.SimpleDecoderOutputBuffer { *; }
-dontwarn androidx.media3.decoder.ffmpeg.**

# libass ASS/SSA subtitle renderer (reflective lookup for AssHandler & AssSubtitleView)
-keep class io.github.peerless2012.ass.** { *; }
-dontwarn io.github.peerless2012.ass.**


