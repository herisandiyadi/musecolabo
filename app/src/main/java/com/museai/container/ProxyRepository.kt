package com.museai.container

import android.content.Context
import android.util.Base64
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.net.Authenticator
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.URL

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
