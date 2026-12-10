package com.museai.container

import android.content.Context
import android.util.Base64
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.Authenticator
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.Socket
import java.net.URL
import java.util.Locale
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Menyimpan dan menerapkan konfigurasi proxy HTTP ke semua WebView.
 * Format input: host:port:user:pass (mis. 23.26.35.246:12324:14a9fc48c7265:0e6b323927)
 */
class ProxyRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class ProxyConfig(
        val host: String,
        val port: Int,
        val user: String,
        val pass: String
    ) {
        val proxyUrl: String
            get() = "http://$host:$port"

        val authHeader: String
            get() {
                val credentials = "$user:$pass"
                val encoded = Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
                return "Basic $encoded"
            }

        fun toStorageString(): String = "$host:$port:$user:$pass"

        companion object {
            fun parse(input: String): ProxyConfig? {
                val parts = input.trim().split(":")
                if (parts.size != 4) return null
                val port = parts[1].toIntOrNull() ?: return null
                if (port !in 1..65535) return null
                return ProxyConfig(
                    host = parts[0],
                    port = port,
                    user = parts[2],
                    pass = parts[3]
                )
            }
        }
    }

    class HttpStreamResponse(
        val statusCode: Int,
        val finalUrl: String,
        val headers: Map<String, String>,
        val body: InputStream,
        private val closeable: Closeable
    ) : Closeable {
        fun header(name: String): String? = headers[name.lowercase(Locale.US)]

        val contentLength: Long
            get() = header("content-length")?.trim()?.toLongOrNull() ?: -1L

        val contentType: String?
            get() = header("content-type")?.trim()?.takeIf { it.isNotEmpty() }

        override fun close() {
            runCatching { body.close() }
            runCatching { closeable.close() }
        }
    }

    fun loadProxy(): ProxyConfig? {
        val stored = prefs.getString(KEY_PROXY, null) ?: return null
        return ProxyConfig.parse(stored)
    }

    fun saveProxy(config: ProxyConfig?) {
        prefs.edit().apply {
            if (config != null) {
                putString(KEY_PROXY, config.toStorageString())
            } else {
                remove(KEY_PROXY)
            }
            apply()
        }
    }

    fun loadProxyString(): String = prefs.getString(KEY_PROXY, "") ?: ""

    fun saveProxyString(input: String) {
        val trimmed = input.trim()
        prefs.edit().apply {
            if (trimmed.isNotEmpty()) {
                putString(KEY_PROXY, trimmed)
            } else {
                remove(KEY_PROXY)
            }
            apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "muse_proxy_config"
        private const val KEY_PROXY = "proxy_string"

        @Volatile
        private var activeProxyAuthConfig: ProxyConfig? = null

        /**
         * Mendaftarkan Authenticator JVM untuk proxy HTTP yang membutuhkan kredensial
         * sehingga koneksi HttpURLConnection aplikasi (unduhan & telemetri) melewati proxy yang sama.
         */
        fun installJvmProxyAuthenticator(config: ProxyConfig?) {
            val withAuth = config?.takeIf { it.user.isNotEmpty() }
            activeProxyAuthConfig = withAuth
            if (withAuth == null) {
                Authenticator.setDefault(null)
                return
            }
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication? {
                    val active = activeProxyAuthConfig ?: return null
                    val matchesHost = requestingHost.isNullOrBlank() ||
                        requestingHost.equals(active.host, ignoreCase = true)
                    return if (requestorType == RequestorType.PROXY || matchesHost) {
                        PasswordAuthentication(active.user, active.pass.toCharArray())
                    } else {
                        null
                    }
                }
            })
        }

        /** Membuka HttpURLConnection yang otomatis mengikuti konfigurasi proxy aktif aplikasi. */
        fun openHttpConnection(context: Context, url: URL): HttpURLConnection {
            val proxyConfig = ProxyRepository(context.applicationContext).loadProxy()
            if (proxyConfig == null) {
                return url.openConnection() as HttpURLConnection
            }
            installJvmProxyAuthenticator(proxyConfig)
            val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyConfig.host, proxyConfig.port))
            return (url.openConnection(proxy) as HttpURLConnection).apply {
                if (proxyConfig.user.isNotEmpty() && url.protocol.equals("http", ignoreCase = true)) {
                    setRequestProperty("Proxy-Authorization", proxyConfig.authHeader)
                }
            }
        }

        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
        private val RESERVED_HEADERS = setOf("host", "connection", "accept-encoding", "proxy-authorization")

        /**
         * Menjalankan HTTP GET dengan dukungan redirect manual dan tunnel HTTP CONNECT preemptive
         * untuk proxy terautentikasi, sehingga tidak terblokir bug 407 OkHttp AOSP pada Android.
         */
        fun executeGet(
            context: Context,
            initialUrl: String,
            useProxy: Boolean = true,
            connectTimeoutMs: Int = 10_000,
            readTimeoutMs: Int = 15_000,
            maxRedirects: Int = 6,
            headersForHop: (url: URL, hop: Int) -> Map<String, String> = { _, _ -> emptyMap() }
        ): HttpStreamResponse {
            val proxyConfig = if (useProxy) ProxyRepository(context.applicationContext).loadProxy() else null
            var currentUrl = URL(initialUrl)

            for (hop in 0..maxRedirects) {
                val hopHeaders = headersForHop(currentUrl, hop)
                val response = if (proxyConfig == null) {
                    openSingleDirectGet(currentUrl, connectTimeoutMs, readTimeoutMs, hopHeaders)
                } else {
                    openSingleProxiedGet(currentUrl, proxyConfig, connectTimeoutMs, readTimeoutMs, hopHeaders)
                }

                if (response.statusCode in REDIRECT_STATUS_CODES) {
                    val location = response.header("location")?.trim()
                    response.close()
                    if (location.isNullOrBlank()) {
                        throw IOException("Redirect tanpa lokasi (HTTP ${response.statusCode})")
                    }
                    val nextUrl = URL(currentUrl, location)
                    val nextScheme = nextUrl.protocol.lowercase(Locale.US)
                    if (nextScheme != "https" && nextScheme != "http") {
                        throw IOException("Skema redirect tidak didukung: $nextScheme")
                    }
                    currentUrl = nextUrl
                    continue
                }
                return response
            }
            throw IOException("Terlalu banyak pengalihan (redirect)")
        }

        private fun openSingleDirectGet(
            url: URL,
            connectTimeoutMs: Int,
            readTimeoutMs: Int,
            headers: Map<String, String>
        ): HttpStreamResponse {
            val conn = (url.openConnection(Proxy.NO_PROXY) as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                headers.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v)
                }
            }
            return try {
                conn.connect()
                val code = conn.responseCode
                val headerMap = LinkedHashMap<String, String>()
                var idx = 0
                while (true) {
                    val key = conn.getHeaderFieldKey(idx)
                    val value = conn.getHeaderField(idx)
                    if (key == null && value == null) break
                    if (key != null && value != null) {
                        headerMap[key.lowercase(Locale.US)] = value
                    }
                    idx++
                }
                val stream = runCatching {
                    if (code < 400) conn.inputStream else conn.errorStream
                }.getOrNull() ?: ByteArrayInputStream(ByteArray(0))
                HttpStreamResponse(
                    statusCode = code,
                    finalUrl = url.toString(),
                    headers = headerMap,
                    body = stream,
                    closeable = Closeable { runCatching { conn.disconnect() } }
                )
            } catch (e: Exception) {
                runCatching { conn.disconnect() }
                throw e
            }
        }

        private fun openSingleProxiedGet(
            url: URL,
            proxyConfig: ProxyConfig,
            connectTimeoutMs: Int,
            readTimeoutMs: Int,
            headers: Map<String, String>
        ): HttpStreamResponse {
            val scheme = url.protocol.lowercase(Locale.US)
            if (scheme != "https" && scheme != "http") {
                throw IOException("Skema tidak didukung: $scheme")
            }
            val targetHost = url.host
            val defaultPort = if (scheme == "https") 443 else 80
            val targetPort = if (url.port != -1) url.port else defaultPort

            var rawSocket: Socket? = null
            var activeSocket: Socket? = null
            try {
                val baseSocket = Socket()
                rawSocket = baseSocket
                baseSocket.soTimeout = readTimeoutMs
                baseSocket.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), connectTimeoutMs)

                if (scheme == "https") {
                    val authority = formatHostPort(targetHost, targetPort)
                    val connectReq = buildString {
                        append("CONNECT ").append(authority).append(" HTTP/1.1\r\n")
                        append("Host: ").append(authority).append("\r\n")
                        append("Proxy-Connection: Keep-Alive\r\n")
                        if (proxyConfig.user.isNotEmpty()) {
                            append("Proxy-Authorization: ").append(proxyConfig.authHeader).append("\r\n")
                        }
                        append("\r\n")
                    }
                    val rawOut = baseSocket.getOutputStream()
                    rawOut.write(connectReq.toByteArray(Charsets.US_ASCII))
                    rawOut.flush()

                    // Baca respons CONNECT 1 byte per kali langsung dari rawSocket agar tidak memakan byte TLS handshake.
                    val connectHeaderBytes = readHeaderBlockUnbuffered(baseSocket.getInputStream())
                    val connectParsed = parseHttpHeaders(connectHeaderBytes)
                    if (connectParsed.first != 200) {
                        throw IOException("Proxy CONNECT ditolak (HTTP ${connectParsed.first})")
                    }

                    val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    val sslSocket = sslFactory.createSocket(baseSocket, targetHost, targetPort, true) as SSLSocket
                    activeSocket = sslSocket
                    sslSocket.soTimeout = readTimeoutMs
                    if (!isIpLiteral(targetHost)) {
                        runCatching {
                            val params = sslSocket.sslParameters
                            params.serverNames = listOf(SNIHostName(targetHost))
                            sslSocket.sslParameters = params
                        }
                    }
                    sslSocket.startHandshake()
                    val hostnameOk = HttpsURLConnection.getDefaultHostnameVerifier()
                        .verify(targetHost, sslSocket.session)
                    if (!hostnameOk) {
                        throw SSLPeerUnverifiedException("Hostname sertifikat tidak cocok: $targetHost")
                    }
                } else {
                    activeSocket = baseSocket
                }

                val requestTarget = if (scheme == "https") {
                    val filePart = url.file?.takeIf { it.isNotEmpty() } ?: "/"
                    if (filePart.startsWith("/")) filePart else "/$filePart"
                } else {
                    url.toString()
                }
                val hostHeader = if (url.port != -1 && targetPort != defaultPort) {
                    formatHostPort(targetHost, targetPort)
                } else {
                    formatHostHeader(targetHost)
                }

                val reqText = buildString {
                    append("GET ").append(requestTarget).append(" HTTP/1.1\r\n")
                    append("Host: ").append(hostHeader).append("\r\n")
                    append("Connection: close\r\n")
                    append("Accept-Encoding: identity\r\n")
                    if (scheme == "http" && proxyConfig.user.isNotEmpty()) {
                        append("Proxy-Authorization: ").append(proxyConfig.authHeader).append("\r\n")
                    }
                    headers.forEach { (k, v) ->
                        val cleanKey = k.trim()
                        if (cleanKey.isNotEmpty() &&
                            v.isNotBlank() &&
                            cleanKey.lowercase(Locale.US) !in RESERVED_HEADERS
                        ) {
                            append(cleanKey).append(": ").append(v.replace("\r", "").replace("\n", "")).append("\r\n")
                        }
                    }
                    append("\r\n")
                }

                val out = activeSocket!!.getOutputStream()
                out.write(reqText.toByteArray(Charsets.US_ASCII))
                out.flush()

                val bufferedIn = BufferedInputStream(activeSocket.getInputStream(), 16 * 1024)
                var statusCode: Int
                var headerMap: Map<String, String>
                while (true) {
                    val headerBytes = readHeaderBlockBuffered(bufferedIn)
                    val parsed = parseHttpHeaders(headerBytes)
                    statusCode = parsed.first
                    headerMap = parsed.second
                    if (statusCode !in 100..199) break
                }

                val transferEnc = headerMap["transfer-encoding"]?.lowercase(Locale.US).orEmpty()
                val contentLen = headerMap["content-length"]?.trim()?.toLongOrNull() ?: -1L
                val contentEnc = headerMap["content-encoding"]?.lowercase(Locale.US).orEmpty()

                var bodyStream: InputStream = when {
                    statusCode == 204 || statusCode == 304 -> ByteArrayInputStream(ByteArray(0))
                    transferEnc.contains("chunked") -> ChunkedTransferInputStream(bufferedIn)
                    contentLen >= 0L -> BoundedInputStream(bufferedIn, contentLen)
                    else -> bufferedIn
                }
                if (contentEnc.contains("gzip") && statusCode != 204 && statusCode != 304 && contentLen != 0L) {
                    bodyStream = GZIPInputStream(bodyStream)
                }

                return HttpStreamResponse(
                    statusCode = statusCode,
                    finalUrl = url.toString(),
                    headers = headerMap,
                    body = bodyStream,
                    closeable = Closeable {
                        runCatching { activeSocket.close() }
                        runCatching { baseSocket.close() }
                    }
                )
            } catch (e: Exception) {
                runCatching { activeSocket?.close() }
                runCatching { rawSocket?.close() }
                throw e
            }
        }

        private fun formatHostHeader(host: String): String =
            if (host.contains(':') && !host.startsWith("[")) "[$host]" else host

        private fun formatHostPort(host: String, port: Int): String =
            "${formatHostHeader(host)}:$port"

        private fun isIpLiteral(host: String): Boolean {
            val h = host.removeSurrounding("[", "]")
            if (h.contains(':')) return true
            val parts = h.split('.')
            return parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
        }

        private fun readHeaderBlockUnbuffered(input: InputStream): ByteArray {
            val out = ByteArrayOutputStream(512)
            var state = 0
            while (out.size() < 64 * 1024) {
                val b = input.read()
                if (b < 0) break
                out.write(b)
                state = when (state) {
                    0 -> if (b == '\r'.code) 1 else if (b == '\n'.code) 2 else 0
                    1 -> if (b == '\n'.code) 2 else if (b == '\r'.code) 1 else 0
                    2 -> if (b == '\r'.code) 3 else if (b == '\n'.code) 4 else 0
                    3 -> if (b == '\n'.code) 4 else if (b == '\r'.code) 1 else 0
                    else -> state
                }
                if (state == 4) return out.toByteArray()
            }
            if (out.size() == 0) throw IOException("Koneksi proxy terputus sebelum respons diterima")
            throw IOException("Header HTTP tidak lengkap atau terlalu besar")
        }

        private fun readHeaderBlockBuffered(input: BufferedInputStream): ByteArray =
            readHeaderBlockUnbuffered(input)

        private fun parseHttpHeaders(headerBytes: ByteArray): Pair<Int, Map<String, String>> {
            val text = String(headerBytes, Charsets.ISO_8859_1)
            val lines = text.split("\r\n", "\n")
            val statusLine = lines.firstOrNull { it.startsWith("HTTP/", ignoreCase = true) }
                ?: throw IOException("Respons HTTP tidak valid")
            val code = statusLine.split(' ').getOrNull(1)?.trim()?.toIntOrNull()
                ?: throw IOException("Kode status HTTP tidak valid: $statusLine")
            val headers = LinkedHashMap<String, String>()
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase(Locale.US)
                    val value = line.substring(colon + 1).trim()
                    headers[key] = value
                }
            }
            return code to headers
        }

        private class BoundedInputStream(
            private val delegate: InputStream,
            private var remaining: Long
        ) : InputStream() {
            override fun read(): Int {
                if (remaining <= 0L) return -1
                val b = delegate.read()
                if (b >= 0) remaining--
                return b
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0L) return -1
                val toRead = minOf(len.toLong(), remaining).toInt()
                val n = delegate.read(b, off, toRead)
                if (n > 0) remaining -= n
                return n
            }

            override fun close() {
                delegate.close()
            }
        }

        private class ChunkedTransferInputStream(
            private val delegate: InputStream
        ) : InputStream() {
            private var chunkRemaining = 0
            private var eof = false
            private var needTrailingCrlf = false

            override fun read(): Int {
                val buf = ByteArray(1)
                val n = read(buf, 0, 1)
                return if (n <= 0) -1 else buf[0].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (eof) return -1
                if (len == 0) return 0
                while (chunkRemaining == 0) {
                    if (needTrailingCrlf) {
                        readLineAscii()
                        needTrailingCrlf = false
                    }
                    val sizeLine = readLineAscii() ?: run {
                        eof = true
                        return -1
                    }
                    val hexPart = sizeLine.substringBefore(';').trim()
                    if (hexPart.isEmpty()) continue
                    val nextSize = hexPart.toIntOrNull(16)
                        ?: throw IOException("Ukuran chunk HTTP tidak valid: $hexPart")
                    if (nextSize == 0) {
                        while (true) {
                            val trailer = readLineAscii()
                            if (trailer.isNullOrEmpty()) break
                        }
                        eof = true
                        return -1
                    }
                    chunkRemaining = nextSize
                }
                val toRead = minOf(len, chunkRemaining)
                val n = delegate.read(b, off, toRead)
                if (n < 0) {
                    eof = true
                    return -1
                }
                chunkRemaining -= n
                if (chunkRemaining == 0) {
                    needTrailingCrlf = true
                }
                return n
            }

            private fun readLineAscii(): String? {
                val sb = StringBuilder()
                while (true) {
                    val c = delegate.read()
                    if (c < 0) return if (sb.isEmpty()) null else sb.toString()
                    if (c == '\n'.code) {
                        if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') {
                            sb.setLength(sb.length - 1)
                        }
                        return sb.toString()
                    }
                    sb.append(c.toChar())
                }
            }

            override fun close() {
                delegate.close()
            }
        }

        /**
         * Terapkan proxy ke semua WebView via ProxyController.
         * Panggil setelah loadProxy() atau saat user update setting.
         */
        fun applySystemProxy(config: ProxyConfig?, onComplete: ((Boolean) -> Unit)? = null) {
            installJvmProxyAuthenticator(config)
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                onComplete?.invoke(false)
                return
            }

            val controller = ProxyController.getInstance()

            if (config == null) {
                // Clear proxy
                controller.clearProxyOverride({ it.run() }) {
                    onComplete?.invoke(true)
                }
            } else {
                val proxyConfig = androidx.webkit.ProxyConfig.Builder()
                    .addProxyRule(config.proxyUrl)
                    .addDirect() // fallback jika proxy gagal
                    .build()

                controller.setProxyOverride(proxyConfig, { it.run() }) {
                    onComplete?.invoke(true)
                }
            }
        }
    }
}
