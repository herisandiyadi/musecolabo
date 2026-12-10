package com.museai.container

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.webkit.WebViewCompat
import com.museai.container.ui.HomeTelemetry
import com.museai.container.ui.MuseAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TelemetryCollector(private val context: Context) {

    data class NetworkProbeResult(
        val online: Boolean,
        val latencyMs: Long?,
        val httpStatus: Int?,
        val publicIp: String?,
        val publicCountry: String?,
        val publicCountryCode: String?,
        val isUsingProxy: Boolean,
        val proxyFallbackDirect: Boolean,
        val updatedAtText: String
    )

    private data class MuseReachability(
        val reachable: Boolean,
        val statusCode: Int?,
        val latencyMs: Long?
    )

    private data class IpGeoInfo(
        val ip: String,
        val countryName: String?,
        val countryCode: String?,
        val latencyMs: Long
    )

    private data class RouteProbeResult(
        val online: Boolean,
        val latencyMs: Long?,
        val httpStatus: Int?,
        val ipGeo: IpGeoInfo?
    )

    fun collectLocalSnapshot(
        multiProfileSupported: Boolean,
        warmWebViewCount: Int,
        cookieProfileCount: Int,
        previous: HomeTelemetry
    ): HomeTelemetry {
        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)).toInt()
        val heapMaxMb = (runtime.maxMemory() / (1024 * 1024)).toInt().coerceAtLeast(1)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamBytes = memInfo.totalMem.coerceAtLeast(1L)
        val usedRamBytes = (totalRamBytes - memInfo.availMem).coerceAtLeast(0L)
        val totalRamGb = totalRamBytes / (1024f * 1024f * 1024f)
        val usedRamGb = usedRamBytes / (1024f * 1024f * 1024f)
        val ramPercent = ((usedRamBytes * 100L) / totalRamBytes).toInt().coerceIn(0, 100)

        val storageBytes = calculateAppWebDataSize()
        val freeGb = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes / (1024f * 1024f * 1024f)
        }.getOrDefault(0f)

        val webViewVersion = runCatching {
            WebViewCompat.getCurrentWebViewPackage(context)?.versionName ?: "System WebView"
        }.getOrDefault("System WebView")

        return previous.copy(
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            deviceRamUsedGb = usedRamGb,
            deviceRamTotalGb = totalRamGb,
            deviceRamPercent = ramPercent,
            profileStorageBytes = storageBytes,
            deviceFreeGb = freeGb,
            webViewVersion = webViewVersion,
            multiProfileSupported = multiProfileSupported,
            warmWebViewCount = warmWebViewCount,
            cookieProfileCount = cookieProfileCount,
            lastUpdatedText = formatNow()
        )
    }

    /**
     * Menguji konektivitas ke muse.ai sekaligus mendeteksi IP publik & negara aktif.
     * Bila proxy dikonfigurasi, menguji rute proxy terlebih dahulu lalu fallback direct jika gagal.
     */
    suspend fun probeNetworkStatus(): NetworkProbeResult = withContext(Dispatchers.IO) {
        val hasProxy = ProxyRepository(context).loadProxy() != null
        if (hasProxy) {
            val proxied = probeRoute(useProxy = true)
            if (proxied.online) {
                return@withContext NetworkProbeResult(
                    online = true,
                    latencyMs = proxied.latencyMs,
                    httpStatus = proxied.httpStatus,
                    publicIp = proxied.ipGeo?.ip,
                    publicCountry = proxied.ipGeo?.countryName,
                    publicCountryCode = proxied.ipGeo?.countryCode,
                    isUsingProxy = true,
                    proxyFallbackDirect = false,
                    updatedAtText = formatNow()
                )
            }
            val direct = probeRoute(useProxy = false)
            if (direct.online) {
                return@withContext NetworkProbeResult(
                    online = true,
                    latencyMs = direct.latencyMs,
                    httpStatus = direct.httpStatus,
                    publicIp = direct.ipGeo?.ip,
                    publicCountry = direct.ipGeo?.countryName,
                    publicCountryCode = direct.ipGeo?.countryCode,
                    isUsingProxy = false,
                    proxyFallbackDirect = true,
                    updatedAtText = formatNow()
                )
            }
            return@withContext NetworkProbeResult(
                online = false,
                latencyMs = null,
                httpStatus = null,
                publicIp = null,
                publicCountry = null,
                publicCountryCode = null,
                isUsingProxy = false,
                proxyFallbackDirect = false,
                updatedAtText = formatNow()
            )
        }

        val direct = probeRoute(useProxy = false)
        NetworkProbeResult(
            online = direct.online,
            latencyMs = direct.latencyMs,
            httpStatus = direct.httpStatus,
            publicIp = direct.ipGeo?.ip,
            publicCountry = direct.ipGeo?.countryName,
            publicCountryCode = direct.ipGeo?.countryCode,
            isUsingProxy = false,
            proxyFallbackDirect = false,
            updatedAtText = formatNow()
        )
    }

    private suspend fun probeRoute(useProxy: Boolean): RouteProbeResult = coroutineScope {
        val museDeferred = async { probeMuseReachability(useProxy) }
        val ipDeferred = async { fetchPublicIpGeo(useProxy) }
        val museResult = museDeferred.await()
        val ipGeo = ipDeferred.await()
        val fallbackOnline = if (!museResult.reachable && ipGeo == null) {
            probeConnectivityFallback(useProxy)
        } else {
            false
        }
        RouteProbeResult(
            online = museResult.reachable || ipGeo != null || fallbackOnline,
            latencyMs = museResult.latencyMs ?: ipGeo?.latencyMs,
            httpStatus = museResult.statusCode,
            ipGeo = ipGeo
        )
    }

    private fun probeMuseReachability(useProxy: Boolean): MuseReachability {
        val primary = attemptMuseGet(
            url = "${MuseAccount.MUSE_BASE_URL}/favicon.ico",
            useProxy = useProxy,
            extraHeaders = mapOf(
                "User-Agent" to BROWSER_USER_AGENT,
                "Accept" to "image/avif,image/webp,*/*"
            )
        )
        if (primary.reachable) return primary

        return attemptMuseGet(
            url = MuseAccount.MUSE_BASE_URL,
            useProxy = useProxy,
            extraHeaders = mapOf(
                "User-Agent" to BROWSER_USER_AGENT,
                "Accept" to "text/html,*/*",
                "Range" to "bytes=0-0"
            )
        )
    }

    private fun attemptMuseGet(
        url: String,
        useProxy: Boolean,
        extraHeaders: Map<String, String>
    ): MuseReachability {
        val startNs = System.nanoTime()
        return runCatching {
            ProxyRepository.executeGet(
                context = context,
                initialUrl = url,
                useProxy = useProxy,
                connectTimeoutMs = 9_000,
                readTimeoutMs = 10_000,
                maxRedirects = 4
            ) { _, _ -> extraHeaders }.use { resp ->
                val elapsed = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                MuseReachability(
                    reachable = resp.statusCode in 100..599,
                    statusCode = resp.statusCode,
                    latencyMs = elapsed
                )
            }
        }.getOrElse {
            MuseReachability(reachable = false, statusCode = null, latencyMs = null)
        }
    }

    private fun fetchPublicIpGeo(useProxy: Boolean): IpGeoInfo? {
        return fetchFromCloudflareTrace(useProxy)
            ?: fetchFromIpWhoIs(useProxy)
            ?: fetchFromIpInfo(useProxy)
    }

    private fun fetchFromCloudflareTrace(useProxy: Boolean): IpGeoInfo? {
        val startNs = System.nanoTime()
        return runCatching {
            ProxyRepository.executeGet(
                context = context,
                initialUrl = "https://www.cloudflare.com/cdn-cgi/trace",
                useProxy = useProxy,
                connectTimeoutMs = 8_000,
                readTimeoutMs = 8_000
            ) { _, _ ->
                mapOf("User-Agent" to BROWSER_USER_AGENT)
            }.use { resp ->
                if (resp.statusCode !in 200..299) return@runCatching null
                val text = readSmallBodyUtf8(resp)
                var ip: String? = null
                var loc: String? = null
                text.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("ip=")) {
                        ip = trimmed.substringAfter("ip=").trim()
                    } else if (trimmed.startsWith("loc=")) {
                        loc = trimmed.substringAfter("loc=").trim().uppercase()
                    }
                }
                val cleanIp = validIpOrNull(ip) ?: return@runCatching null
                val cleanCode = validCountryCodeOrNull(loc)
                val country = resolveCountryName(cleanCode, null)
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                IpGeoInfo(cleanIp, country, cleanCode, latency)
            }
        }.getOrNull()
    }

    private fun fetchFromIpWhoIs(useProxy: Boolean): IpGeoInfo? {
        val startNs = System.nanoTime()
        return runCatching {
            ProxyRepository.executeGet(
                context = context,
                initialUrl = "https://ipwho.is/",
                useProxy = useProxy,
                connectTimeoutMs = 8_000,
                readTimeoutMs = 8_000
            ) { _, _ ->
                mapOf(
                    "User-Agent" to BROWSER_USER_AGENT,
                    "Accept" to "application/json"
                )
            }.use { resp ->
                if (resp.statusCode !in 200..299) return@runCatching null
                val obj = JSONObject(readSmallBodyUtf8(resp))
                if (!obj.optBoolean("success", true)) return@runCatching null
                val cleanIp = validIpOrNull(obj.optString("ip", "")) ?: return@runCatching null
                val cleanCode = validCountryCodeOrNull(obj.optString("country_code", ""))
                val rawCountry = obj.optString("country", "").trim()
                val country = resolveCountryName(cleanCode, rawCountry)
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                IpGeoInfo(cleanIp, country, cleanCode, latency)
            }
        }.getOrNull()
    }

    private fun fetchFromIpInfo(useProxy: Boolean): IpGeoInfo? {
        val startNs = System.nanoTime()
        return runCatching {
            ProxyRepository.executeGet(
                context = context,
                initialUrl = "https://ipinfo.io/json",
                useProxy = useProxy,
                connectTimeoutMs = 8_000,
                readTimeoutMs = 8_000
            ) { _, _ ->
                mapOf(
                    "User-Agent" to BROWSER_USER_AGENT,
                    "Accept" to "application/json"
                )
            }.use { resp ->
                if (resp.statusCode !in 200..299) return@runCatching null
                val obj = JSONObject(readSmallBodyUtf8(resp))
                val cleanIp = validIpOrNull(obj.optString("ip", "")) ?: return@runCatching null
                val cleanCode = validCountryCodeOrNull(obj.optString("country", ""))
                val country = resolveCountryName(cleanCode, null)
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                IpGeoInfo(cleanIp, country, cleanCode, latency)
            }
        }.getOrNull()
    }

    private fun probeConnectivityFallback(useProxy: Boolean): Boolean {
        return runCatching {
            ProxyRepository.executeGet(
                context = context,
                initialUrl = "https://www.gstatic.com/generate_204",
                useProxy = useProxy,
                connectTimeoutMs = 6_000,
                readTimeoutMs = 6_000
            ) { _, _ ->
                mapOf("User-Agent" to BROWSER_USER_AGENT)
            }.use { resp ->
                resp.statusCode in 200..399
            }
        }.getOrDefault(false)
    }

    private fun readSmallBodyUtf8(resp: ProxyRepository.HttpStreamResponse, maxBytes: Int = 8192): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val n = resp.body.read(buf, 0, toRead)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun validIpOrNull(raw: String?): String? {
        val clean = raw?.trim()?.takeIf {
            it.length in 7..45 && !it.contains('<') && !it.contains(' ')
        } ?: return null
        return clean
    }

    private fun validCountryCodeOrNull(raw: String?): String? {
        val clean = raw?.trim()?.uppercase().orEmpty()
        if (clean.length != 2 || clean == "XX" || clean == "T1") return null
        if (clean[0] !in 'A'..'Z' || clean[1] !in 'A'..'Z') return null
        return clean
    }

    private fun resolveCountryName(countryCode: String?, rawName: String?): String? {
        if (countryCode != null) {
            val localizedId = Locale("", countryCode).getDisplayCountry(Locale("id", "ID"))
                .trim()
                .takeIf { it.isNotEmpty() && !it.equals(countryCode, ignoreCase = true) }
            val english = Locale("", countryCode).getDisplayCountry(Locale.ENGLISH)
                .trim()
                .takeIf { it.isNotEmpty() && !it.equals(countryCode, ignoreCase = true) }
            return localizedId ?: rawName?.takeIf { it.isNotBlank() } ?: english
        }
        return rawName?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun calculateAppWebDataSize(): Long {
        val dataDir = context.applicationInfo.dataDir?.let(::File)
        val webViewDirs = dataDir
            ?.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("app_webview") }
            .orEmpty()
        val candidates = webViewDirs + listOf(context.cacheDir, context.filesDir)
        return candidates.sumOf { dirSize(it) }
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) {
            total += dirSize(child)
        }
        return total
    }

    private fun formatNow(): String {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return fmt.format(Date())
    }

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
