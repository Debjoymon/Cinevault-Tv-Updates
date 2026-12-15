package com.cinevault.tv.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets

data class CompanionServerState(
    val isRunning: Boolean = false,
    val url: String? = null,
    val lastEventMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Lightweight local HTTP server for TV companion setup so users can scan a QR code
 * from their phone on the same Wi-Fi and paste TMDB API keys or Stremio addon URLs.
 */
class CompanionSetupServer(
    private val onSetTmdbKey: (String) -> Unit,
    private val onInstallAddon: suspend (String) -> String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val _state = MutableStateFlow(CompanionServerState())
    val state: StateFlow<CompanionServerState> = _state.asStateFlow()

    @Serializable
    private data class KeyPayload(val key: String = "")

    @Serializable
    private data class AddonPayload(val url: String = "")

    @Serializable
    private data class ApiResponse(val ok: Boolean, val message: String)

    fun start() {
        if (_state.value.isRunning) return
        val ip = findLocalIpv4Address()
        if (ip == null) {
            _state.value = CompanionServerState(
                isRunning = false,
                errorMessage = "No local Wi-Fi or Ethernet IP found on this TV."
            )
            return
        }

        scope.launch {
            runCatching {
                val socket = runCatching { ServerSocket(8787) }.getOrElse { ServerSocket(0) }
                serverSocket = socket
                val url = "http://$ip:${socket.localPort}"
                _state.value = CompanionServerState(isRunning = true, url = url)

                acceptJob = launch {
                    while (isActive && !socket.isClosed) {
                        val client = runCatching { socket.accept() }.getOrNull() ?: break
                        launch { handleClient(client) }
                    }
                }
            }.onFailure { err ->
                _state.value = CompanionServerState(
                    isRunning = false,
                    errorMessage = err.localizedMessage ?: "Unable to start companion setup server."
                )
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = CompanionServerState(isRunning = false)
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 10_000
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
                if (matched == 4 || headerBytes.size() > 32_768) break
            }

            val headerText = headerBytes.toString(StandardCharsets.UTF_8.name())
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase() ?: "GET"
            val path = parts.getOrNull(1)?.substringBefore("?") ?: "/"

            val contentLength = lines.drop(1)
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(":")?.trim()?.toIntOrNull()?.coerceIn(0, 65_536) ?: 0

            val bodyBytes = ByteArray(contentLength)
            var totalRead = 0
            while (totalRead < contentLength) {
                val read = input.read(bodyBytes, totalRead, contentLength - totalRead)
                if (read <= 0) break
                totalRead += read
            }
            val bodyString = String(bodyBytes, 0, totalRead, StandardCharsets.UTF_8)

            when {
                method == "GET" && path == "/" -> {
                    writeHttpResponse(client, 200, "text/html; charset=utf-8", companionHtmlPage())
                }
                method == "POST" && path == "/api/tmdb" -> {
                    val key = runCatching { json.decodeFromString<KeyPayload>(bodyString).key.trim() }.getOrDefault("")
                    if (key.isEmpty()) {
                        writeJsonResponse(client, 400, ApiResponse(false, "Enter a TMDB API key."))
                    } else {
                        onSetTmdbKey(key)
                        _state.value = _state.value.copy(lastEventMessage = "TMDB API Key updated from companion device.")
                        writeJsonResponse(client, 200, ApiResponse(true, "TMDB key saved on TV!"))
                    }
                }
                method == "POST" && path == "/api/addon" -> {
                    val addonUrl = runCatching { json.decodeFromString<AddonPayload>(bodyString).url.trim() }.getOrDefault("")
                    if (addonUrl.isEmpty()) {
                        writeJsonResponse(client, 400, ApiResponse(false, "Enter a manifest URL."))
                    } else {
                        val result = runCatching { runBlocking { onInstallAddon(addonUrl) } }
                        result.onSuccess { msg ->
                            _state.value = _state.value.copy(lastEventMessage = msg)
                            writeJsonResponse(client, 200, ApiResponse(true, msg))
                        }.onFailure { err ->
                            writeJsonResponse(client, 400, ApiResponse(false, err.localizedMessage ?: "Failed to install addon"))
                        }
                    }
                }
                else -> {
                    writeHttpResponse(client, 404, "text/plain", "Not found")
                }
            }
        }
    }

    private fun writeJsonResponse(socket: Socket, code: Int, payload: ApiResponse) {
        writeHttpResponse(socket, code, "application/json; charset=utf-8", json.encodeToString(payload))
    }

    private fun writeHttpResponse(socket: Socket, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            else -> "Not Found"
        }
        val headers = buildString {
            append("HTTP/1.1 $code $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(headers.toByteArray(StandardCharsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun findLocalIpv4Address(): String? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        interfaces
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()

    private fun companionHtmlPage(): String = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>CineVault TV Quick Setup</title>
<style>
body{margin:0;background:#07070a;color:#f4f1ea;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;padding:20px}
.card{max-width:480px;margin:0 auto 18px;background:#0e0e13;border:1px solid rgba(255,255,255,.12);border-radius:16px;padding:20px}
h1{font-size:20px;margin:0 0 6px;color:#d4af63}
h2{font-size:16px;margin:0 0 10px}
p{margin:0 0 14px;color:#a6a095;font-size:13px;line-height:1.45}
input{width:100%;box-sizing:border-box;padding:12px;border-radius:10px;border:1px solid rgba(255,255,255,.16);background:#15151c;color:#f4f1ea;font-size:14px;margin-bottom:10px}
button{width:100%;padding:12px;border-radius:99px;border:0;background:#d4af63;color:#07070a;font-weight:700;font-size:14px;cursor:pointer}
.msg{margin-top:10px;font-size:13px;min-height:18px}
</style>
</head>
<body>
<div class="card">
  <h1>CineVault TV Setup</h1>
  <p>Paste your TMDB key or Stremio addon manifest URL below to send it straight to your Android TV.</p>
</div>
<div class="card">
  <h2>TMDB API Key / Bearer Token</h2>
  <input id="tmdb" type="text" placeholder="Paste TMDB API Key or Bearer Token" autocomplete="off" />
  <button onclick="sendKey()">Send Key to TV</button>
  <div id="tmdbMsg" class="msg"></div>
</div>
<div class="card">
  <h2>Stremio Stream Addon URL</h2>
  <input id="addon" type="url" placeholder="https://addon.example.com/manifest.json" autocomplete="off" />
  <button onclick="sendAddon()">Install Addon on TV</button>
  <div id="addonMsg" class="msg"></div>
</div>
<script>
async function postJson(url, body, el){
  el.textContent='Sending...'; el.style.color='#a6a095';
  try{
    const r=await fetch(url,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
    const d=await r.json();
    el.textContent=d.message||'Done';
    el.style.color=d.ok?'#4caf50':'#cf6679';
  }catch(e){el.textContent='Connection failed';el.style.color='#cf6679';}
}
function sendKey(){postJson('/api/tmdb',{key:document.getElementById('tmdb').value},document.getElementById('tmdbMsg'))}
function sendAddon(){postJson('/api/addon',{url:document.getElementById('addon').value},document.getElementById('addonMsg'))}
</script>
</body>
</html>"""
}
