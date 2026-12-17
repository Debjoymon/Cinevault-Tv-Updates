package com.cinevault.tv.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.BindException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@Serializable
data class SetupAddonInfo(
    val installKey: String,
    val name: String,
    val version: String
)

data class CompanionServerState(
    val isStarting: Boolean = false,
    val isRunning: Boolean = false,
    val url: String? = null,
    val fallbackUrls: List<String> = emptyList(),
    val boundPort: Int? = null,
    val pin: String = "",
    val lastEventMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Lightweight local HTTP server for TV companion setup so users can scan a QR code
 * from their phone on the same Wi-Fi, verify a random PIN, and configure their TMDB key
 * or Stremio addons.
 */
class CompanionSetupServer(
    private val context: Context? = null,
    private val onSetTmdbKey: suspend (String) -> Unit,
    private val onHasTmdbKey: () -> Boolean = { false },
    private val onGetAddons: () -> List<SetupAddonInfo> = { emptyList() },
    private val onValidateAddon: suspend (String) -> String = { "Manifest validated." },
    private val onInstallAddon: suspend (String) -> String,
    private val onRemoveAddon: suspend (String) -> Boolean = { false }
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.e(TAG, "Unhandled server coroutine error: ${throwable.javaClass.simpleName}", throwable)
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val lifecycleMutex = Mutex()
    private val secureRandom = SecureRandom()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    private var shouldBeRunning = false

    @Volatile
    private var activePrimaryIp: String? = null

    private val failedPinAttempts = AtomicInteger(0)
    private val pinLockedUntilMillis = AtomicLong(0L)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(CompanionServerState())
    val state: StateFlow<CompanionServerState> = _state.asStateFlow()

    @Serializable
    private data class PinPayload(val pin: String = "")

    @Serializable
    private data class KeyPayload(val key: String = "", val pin: String = "")

    @Serializable
    private data class AddonPayload(val url: String = "", val pin: String = "")

    @Serializable
    private data class RemoveAddonPayload(val installKey: String = "", val pin: String = "")

    @Serializable
    private data class ApiResponse(
        val ok: Boolean,
        val message: String,
        val hasTmdbKey: Boolean? = null,
        val addons: List<SetupAddonInfo>? = null
    )

    fun start() {
        shouldBeRunning = true
        scope.launch {
            lifecycleMutex.withLock {
                if (serverSocket?.isClosed == false && _state.value.isRunning) return@withLock
                startLocked(previousMessage = null)
            }
        }
    }

    fun restart() {
        shouldBeRunning = true
        scope.launch {
            lifecycleMutex.withLock {
                stopLocked(lastEventMessage = null)
                startLocked(previousMessage = null)
            }
        }
    }

    /**
     * Keeps the server alive across TV sleep/wake cycles. If the socket closed or the
     * device received a new LAN IP while asleep, it rebinds automatically.
     */
    fun refreshIfActive() {
        if (!shouldBeRunning) return
        scope.launch {
            lifecycleMutex.withLock {
                if (!shouldBeRunning) return@withLock
                val socketClosed = serverSocket == null || serverSocket?.isClosed == true
                val currentIp = findLocalIpv4Addresses().firstOrNull()
                if (socketClosed || currentIp != activePrimaryIp) {
                    Log.i(TAG, "Refreshing server after resume (socketClosed=$socketClosed, ipChanged=${currentIp != activePrimaryIp})")
                    stopLocked(lastEventMessage = null)
                    startLocked(previousMessage = null)
                }
            }
        }
    }

    fun stop(lastEventMessage: String? = null) {
        shouldBeRunning = false
        scope.launch {
            lifecycleMutex.withLock {
                stopLocked(lastEventMessage)
            }
        }
    }

    fun release() {
        shouldBeRunning = false
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activePrimaryIp = null
        _state.value = CompanionServerState(isRunning = false)
        scope.cancel()
        Log.i(TAG, "Server released")
    }

    private fun startLocked(previousMessage: String?) {
        _state.value = CompanionServerState(isStarting = true, isRunning = false)
        Log.i(TAG, "Starting setup server")

        val addresses = findLocalIpv4Addresses()
        val primaryIp = addresses.firstOrNull()
        if (primaryIp == null) {
            val msg = "No local Wi-Fi or Ethernet IPv4 address found. Connect this TV to Wi-Fi or Ethernet and try again."
            _state.value = CompanionServerState(isRunning = false, errorMessage = msg)
            Log.e(TAG, "Start failed: no local LAN IPv4 interface found")
            return
        }

        val generatedPin = String.format(Locale.US, "%04d", secureRandom.nextInt(10_000))
        failedPinAttempts.set(0)
        pinLockedUntilMillis.set(0L)

        var boundSocket: ServerSocket? = null
        var boundPort = -1
        var lastBindError: Exception? = null
        val portsToTry = (8080..8090) + (8787..8790)

        for (port in portsToTry) {
            val candidate = ServerSocket()
            try {
                candidate.reuseAddress = true
                candidate.bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), port), 50)
                boundSocket = candidate
                boundPort = port
                break
            } catch (e: BindException) {
                lastBindError = e
                runCatching { candidate.close() }
                Log.w(TAG, "Port $port already in use")
            } catch (e: Exception) {
                lastBindError = e
                runCatching { candidate.close() }
                Log.w(TAG, "Failed to bind port $port: ${e.javaClass.simpleName}", e)
            }
        }

        if (boundSocket == null || boundPort == -1) {
            val detail = lastBindError?.message?.takeIf { it.isNotBlank() } ?: "All candidate ports (8080-8090) are busy."
            val msg = "Could not start setup server: $detail"
            _state.value = CompanionServerState(isRunning = false, errorMessage = msg)
            Log.e(TAG, "Start failed: unable to bind any port", lastBindError)
            return
        }

        serverSocket = boundSocket
        activePrimaryIp = primaryIp
        val primaryUrl = "http://$primaryIp:$boundPort"
        val fallbackUrls = addresses.drop(1).map { "http://$it:$boundPort" }

        _state.value = CompanionServerState(
            isStarting = false,
            isRunning = true,
            url = primaryUrl,
            fallbackUrls = fallbackUrls,
            boundPort = boundPort,
            pin = generatedPin,
            lastEventMessage = previousMessage,
            errorMessage = null
        )
        Log.i(TAG, "Server bound to 0.0.0.0:$boundPort (primary=$primaryUrl, fallbacks=${fallbackUrls.size})")

        val activeSocket = boundSocket
        acceptJob = scope.launch {
            while (isActive && !activeSocket.isClosed) {
                val client = try {
                    activeSocket.accept()
                } catch (e: Exception) {
                    if (!activeSocket.isClosed && isActive) {
                        Log.w(TAG, "Accept error: ${e.javaClass.simpleName}", e)
                    }
                    break
                }
                launch { handleClient(client, generatedPin) }
            }
        }
    }

    private suspend fun stopLocked(lastEventMessage: String?) {
        val job = acceptJob
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activePrimaryIp = null
        if (job != null) {
            runCatching { job.cancelAndJoin() }
        }
        _state.value = CompanionServerState(
            isRunning = false,
            lastEventMessage = lastEventMessage
        )
        Log.i(TAG, "Server stopped")
    }

    private fun isPrivateLanAddress(address: InetAddress?): Boolean {
        address ?: return false
        if (address.isLoopbackAddress) return true
        val ipv4Bytes: ByteArray? = when (address) {
            is Inet4Address -> address.address
            is Inet6Address -> {
                val raw = address.address
                val isV4Mapped = raw.size == 16 &&
                    (0..9).all { raw[it].toInt() == 0 } &&
                    (raw[10].toInt() and 0xFF) == 0xFF &&
                    (raw[11].toInt() and 0xFF) == 0xFF
                if (isV4Mapped) raw.copyOfRange(12, 16) else null
            }
            else -> null
        }
        if (ipv4Bytes == null || ipv4Bytes.size != 4) return false
        val b0 = ipv4Bytes[0].toInt() and 0xFF
        val b1 = ipv4Bytes[1].toInt() and 0xFF
        return b0 == 10 ||
            (b0 == 172 && b1 in 16..31) ||
            (b0 == 192 && b1 == 168)
    }

    private fun verifyPin(submittedPin: String, expectedPin: String): Int {
        val now = System.currentTimeMillis()
        if (now < pinLockedUntilMillis.get()) {
            return 429
        }
        val expectedBytes = expectedPin.toByteArray(StandardCharsets.UTF_8)
        val submittedBytes = submittedPin.trim().toByteArray(StandardCharsets.UTF_8)
        if (MessageDigest.isEqual(submittedBytes, expectedBytes)) {
            failedPinAttempts.set(0)
            return 200
        }
        val attempts = failedPinAttempts.incrementAndGet()
        if (attempts >= MAX_PIN_ATTEMPTS) {
            pinLockedUntilMillis.set(now + PIN_LOCKOUT_MS)
            failedPinAttempts.set(0)
            Log.w(TAG, "Too many wrong PIN attempts; temporarily locked for 30s")
            return 429
        }
        return 401
    }

    private fun isSafeAddonUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.code < 0x20 }) return false
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("javascript:") || lower.startsWith("data:") ||
            lower.startsWith("file:") || lower.startsWith("vbscript:") || lower.startsWith("content:")
        ) {
            return false
        }
        val schemeSep = trimmed.indexOf("://")
        if (schemeSep != -1) {
            val scheme = lower.substring(0, schemeSep)
            if (scheme != "http" && scheme != "https" && scheme != "stremio") return false
        }
        val normalized = AddonService.normalizeManifestURL(trimmed)?.first ?: return false
        val host = runCatching { java.net.URI(normalized).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        if (host == "localhost" || host == "0.0.0.0" || host == "::1" || host == "[::1]") return false
        if (host.startsWith("127.") || host.startsWith("169.254.")) return false
        return true
    }

    private suspend fun handleClient(socket: Socket, currentPin: String) {
        var shouldStopAfterResponse = false
        try {
            socket.use { client ->
                client.soTimeout = 10_000
                if (!isPrivateLanAddress(client.inetAddress)) {
                    Log.w(TAG, "Rejected non-LAN request -> 403")
                    writeHttpResponse(client, 403, "text/plain; charset=utf-8", "Forbidden: local network only.")
                    return
                }

                val input = BufferedInputStream(client.getInputStream())
                val headerBytes = ByteArrayOutputStream()
                var matched = 0
                while (true) {
                    val b = input.read()
                    if (b == -1) break
                    headerBytes.write(b)
                    matched = when {
                        matched == 0 && b == '\r'.code -> 1
                        matched == 1 && b == '\n'.code -> 2
                        matched == 2 && b == '\r'.code -> 3
                        matched == 3 && b == '\n'.code -> 4
                        b == '\r'.code -> 1
                        else -> 0
                    }
                    if (matched == 4 || headerBytes.size() > MAX_HEADER_BYTES) break
                }

                if (headerBytes.size() == 0) return // Speculative browser preconnect closed quietly
                if (headerBytes.size() > MAX_HEADER_BYTES) {
                    Log.w(TAG, "Header too large -> 431")
                    writeHttpResponse(client, 431, "text/plain; charset=utf-8", "Request header fields too large.")
                    return
                }

                val headerText = String(headerBytes.toByteArray(), StandardCharsets.UTF_8)
                val lines = headerText.split("\r\n")
                val requestLine = lines.firstOrNull().orEmpty().trim()
                if (requestLine.isEmpty()) return

                val parts = requestLine.split(" ")
                val method = parts.getOrNull(0)?.uppercase(Locale.US) ?: ""
                val rawPath = parts.getOrNull(1).orEmpty()
                val path = rawPath.substringBefore("?").ifEmpty { "/" }

                val headers = HashMap<String, String>()
                for (line in lines.drop(1)) {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase(Locale.US)] = line.substring(idx + 1).trim()
                    }
                }

                // Reject cross-origin POST requests to prevent other browser tabs from calling local endpoints
                val origin = headers["origin"]
                val host = headers["host"]
                if (method == "POST" && !origin.isNullOrBlank() && !host.isNullOrBlank()) {
                    val normalizedOrigin = origin.trim().removeSuffix("/")
                    if (!normalizedOrigin.equals("http://$host", ignoreCase = true)) {
                        Log.w(TAG, "$method $path rejected cross-origin -> 403")
                        writeJsonResponse(client, 403, ApiResponse(false, "Cross-origin requests are not allowed."))
                        return
                    }
                }

                val declaredLength = headers["content-length"]?.toIntOrNull() ?: 0
                if (declaredLength < 0 || declaredLength > MAX_BODY_BYTES) {
                    Log.w(TAG, "$method $path payload too large -> 413")
                    writeJsonResponse(client, 413, ApiResponse(false, "Request body is too large."))
                    return
                }

                if (headers["expect"]?.equals("100-continue", ignoreCase = true) == true) {
                    client.getOutputStream().write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                    client.getOutputStream().flush()
                }

                val bodyBytes = ByteArray(declaredLength)
                var totalRead = 0
                while (totalRead < declaredLength) {
                    val read = input.read(bodyBytes, totalRead, declaredLength - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                val bodyString = String(bodyBytes, 0, totalRead, StandardCharsets.UTF_8)

                val statusCode: Int = when {
                    (method == "GET" || method == "HEAD") && (path == "/" || path == "/index.html") -> {
                        val html = companionHtmlPage()
                        writeHttpResponse(client, 200, "text/html; charset=utf-8", html, headOnly = method == "HEAD")
                        200
                    }
                    (method == "GET" || method == "HEAD") && path == "/favicon.ico" -> {
                        writeHttpResponse(client, 204, "image/x-icon", "", headOnly = true)
                        204
                    }
                    method == "POST" && path == "/api/status" -> {
                        val payload = runCatching { json.decodeFromString<PinPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    writeJsonResponse(
                                        client,
                                        200,
                                        ApiResponse(
                                            ok = true,
                                            message = "Connected to TV.",
                                            hasTmdbKey = onHasTmdbKey(),
                                            addons = onGetAddons()
                                        )
                                    )
                                    200
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    method == "POST" && path == "/api/tmdb" -> {
                        val payload = runCatching { json.decodeFromString<KeyPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    val key = payload.key.trim()
                                    if (key.isEmpty()) {
                                        writeJsonResponse(client, 400, ApiResponse(false, "Enter a TMDB API key."))
                                        400
                                    } else {
                                        onSetTmdbKey(key)
                                        _state.update { it.copy(lastEventMessage = "TMDB API key saved from phone.") }
                                        writeJsonResponse(
                                            client,
                                            200,
                                            ApiResponse(ok = true, message = "TMDB API key saved on TV.", hasTmdbKey = true)
                                        )
                                        200
                                    }
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    method == "POST" && path == "/api/addon/validate" -> {
                        val payload = runCatching { json.decodeFromString<AddonPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    val addonUrl = payload.url.trim()
                                    if (!isSafeAddonUrl(addonUrl)) {
                                        writeJsonResponse(client, 400, ApiResponse(false, "Enter a valid http://, https://, or stremio:// manifest URL."))
                                        400
                                    } else {
                                        try {
                                            val msg = onValidateAddon(addonUrl)
                                            writeJsonResponse(client, 200, ApiResponse(ok = true, message = msg))
                                            200
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Log.w(TAG, "Addon validation failed: ${e.javaClass.simpleName}")
                                            writeJsonResponse(client, 400, ApiResponse(false, "Could not fetch or parse addon manifest."))
                                            400
                                        }
                                    }
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    method == "POST" && path == "/api/addon" -> {
                        val payload = runCatching { json.decodeFromString<AddonPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    val addonUrl = payload.url.trim()
                                    if (!isSafeAddonUrl(addonUrl)) {
                                        writeJsonResponse(client, 400, ApiResponse(false, "Enter a valid http://, https://, or stremio:// manifest URL."))
                                        400
                                    } else {
                                        try {
                                            val msg = onInstallAddon(addonUrl)
                                            _state.update { it.copy(lastEventMessage = msg) }
                                            writeJsonResponse(
                                                client,
                                                200,
                                                ApiResponse(ok = true, message = msg, addons = onGetAddons())
                                            )
                                            200
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Log.w(TAG, "Addon install failed: ${e.javaClass.simpleName}")
                                            writeJsonResponse(client, 400, ApiResponse(false, "Could not fetch or install addon manifest."))
                                            400
                                        }
                                    }
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    method == "POST" && path == "/api/addon/remove" -> {
                        val payload = runCatching { json.decodeFromString<RemoveAddonPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    val key = payload.installKey.trim()
                                    if (key.isEmpty()) {
                                        writeJsonResponse(client, 400, ApiResponse(false, "Missing addon identifier."))
                                        400
                                    } else {
                                        val removed = onRemoveAddon(key)
                                        if (removed) {
                                            _state.update { it.copy(lastEventMessage = "Addon removed from phone.") }
                                            writeJsonResponse(
                                                client,
                                                200,
                                                ApiResponse(ok = true, message = "Addon removed.", addons = onGetAddons())
                                            )
                                            200
                                        } else {
                                            writeJsonResponse(
                                                client,
                                                404,
                                                ApiResponse(false, "Addon not found.", addons = onGetAddons())
                                            )
                                            404
                                        }
                                    }
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    method == "POST" && path == "/api/finish" -> {
                        val payload = runCatching { json.decodeFromString<PinPayload>(bodyString) }.getOrNull()
                        if (payload == null) {
                            writeJsonResponse(client, 400, ApiResponse(false, "Invalid request format."))
                            400
                        } else {
                            when (val pinStatus = verifyPin(payload.pin, currentPin)) {
                                200 -> {
                                    writeJsonResponse(client, 200, ApiResponse(ok = true, message = "Setup finished. Server stopped on TV."))
                                    shouldStopAfterResponse = true
                                    200
                                }
                                else -> writePinError(client, pinStatus)
                            }
                        }
                    }
                    else -> {
                        writeHttpResponse(client, 404, "text/plain; charset=utf-8", "Not found.")
                        404
                    }
                }
                Log.i(TAG, "$method $path -> $statusCode")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            Log.d(TAG, "Client connection timed out")
        } catch (e: Exception) {
            Log.w(TAG, "Client handling error: ${e.javaClass.simpleName}", e)
        }

        if (shouldStopAfterResponse) {
            shouldBeRunning = false
            scope.launch {
                delay(250L)
                lifecycleMutex.withLock {
                    stopLocked(lastEventMessage = "Setup finished from phone. Server stopped.")
                }
            }
        }
    }

    private fun writePinError(socket: Socket, status: Int): Int {
        val message = if (status == 429) {
            "Too many incorrect PIN attempts. Wait 30 seconds or restart the server on your TV."
        } else {
            "Incorrect PIN. Check the 4-digit code shown on your TV."
        }
        writeJsonResponse(socket, status, ApiResponse(false, message))
        return status
    }

    private fun writeJsonResponse(socket: Socket, code: Int, payload: ApiResponse) {
        writeHttpResponse(socket, code, "application/json; charset=utf-8", json.encodeToString(payload))
    }

    private fun writeHttpResponse(
        socket: Socket,
        code: Int,
        contentType: String,
        body: String,
        headOnly: Boolean = false
    ) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (code) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            431 -> "Request Header Fields Too Large"
            else -> "Error"
        }
        val headers = buildString {
            append("HTTP/1.1 $code $statusText\r\n")
            if (code != 204) {
                append("Content-Type: $contentType\r\n")
                append("Content-Length: ${bytes.size}\r\n")
            }
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("X-Frame-Options: DENY\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(headers.toByteArray(StandardCharsets.US_ASCII))
        if (!headOnly && code != 204 && bytes.isNotEmpty()) {
            out.write(bytes)
        }
        out.flush()
    }

    private fun findLocalIpv4Addresses(): List<String> {
        val preferred = LinkedHashSet<String>()
        val fallback = LinkedHashSet<String>()

        // 1. Prefer the active Wi-Fi or Ethernet network reported by ConnectivityManager
        runCatching {
            val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val active = cm?.activeNetwork
            val caps = if (active != null) cm.getNetworkCapabilities(active) else null
            if (active != null && caps != null &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            ) {
                cm.getLinkProperties(active)?.linkAddresses?.forEach { linkAddr ->
                    val addr = linkAddr.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank()) {
                            if (addr.isSiteLocalAddress) preferred.add(host) else fallback.add(host)
                        }
                    }
                }
            }
        }

        // 2. Scan NetworkInterface (prefer wlan0/eth0, skip loopback, mobile data, VPN, and virtual interfaces)
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val sorted = interfaces.sortedBy { interfacePriority(it.name) }
            for (netIntf in sorted) {
                if (!netIntf.isUp || netIntf.isLoopback || netIntf.isPointToPoint || netIntf.isVirtual) continue
                val name = netIntf.name.lowercase(Locale.US)
                if (isExcludedInterface(name)) continue
                for (addr in netIntf.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        if (addr.isSiteLocalAddress) {
                            preferred.add(host)
                        } else {
                            fallback.add(host)
                        }
                    }
                }
            }
        }

        return (preferred + fallback).toList()
    }

    private fun interfacePriority(rawName: String): Int {
        val name = rawName.lowercase(Locale.US)
        return when {
            name == "wlan0" -> 0
            name.startsWith("wlan") -> 1
            name == "eth0" -> 2
            name.startsWith("eth") -> 3
            name.startsWith("en") -> 4
            else -> 5
        }
    }

    private fun isExcludedInterface(name: String): Boolean =
        name.startsWith("lo") ||
            name.startsWith("rmnet") ||
            name.startsWith("v4-rmnet") ||
            name.startsWith("ccmni") ||
            name.startsWith("pdp") ||
            name.startsWith("tun") ||
            name.startsWith("tap") ||
            name.startsWith("ppp") ||
            name.startsWith("wg") ||
            name.startsWith("ipsec") ||
            name.startsWith("dummy") ||
            name.startsWith("p2p") ||
            name.startsWith("clat")

    private fun companionHtmlPage(): String = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>CineVault TV Quick Setup</title>
<style>
*{box-sizing:border-box}
body{margin:0;background:#07070a;color:#f4f1ea;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;padding:16px}
.card{max-width:500px;margin:0 auto 14px;background:#0e0e13;border:1px solid rgba(255,255,255,.12);border-radius:16px;padding:18px}
h1{font-size:20px;margin:0 0 6px;color:#d4af63}
h2{font-size:16px;margin:0 0 8px}
p{margin:0 0 12px;color:#a6a095;font-size:13px;line-height:1.45}
label{display:block;font-size:12px;color:#d4af63;font-weight:700;margin-bottom:6px;letter-spacing:.4px}
input{width:100%;padding:12px;border-radius:10px;border:1px solid rgba(255,255,255,.16);background:#15151c;color:#f4f1ea;font-size:15px;margin-bottom:10px}
input:focus{outline:none;border-color:#d4af63}
.row{display:flex;gap:8px;align-items:stretch}
.row input{margin-bottom:0;flex:1}
button{width:100%;padding:12px 14px;border-radius:99px;border:0;background:#d4af63;color:#07070a;font-weight:700;font-size:14px;cursor:pointer}
button.secondary{background:#1c1c26;color:#f4f1ea;border:1px solid rgba(255,255,255,.16)}
button.danger{background:#2d161b;color:#f28b9c;border:1px solid rgba(242,139,156,.35)}
button.small{width:auto;padding:8px 14px;font-size:13px;border-radius:10px;white-space:nowrap}
button:disabled{opacity:.55;cursor:not-allowed}
button:active{opacity:.85}
.msg{margin-top:10px;font-size:13px;min-height:18px;line-height:1.4}
.ok{color:#4caf50}
.err{color:#f28b9c}
.info{color:#a6a095}
.pin-input{text-align:center;font-size:22px;letter-spacing:6px;font-weight:700;font-family:monospace}
.addon-list{margin-top:12px;display:flex;flex-direction:column;gap:8px}
.addon-item{display:flex;align-items:center;justify-content:space-between;gap:10px;background:#15151c;border:1px solid rgba(255,255,255,.08);border-radius:10px;padding:10px 12px}
.addon-meta{min-width:0;flex:1}
.addon-name{font-size:14px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.addon-ver{font-size:12px;color:#a6a095;margin-top:2px}
.badge{display:inline-block;font-size:12px;padding:3px 8px;border-radius:6px;background:#1b3822;color:#81c784;margin-bottom:10px}
</style>
</head>
<body>
<div class="card">
  <h1>CineVault TV Setup</h1>
  <p>Enter the 4-digit PIN displayed on your Android TV screen before saving changes. Phone and TV must stay on the same Wi-Fi network.</p>
  <label for="pin">SECURITY PIN</label>
  <div class="row">
    <input id="pin" class="pin-input" type="text" inputmode="numeric" maxlength="4" autocomplete="one-time-code" placeholder="0000" />
    <button type="button" class="secondary small" onclick="verifyPin()">Verify</button>
  </div>
  <div id="pinMsg" class="msg info"></div>
</div>

<div class="card">
  <h2>TMDB API Key</h2>
  <div id="tmdbBadge" class="badge" style="display:none">TMDB key currently configured on TV</div>
  <div class="row" style="margin-bottom:10px">
    <input id="tmdb" type="password" placeholder="Paste TMDB API Key or Bearer Token" autocomplete="off" autocapitalize="off" spellcheck="false" />
    <button type="button" id="toggleKeyBtn" class="secondary small" onclick="toggleKey()">Show</button>
  </div>
  <button type="button" onclick="saveKey()">Save TMDB Key</button>
  <div id="tmdbMsg" class="msg"></div>
</div>

<div class="card">
  <h2>Stremio Addons</h2>
  <p>Paste a manifest URL to validate it or add it to your TV.</p>
  <input id="addon" type="url" placeholder="https://addon.example.com/manifest.json" autocomplete="off" autocapitalize="off" spellcheck="false" />
  <div class="row">
    <button type="button" class="secondary" onclick="validateAddon()">Validate</button>
    <button type="button" onclick="addAddon()">Add Addon</button>
  </div>
  <div id="addonMsg" class="msg"></div>
  <div id="addonList" class="addon-list"></div>
</div>

<div class="card">
  <h2>Done?</h2>
  <p>Stop the temporary setup server on your TV once you finish configuring CineVault.</p>
  <button type="button" id="finishBtn" class="danger" onclick="finishSetup()">Finish Setup &amp; Stop Server</button>
  <div id="finishMsg" class="msg"></div>
</div>

<script>
function setMsg(el, text, cls){
  el.textContent = text || '';
  el.className = 'msg ' + (cls || 'info');
}
function getPin(el){
  var pin = document.getElementById('pin').value.trim();
  if(pin.length < 4){
    setMsg(el, 'Enter the 4-digit PIN shown on your TV screen.', 'err');
    return null;
  }
  return pin;
}
function toggleKey(){
  var inp = document.getElementById('tmdb');
  var btn = document.getElementById('toggleKeyBtn');
  if(inp.type === 'password'){ inp.type = 'text'; btn.textContent = 'Hide'; }
  else { inp.type = 'password'; btn.textContent = 'Show'; }
}
function renderAddons(addons){
  var list = document.getElementById('addonList');
  while(list.firstChild){ list.removeChild(list.firstChild); }
  if(!Array.isArray(addons) || addons.length === 0){
    var empty = document.createElement('p');
    empty.textContent = 'No Stremio addons installed yet.';
    empty.style.marginBottom = '0';
    list.appendChild(empty);
    return;
  }
  addons.forEach(function(item){
    var row = document.createElement('div');
    row.className = 'addon-item';
    var meta = document.createElement('div');
    meta.className = 'addon-meta';
    var name = document.createElement('div');
    name.className = 'addon-name';
    name.textContent = item.name || 'Addon';
    var ver = document.createElement('div');
    ver.className = 'addon-ver';
    ver.textContent = 'v' + (item.version || '1.0.0');
    meta.appendChild(name);
    meta.appendChild(ver);
    var rm = document.createElement('button');
    rm.type = 'button';
    rm.className = 'danger small';
    rm.textContent = 'Remove';
    rm.addEventListener('click', function(){ removeAddon(item.installKey); });
    row.appendChild(meta);
    row.appendChild(rm);
    list.appendChild(row);
  });
}
async function postJson(url, body, el, pendingText){
  var pin = getPin(el);
  if(!pin) return null;
  body.pin = pin;
  setMsg(el, pendingText || 'Sending...', 'info');
  try{
    var r = await fetch(url, {
      method: 'POST',
      headers: {'Content-Type': 'application/json'},
      body: JSON.stringify(body)
    });
    var d = await r.json();
    setMsg(el, d.message || (d.ok ? 'Done.' : 'Request failed.'), d.ok ? 'ok' : 'err');
    if(typeof d.hasTmdbKey === 'boolean'){
      document.getElementById('tmdbBadge').style.display = d.hasTmdbKey ? 'inline-block' : 'none';
    }
    if(Array.isArray(d.addons)){ renderAddons(d.addons); }
    return d;
  }catch(e){
    setMsg(el, 'Connection failed. Make sure your phone and TV are on the same Wi-Fi and the server is still running.', 'err');
    return null;
  }
}
function verifyPin(){
  postJson('/api/status', {}, document.getElementById('pinMsg'), 'Verifying PIN...');
}
async function saveKey(){
  var key = document.getElementById('tmdb').value.trim();
  var res = await postJson('/api/tmdb', {key: key}, document.getElementById('tmdbMsg'), 'Saving TMDB key...');
  if(res && res.ok){ document.getElementById('tmdb').value = ''; }
}
function validateAddon(){
  var url = document.getElementById('addon').value.trim();
  postJson('/api/addon/validate', {url: url}, document.getElementById('addonMsg'), 'Validating manifest...');
}
async function addAddon(){
  var url = document.getElementById('addon').value.trim();
  var res = await postJson('/api/addon', {url: url}, document.getElementById('addonMsg'), 'Validating and installing...');
  if(res && res.ok){ document.getElementById('addon').value = ''; }
}
function removeAddon(installKey){
  postJson('/api/addon/remove', {installKey: installKey}, document.getElementById('addonMsg'), 'Removing addon...');
}
async function finishSetup(){
  var btn = document.getElementById('finishBtn');
  var res = await postJson('/api/finish', {}, document.getElementById('finishMsg'), 'Stopping server...');
  if(res && res.ok){ btn.disabled = true; }
}
</script>
</body>
</html>"""

    companion object {
        private const val TAG = "SetupServer"
        private const val MAX_HEADER_BYTES = 32_768
        private const val MAX_BODY_BYTES = 65_536
        private const val MAX_PIN_ATTEMPTS = 10
        private const val PIN_LOCKOUT_MS = 30_000L
    }
}
