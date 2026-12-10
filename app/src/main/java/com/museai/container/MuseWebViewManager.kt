package com.museai.container

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.museai.container.ui.MuseAccount
import com.museai.container.ui.MuseUsageQuota
import org.json.JSONObject

class MuseWebViewManager {
    private val cachedWebViews = LinkedHashMap<String, WebView>(4, 0.75f, true)
    private val progressCallbacks = mutableMapOf<String, (Int) -> Unit>()
    private val usageCallbacks = mutableMapOf<String, (MuseUsageQuota, Boolean) -> Unit>()
    private val syncFailedCallbacks = mutableMapOf<String, () -> Unit>()
    private val rendererGoneCallbacks = mutableMapOf<String, () -> Unit>()
    private val permissionCallbacks = mutableMapOf<String, (PermissionRequest) -> Unit>()
    private val permissionCanceledCallbacks = mutableMapOf<String, (PermissionRequest) -> Unit>()
    private val identityCallbacks = mutableMapOf<String, (String) -> Unit>()
    private val sessionStatusCallbacks = mutableMapOf<String, (String?, String?, Boolean) -> Unit>()
    private val incomingMessageCallbacks = mutableMapOf<String, (String) -> Unit>()
    private val approvalsCallbacks = mutableMapOf<String, (Int) -> Unit>()
    private val scheduledTasksCallbacks = mutableMapOf<String, (List<String>) -> Unit>()

    fun setAccountEventCallbacks(
        accountId: String,
        onIdentityDetected: (String) -> Unit,
        onSessionStatus: (vmState: String?, vmName: String?, expired: Boolean) -> Unit,
        onIncomingMessage: (String) -> Unit,
        onApprovalsUpdated: (Int) -> Unit,
        onScheduledTasksUpdated: (List<String>) -> Unit
    ) {
        identityCallbacks[accountId] = onIdentityDetected
        sessionStatusCallbacks[accountId] = onSessionStatus
        incomingMessageCallbacks[accountId] = onIncomingMessage
        approvalsCallbacks[accountId] = onApprovalsUpdated
        scheduledTasksCallbacks[accountId] = onScheduledTasksUpdated
    }

    fun triggerWebAction(accountId: String, testId: String): Boolean {
        val webView = cachedWebViews[accountId] ?: return false
        val safeId = JSONObject.quote(testId)
        webView.post {
            webView.evaluateJavascript(
                "(function(){var el=document.querySelector('[data-testid='+$safeId+']');if(el){el.click();return true;}return false;})()",
                null
            )
        }
        return true
    }

    val isMultiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    val warmAccountIds: Set<String>
        get() = cachedWebViews.keys.toSet()

    /** WebView yang sedang tersimpan untuk akun ini, tanpa membuat baru. */
    fun peekWebView(accountId: String): WebView? = cachedWebViews[accountId]

    val warmCount: Int
        get() = cachedWebViews.size

    fun accountsWithCookies(accountIds: List<String>): Set<String> {
        if (!isMultiProfileSupported) return emptySet()
        val store = ProfileStore.getInstance()
        return buildSet {
            accountIds.forEach { id ->
                val hasCookie = runCatching {
                    store.getProfile(id)?.cookieManager?.hasCookies() == true
                }.getOrDefault(false)
                if (hasCookie) add(id)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(
        context: Context,
        account: MuseAccount,
        onProgressChanged: (Int) -> Unit,
        onUsageCaptured: (MuseUsageQuota, isManual: Boolean) -> Unit,
        onUsageSyncFailed: () -> Unit,
        onRendererGone: () -> Unit,
        onShowFileChooser: (
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: WebChromeClient.FileChooserParams
        ) -> Boolean,
        onPermissionRequest: ((PermissionRequest) -> Unit)? = null,
        onPermissionRequestCanceled: ((PermissionRequest) -> Unit)? = null
    ): WebView {
        progressCallbacks[account.id] = onProgressChanged
        usageCallbacks[account.id] = onUsageCaptured
        syncFailedCallbacks[account.id] = onUsageSyncFailed
        rendererGoneCallbacks[account.id] = onRendererGone
        if (onPermissionRequest != null) {
            permissionCallbacks[account.id] = onPermissionRequest
        }
        if (onPermissionRequestCanceled != null) {
            permissionCanceledCallbacks[account.id] = onPermissionRequestCanceled
        }
        pauseOtherWebViews(exceptId = account.id)

        cachedWebViews[account.id]?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            existing.post {
                existing.resumeTimers()
                existing.onResume()
                existing.requestLayout()
                existing.invalidate()
                if (existing.url.isNullOrBlank() || existing.url == "about:blank") {
                    existing.loadUrl(account.targetUrl)
                } else {
                    existing.evaluateJavascript("window.__museSyncUsageNow && window.__museSyncUsageNow(false)", null)
                }
            }
            return existing
        }

        evictOldestWarmIfNeeded(exceptId = account.id)

        if (isMultiProfileSupported) {
            ProfileStore.getInstance().getOrCreateProfile(account.id)
        }

        val webView = WebView(context).apply {
            // Assign isolated profile immediately before touching WebSettings or navigation
            configureIsolatedProfile(this, account.id)

            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF060A07.toInt())
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    val wv = v as? WebView ?: return
                    nudgeWebViewPaint(wv)
                }

                override fun onViewDetachedFromWindow(v: View) {
                    (v as? WebView)?.onPause()
                }
            })

            settings.apply {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                allowFileAccess = true
                allowContentAccess = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
            }

            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                runCatching {
                    WebViewCompat.addDocumentStartJavaScript(this, DOWNLOAD_INTERCEPTOR_JS, setOf("*"))
                }
            }

            addJavascriptInterface(MuseUsageBridge(account.id), "MuseContainerBridge")
            addJavascriptInterface(MuseDownloadBridge(context.applicationContext, account.id), "MuseDownloadBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase() ?: return false
                    if (scheme == "https" || scheme == "http") {
                        return false
                    }
                    if (request.isForMainFrame && scheme == "blob") {
                        val jsUrl = JSONObject.quote(uri.toString())
                        view?.evaluateJavascript(
                            "window.__museStreamBlobUrl && window.__museStreamBlobUrl($jsUrl, 'muse_download', '')",
                            null
                        )
                        return true
                    }
                    if (request.isForMainFrame && scheme == "data" && request.hasGesture()) {
                        MuseDownloadController.enqueueDataUrlDownload(
                            context = context,
                            dataUrl = uri.toString(),
                            suggestedName = null,
                            fallbackMime = null
                        )
                        return true
                    }
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    view?.evaluateJavascript(DOWNLOAD_INTERCEPTOR_JS, null)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view != null) {
                        view.evaluateJavascript(DOWNLOAD_INTERCEPTOR_JS, null)
                        if (url?.contains("muse.ai", ignoreCase = true) == true) {
                            view.evaluateJavascript(USAGE_OBSERVER_JS, null)
                        }
                    }
                }

                private var lastAuthAttemptKey: String? = null

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?
                ) {
                    if (handler == null) return
                    val proxy = ProxyRepository(context).loadProxy()
                    val cleanHost = host?.trim().orEmpty()
                    val matchesProxy = proxy != null &&
                        proxy.user.isNotEmpty() &&
                        (cleanHost.equals(proxy.host, ignoreCase = true) ||
                            cleanHost.equals("${proxy.host}:${proxy.port}", ignoreCase = true))
                    val attemptKey = "$cleanHost|${realm.orEmpty()}"

                    if (matchesProxy && proxy != null && lastAuthAttemptKey != attemptKey) {
                        lastAuthAttemptKey = attemptKey
                        handler.proceed(proxy.user, proxy.pass)
                    } else {
                        lastAuthAttemptKey = null
                        handler.cancel()
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    destroyWebView(account.id, clearCache = false)
                    rendererGoneCallbacks[account.id]?.invoke()
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressCallbacks[account.id]?.invoke(newProgress)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null || fileChooserParams == null) {
                        return false
                    }
                    return onShowFileChooser(filePathCallback, fileChooserParams)
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val handler = permissionCallbacks[account.id]
                    if (handler != null) {
                        handler(request)
                    } else {
                        request.deny()
                    }
                }

                override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                    if (request == null) return
                    permissionCanceledCallbacks[account.id]?.invoke(request)
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                enqueueDownload(
                    context = context,
                    webView = this,
                    profileId = account.id,
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimetype
                )
            }
        }

        cachedWebViews[account.id] = webView
        return webView
    }

    private fun configureIsolatedProfile(webView: WebView, profileId: String) {
        if (isMultiProfileSupported) {
            val profile = ProfileStore.getInstance().getOrCreateProfile(profileId)
            WebViewCompat.setProfile(webView, profileId)
            profile.cookieManager.setAcceptCookie(true)
            profile.cookieManager.setAcceptThirdPartyCookies(webView, true)
        } else {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }
    }

    private fun enqueueDownload(
        context: Context,
        webView: WebView,
        profileId: String,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    ) {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = uri?.scheme?.lowercase().orEmpty()
        val headerFileName = MuseDownloadController.parseContentDispositionFileName(contentDisposition)

        if (scheme == "blob") {
            val blobSuggested = headerFileName ?: MuseDownloadController.resolveDownloadFileName(
                url = null,
                contentDisposition = contentDisposition,
                mimeType = mimeType,
                suggestedName = "muse_download"
            )
            val jsUrl = JSONObject.quote(url)
            val jsName = JSONObject.quote(blobSuggested)
            val jsMime = JSONObject.quote(mimeType)
            webView.evaluateJavascript(
                """
                (function() {
                    if (window.__museStreamBlobUrl) {
                        window.__museStreamBlobUrl($jsUrl, $jsName, $jsMime);
                    } else if (window.MuseDownloadBridge) {
                        window.MuseDownloadBridge.failStream('', 'Hook unduhan blob belum siap', $jsName);
                    }
                })();
                """.trimIndent(),
                null
            )
            return
        }

        if (scheme == "data") {
            MuseDownloadController.enqueueDataUrlDownload(
                context = context,
                dataUrl = url,
                suggestedName = headerFileName,
                fallbackMime = mimeType.takeIf { it.isNotBlank() }
            )
            return
        }

        if (scheme != "https" && scheme != "http") {
            Toast.makeText(
                context,
                "Unduhan skema $scheme belum didukung langsung.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val pageUrl = webView.url
        val guessedName = MuseDownloadController.resolveDownloadFileName(
            url = url,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            suggestedName = headerFileName
        )
        MuseDownloadController.enqueueHttpDownload(
            context = context,
            url = url,
            profileId = profileId,
            isMultiProfileSupported = isMultiProfileSupported,
            suggestedName = headerFileName,
            contentDisposition = contentDisposition.takeIf { it.isNotBlank() },
            mimeType = mimeType.takeIf { it.isNotBlank() },
            userAgent = userAgent.takeIf { it.isNotBlank() },
            referer = pageUrl?.takeIf { it.isNotBlank() },
            source = "WebView",
            onSameOriginFallback = createSameOriginFallback(
                profileId = profileId,
                url = url,
                pageUrl = pageUrl,
                suggestedName = guessedName,
                mimeType = mimeType.takeIf { it.isNotBlank() }
            )
        )
    }

    private fun createSameOriginFallback(
        profileId: String,
        url: String,
        pageUrl: String?,
        suggestedName: String?,
        mimeType: String?
    ): ((String) -> Boolean)? {
        val targetOrigin = originOf(url) ?: return null
        val pageOrigin = originOf(pageUrl) ?: return null
        if (!targetOrigin.equals(pageOrigin, ignoreCase = true)) return null
        return { taskId ->
            val webView = peekWebView(profileId)
            if (webView == null) {
                false
            } else {
                val jsTaskId = JSONObject.quote(taskId)
                val jsUrl = JSONObject.quote(url)
                val jsName = JSONObject.quote(suggestedName.orEmpty())
                val jsMime = JSONObject.quote(mimeType.orEmpty())
                Handler(Looper.getMainLooper()).post {
                    webView.evaluateJavascript(
                        "window.__museStreamFetchUrl && window.__museStreamFetchUrl($jsTaskId, $jsUrl, $jsName, $jsMime)",
                        null
                    )
                }
                true
            }
        }
    }

    private fun originOf(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val port = uri.port
        return if (port == -1) "$scheme://$host" else "$scheme://$host:$port"
    }

    inner class MuseDownloadBridge(
        private val appContext: Context,
        private val profileId: String
    ) {
        @JavascriptInterface
        fun startStream(
            existingTaskId: String,
            fileName: String,
            mimeType: String,
            totalBytes: Long,
            source: String
        ): String {
            return MuseDownloadController.startStreamSession(
                context = appContext,
                fileName = fileName,
                mimeType = mimeType,
                totalBytes = totalBytes,
                source = source.ifBlank { "WebView" },
                existingTaskId = existingTaskId.takeIf { it.isNotBlank() }
            )
        }

        @JavascriptInterface
        fun appendChunk(taskId: String, base64Chunk: String): Boolean {
            return MuseDownloadController.appendStreamChunk(appContext, taskId, base64Chunk)
        }

        @JavascriptInterface
        fun finishStream(taskId: String) {
            MuseDownloadController.finishStreamSession(appContext, taskId)
        }

        @JavascriptInterface
        fun failStream(taskId: String, message: String, fileName: String) {
            MuseDownloadController.failStreamSession(
                context = appContext,
                taskId = taskId,
                message = message,
                fallbackName = fileName.ifBlank { "muse_download" }
            )
        }

        @JavascriptInterface
        fun saveDataUrl(dataUrl: String, fileName: String, mimeType: String) {
            MuseDownloadController.enqueueDataUrlDownload(
                context = appContext,
                dataUrl = dataUrl,
                suggestedName = fileName.takeIf { it.isNotBlank() },
                fallbackMime = mimeType.takeIf { it.isNotBlank() }
            )
        }

        @JavascriptInterface
        fun downloadHttpNative(
            url: String,
            fileName: String,
            mimeType: String,
            userAgent: String,
            referer: String
        ) {
            MuseDownloadController.enqueueHttpDownload(
                context = appContext,
                url = url,
                profileId = profileId,
                isMultiProfileSupported = isMultiProfileSupported,
                suggestedName = fileName.takeIf { it.isNotBlank() },
                mimeType = mimeType.takeIf { it.isNotBlank() },
                userAgent = userAgent.takeIf { it.isNotBlank() },
                referer = referer.takeIf { it.isNotBlank() },
                source = "WebView",
                onSameOriginFallback = createSameOriginFallback(
                    profileId = profileId,
                    url = url,
                    pageUrl = referer,
                    suggestedName = fileName.takeIf { it.isNotBlank() },
                    mimeType = mimeType.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    fun pauseOtherWebViews(exceptId: String? = null) {
        cachedWebViews.forEach { (id, webView) ->
            if (id != exceptId) {
                runCatching {
                    webView.keepScreenOn = false
                    webView.onPause()
                }
            }
        }
    }

    fun pauseAllWebViews() {
        pauseOtherWebViews(exceptId = null)
    }

    fun resumeActiveWebView(accountId: String) {
        val webView = cachedWebViews[accountId] ?: return
        runCatching {
            nudgeWebViewPaint(webView)
        }
    }

    private fun nudgeWebViewPaint(webView: WebView) {
        webView.keepScreenOn = true
        webView.resumeTimers()
        webView.onResume()
        webView.post {
            webView.requestLayout()
            webView.invalidate()
            webView.evaluateJavascript(
                "(function(){try{requestAnimationFrame(function(){if(document.documentElement){document.documentElement.style.opacity='0.999';requestAnimationFrame(function(){document.documentElement.style.opacity='';});}});}catch(e){}})()",
                null
            )
        }
    }

    private fun evictOldestWarmIfNeeded(exceptId: String) {
        while (cachedWebViews.size >= MAX_WARM_WEBVIEWS) {
            val victim = cachedWebViews.keys.firstOrNull { it != exceptId } ?: break
            destroyWebView(victim, clearCache = false)
        }
    }

    fun flushAllCookies() {
        if (isMultiProfileSupported) {
            val store = ProfileStore.getInstance()
            cachedWebViews.keys.forEach { id ->
                runCatching { store.getProfile(id)?.cookieManager?.flush() }
            }
        } else {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    fun destroyWebView(profileId: String, clearCache: Boolean = true) {
        progressCallbacks.remove(profileId)
        usageCallbacks.remove(profileId)
        syncFailedCallbacks.remove(profileId)
        rendererGoneCallbacks.remove(profileId)
        permissionCallbacks.remove(profileId)
        permissionCanceledCallbacks.remove(profileId)
        identityCallbacks.remove(profileId)
        sessionStatusCallbacks.remove(profileId)
        incomingMessageCallbacks.remove(profileId)
        approvalsCallbacks.remove(profileId)
        scheduledTasksCallbacks.remove(profileId)
        val webView = cachedWebViews.remove(profileId) ?: return
        webView.keepScreenOn = false
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        if (clearCache) {
            webView.clearCache(true)
        }
        webView.removeAllViews()
        webView.destroy()
    }

    fun resetOrDeleteProfile(profileId: String) {
        destroyWebView(profileId, clearCache = true)

        if (isMultiProfileSupported) {
            val profileStore = ProfileStore.getInstance()
            val profile = runCatching { profileStore.getProfile(profileId) }.getOrNull()
            if (profile != null) {
                profile.cookieManager.removeAllCookies(null)
                profile.cookieManager.flush()
                profile.webStorage.deleteAllData()
                runCatching { profileStore.deleteProfile(profileId) }
            }
        } else {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun destroyAll() {
        val keys = cachedWebViews.keys.toList()
        keys.forEach { destroyWebView(it, clearCache = false) }
    }

    fun scanUsageNow(webView: WebView) {
        webView.evaluateJavascript(USAGE_OBSERVER_JS) {
            webView.evaluateJavascript("window.__museSyncUsageNow && window.__museSyncUsageNow(true)", null)
        }
    }

    private inner class MuseUsageBridge(
        private val accountId: String
    ) {
        @JavascriptInterface
        fun onUsageParsed(jsonPayload: String, isManual: Boolean) {
            val parsed = runCatching {
                val obj = JSONObject(jsonPayload)
                MuseUsageQuota(
                    planName = obj.optString("planName", "").trim(),
                    weeklyUsedPercent = if (obj.has("weeklyUsedPercent") && !obj.isNull("weeklyUsedPercent")) {
                        obj.optInt("weeklyUsedPercent").coerceIn(0, 100)
                    } else {
                        null
                    },
                    weeklyResetText = obj.optString("weeklyResetText", "").trim(),
                    additionalUsedPercent = if (obj.has("additionalUsedPercent") && !obj.isNull("additionalUsedPercent")) {
                        obj.optInt("additionalUsedPercent").coerceIn(0, 100)
                    } else {
                        null
                    },
                    additionalLeftText = obj.optString("additionalLeftText", "").trim(),
                    additionalPermanent = obj.optBoolean("additionalPermanent", false),
                    syncedAtEpochMs = System.currentTimeMillis()
                )
            }.getOrNull() ?: return

            if (parsed.weeklyUsedPercent == null && parsed.additionalUsedPercent == null) return

            val webView = cachedWebViews[accountId]
            if (webView != null) {
                webView.post {
                    usageCallbacks[accountId]?.invoke(parsed, isManual)
                }
            } else {
                usageCallbacks[accountId]?.invoke(parsed, isManual)
            }
        }

        @JavascriptInterface
        fun onSyncFailed() {
            val webView = cachedWebViews[accountId]
            if (webView != null) {
                webView.post {
                    syncFailedCallbacks[accountId]?.invoke()
                }
            } else {
                syncFailedCallbacks[accountId]?.invoke()
            }
        }

        @JavascriptInterface
        fun onIdentityDetected(name: String) {
            val clean = name.trim()
            if (clean.isEmpty()) return
            postToWebView { identityCallbacks[accountId]?.invoke(clean) }
        }

        @JavascriptInterface
        fun onSessionStatus(vmState: String?, vmName: String?, expired: Boolean) {
            val cleanState = vmState?.trim()?.takeIf { it.isNotEmpty() }
            val cleanName = vmName?.trim()?.takeIf { it.isNotEmpty() }
            postToWebView { sessionStatusCallbacks[accountId]?.invoke(cleanState, cleanName, expired) }
        }

        @JavascriptInterface
        fun onIncomingMessage(preview: String) {
            val clean = preview.trim()
            postToWebView { incomingMessageCallbacks[accountId]?.invoke(clean) }
        }

        @JavascriptInterface
        fun onApprovalsUpdated(count: Int) {
            postToWebView { approvalsCallbacks[accountId]?.invoke(count.coerceAtLeast(0)) }
        }

        @JavascriptInterface
        fun onScheduledTasksUpdated(tasksJson: String) {
            val list = runCatching {
                val arr = org.json.JSONArray(tasksJson)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i, "").trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.getOrDefault(emptyList())
            postToWebView { scheduledTasksCallbacks[accountId]?.invoke(list) }
        }

        private fun postToWebView(block: () -> Unit) {
            val webView = cachedWebViews[accountId]
            if (webView != null) {
                webView.post(block)
            } else {
                block()
            }
        }
    }

    companion object {
        // v1.6.9: batas WebView hangat 3 -> 10 (Yagi: semua akun hangat saat
        // aplikasi dibuka). Tiap WebView makan RAM sendiri — kalau HP terasa
        // berat, turunkan lagi angka ini; eviction LRU tetap melindungi.
        private const val MAX_WARM_WEBVIEWS = 10
        private val DOWNLOAD_INTERCEPTOR_JS = """
            (function() {
              if (window.__museDlHookInstalled) return;
              window.__museDlHookInstalled = true;

              try {
                if ('showSaveFilePicker' in window) {
                  try { delete window.showSaveFilePicker; } catch (e) { window.showSaveFilePicker = undefined; }
                }
              } catch (e) {}

              var blobStore = window.__museBlobStore || (window.__museBlobStore = new Map());
              var origCreateObjectURL = URL.createObjectURL ? URL.createObjectURL.bind(URL) : null;
              var origRevokeObjectURL = URL.revokeObjectURL ? URL.revokeObjectURL.bind(URL) : null;

              function cleanupExpiredBlobs() {
                var now = Date.now();
                blobStore.forEach(function(entry, key) {
                  if (now - entry.ts > 180000) {
                    blobStore.delete(key);
                    if (origRevokeObjectURL) {
                      try { origRevokeObjectURL(key); } catch (e) {}
                    }
                  }
                });
              }

              if (origCreateObjectURL) {
                URL.createObjectURL = function(obj) {
                  var url = origCreateObjectURL(obj);
                  try {
                    if (obj && typeof obj.size === 'number' && typeof obj.slice === 'function') {
                      cleanupExpiredBlobs();
                      blobStore.set(url, { blob: obj, type: obj.type || '', ts: Date.now() });
                    }
                  } catch (e) {}
                  return url;
                };
              }

              if (origRevokeObjectURL) {
                URL.revokeObjectURL = function(url) {
                  if (blobStore.has(url)) {
                    setTimeout(function() {
                      var entry = blobStore.get(url);
                      if (entry && Date.now() - entry.ts >= 85000) {
                        blobStore.delete(url);
                        try { origRevokeObjectURL(url); } catch (e) {}
                      }
                    }, 90000);
                    return;
                  }
                  return origRevokeObjectURL(url);
                };
              }

              function uint8ToBase64(bytes) {
                var binary = '';
                var step = 8192;
                for (var i = 0; i < bytes.length; i += step) {
                  var sub = bytes.subarray(i, Math.min(i + step, bytes.length));
                  binary += String.fromCharCode.apply(null, sub);
                }
                return btoa(binary);
              }

              window.__museStreamBlob = async function(blob, fileName, mimeType, existingTaskId) {
                if (!window.MuseDownloadBridge) return false;
                var taskId = '';
                try {
                  var finalMime = mimeType || (blob && blob.type) || 'application/octet-stream';
                  var total = (blob && typeof blob.size === 'number') ? blob.size : -1;
                  taskId = window.MuseDownloadBridge.startStream(
                    existingTaskId || '',
                    fileName || 'muse_download',
                    finalMime,
                    total,
                    'WebView (blob)'
                  );
                  if (!taskId) return false;
                  var chunkSize = 262144;
                  var offset = 0;
                  while (offset < blob.size) {
                    var end = Math.min(offset + chunkSize, blob.size);
                    var buf = await blob.slice(offset, end).arrayBuffer();
                    var b64 = uint8ToBase64(new Uint8Array(buf));
                    var ok = window.MuseDownloadBridge.appendChunk(taskId, b64);
                    if (!ok) return false;
                    offset = end;
                  }
                  window.MuseDownloadBridge.finishStream(taskId);
                  return true;
                } catch (err) {
                  if (window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.failStream(taskId, String(err || 'blob gagal'), fileName || 'muse_download');
                  }
                  return false;
                }
              };

              var recentBlobUrls = window.__museRecentBlobUrls || (window.__museRecentBlobUrls = new Map());
              window.__museStreamBlobUrl = async function(blobUrl, fileName, mimeType) {
                try {
                  var now = Date.now();
                  var prev = recentBlobUrls.get(blobUrl);
                  if (prev && now - prev < 1200) return true;
                  recentBlobUrls.set(blobUrl, now);
                  var entry = blobStore.get(blobUrl);
                  if (entry && entry.blob) {
                    return await window.__museStreamBlob(entry.blob, fileName, mimeType || entry.type, '');
                  }
                  var resp = await fetch(blobUrl);
                  if (!resp.ok) throw new Error('HTTP ' + resp.status);
                  var blob = await resp.blob();
                  return await window.__museStreamBlob(blob, fileName, mimeType || blob.type, '');
                } catch (err) {
                  if (window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.failStream('', String(err || 'blob fetch gagal'), fileName || 'muse_download');
                  }
                  return false;
                }
              };

              function parseDispositionName(disp) {
                if (!disp) return '';
                var mStar = disp.match(/filename\*\s*=\s*"?([^";]+)"?/i);
                if (mStar && mStar[1]) {
                  var raw = mStar[1].trim().replace(/^"|"$/g, '');
                  var idx = raw.indexOf("''");
                  var val = idx >= 0 ? raw.slice(idx + 2) : raw;
                  try { return decodeURIComponent(val); } catch (e) { return val; }
                }
                var mStd = disp.match(/filename\s*=\s*(?:"([^"]*)"|([^;\r\n]+))/i);
                if (mStd) {
                  return (mStd[1] || mStd[2] || '').trim().replace(/^"|"$/g, '');
                }
                return '';
              }

              window.__museStreamFetchUrl = async function(existingTaskId, url, fileName, mimeType) {
                var taskId = existingTaskId || '';
                var started = false;
                try {
                  var resp = await fetch(url, { credentials: 'include' });
                  if (!resp.ok) throw new Error('HTTP ' + resp.status);
                  if (resp.redirected && resp.url) {
                    try {
                      if (new URL(resp.url).origin !== location.origin) {
                        throw new Error('CROSS_ORIGIN_REDIRECT');
                      }
                    } catch (uErr) {
                      if (uErr && uErr.message === 'CROSS_ORIGIN_REDIRECT') throw uErr;
                    }
                  }
                  var disp = resp.headers.get('content-disposition') || '';
                  var ct = resp.headers.get('content-type') || mimeType || 'application/octet-stream';
                  var lenHdr = resp.headers.get('content-length');
                  var total = lenHdr ? parseInt(lenHdr, 10) : -1;
                  if (isNaN(total)) total = -1;
                  var resolvedName = parseDispositionName(disp) || fileName || 'muse_download';
                  if (!window.MuseDownloadBridge) return false;
                  taskId = window.MuseDownloadBridge.startStream(
                    existingTaskId || '',
                    resolvedName,
                    ct,
                    total,
                    'WebView'
                  );
                  started = true;
                  if (resp.body && resp.body.getReader) {
                    var reader = resp.body.getReader();
                    var pending = new Uint8Array(0);
                    var flushSize = 262144;
                    while (true) {
                      var step = await reader.read();
                      if (step.done) break;
                      var val = step.value;
                      if (val && val.length) {
                        var merged = new Uint8Array(pending.length + val.length);
                        merged.set(pending, 0);
                        merged.set(val, pending.length);
                        pending = merged;
                        while (pending.length >= flushSize) {
                          var slice = pending.subarray(0, flushSize);
                          pending = pending.subarray(flushSize);
                          if (!window.MuseDownloadBridge.appendChunk(taskId, uint8ToBase64(slice))) {
                            try { await reader.cancel(); } catch (e) {}
                            return false;
                          }
                        }
                      }
                    }
                    if (pending.length > 0) {
                      if (!window.MuseDownloadBridge.appendChunk(taskId, uint8ToBase64(pending))) {
                        return false;
                      }
                    }
                    window.MuseDownloadBridge.finishStream(taskId);
                    return true;
                  } else {
                    var blob = await resp.blob();
                    return await window.__museStreamBlob(blob, resolvedName, ct, taskId);
                  }
                } catch (err) {
                  if (!started && !existingTaskId && window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.downloadHttpNative(
                      url,
                      fileName || '',
                      mimeType || '',
                      navigator.userAgent || '',
                      location.href || ''
                    );
                    return true;
                  }
                  if (window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.failStream(taskId, String(err || 'fetch gagal'), fileName || 'muse_download');
                  }
                  return false;
                }
              };

              function handleDownloadUrl(rawHref, downloadName) {
                if (!rawHref) return false;
                var href = String(rawHref).trim();
                var lower = href.toLowerCase();
                if (lower.indexOf('blob:') === 0) {
                  window.__museStreamBlobUrl(href, downloadName || 'muse_download', '');
                  return true;
                }
                if (lower.indexOf('data:') === 0) {
                  if (window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.saveDataUrl(href, downloadName || 'muse_download', '');
                    return true;
                  }
                  return false;
                }
                if (downloadName !== null && downloadName !== undefined && (lower.indexOf('http:') === 0 || lower.indexOf('https:') === 0)) {
                  var absUrl = href;
                  try { absUrl = new URL(href, location.href).href; } catch (e) {}
                  try {
                    var parsed = new URL(absUrl);
                    if (parsed.origin === location.origin) {
                      window.__museStreamFetchUrl('', absUrl, downloadName, '');
                      return true;
                    }
                  } catch (e) {}
                  if (window.MuseDownloadBridge) {
                    window.MuseDownloadBridge.downloadHttpNative(
                      absUrl,
                      downloadName,
                      '',
                      navigator.userAgent || '',
                      location.href || ''
                    );
                    return true;
                  }
                }
                return false;
              }

              function shouldInterceptAnchor(a) {
                if (!a || !a.getAttribute) return false;
                var rawHref = a.getAttribute('href') || '';
                if (!rawHref) return false;
                var lower = rawHref.trim().toLowerCase();
                if (lower.indexOf('blob:') === 0 || lower.indexOf('data:') === 0) return true;
                return a.hasAttribute('download');
              }

              function triggerAnchorIntercept(a) {
                var now = Date.now();
                if (a.__museDlHandledAt && now - a.__museDlHandledAt < 1000) return true;
                a.__museDlHandledAt = now;
                var rawHref = a.getAttribute('href') || a.href || '';
                var dlName = a.hasAttribute('download') ? (a.getAttribute('download') || '') : '';
                return handleDownloadUrl(rawHref, a.hasAttribute('download') ? dlName : null);
              }

              var origAnchorClick = HTMLAnchorElement.prototype.click;
              HTMLAnchorElement.prototype.click = function() {
                try {
                  if (shouldInterceptAnchor(this) && triggerAnchorIntercept(this)) {
                    return;
                  }
                } catch (e) {}
                return origAnchorClick.apply(this, arguments);
              };

              var origHtmlElClick = HTMLElement.prototype.click;
              HTMLElement.prototype.click = function() {
                try {
                  if (this.tagName === 'A' && shouldInterceptAnchor(this) && triggerAnchorIntercept(this)) {
                    return;
                  }
                } catch (e) {}
                return origHtmlElClick.apply(this, arguments);
              };

              document.addEventListener('click', function(e) {
                try {
                  var t = e.target;
                  var a = t && t.closest ? t.closest('a[href]') : null;
                  if (!a) return;
                  if (shouldInterceptAnchor(a) && triggerAnchorIntercept(a)) {
                    e.preventDefault();
                    e.stopPropagation();
                  }
                } catch (err) {}
              }, true);

              var origOpen = window.open;
              if (origOpen) {
                window.open = function(url) {
                  try {
                    if (typeof url === 'string') {
                      var low = url.trim().toLowerCase();
                      if (low.indexOf('blob:') === 0 || low.indexOf('data:') === 0) {
                        if (handleDownloadUrl(url, 'muse_download')) return null;
                      }
                    }
                  } catch (e) {}
                  return origOpen.apply(window, arguments);
                };
              }
            })();
        """.trimIndent()
        private val USAGE_OBSERVER_JS = """
            (function() {
              if (!location.hostname || location.hostname.indexOf('muse.ai') === -1) return;

              var FALLBACK_SUB_ACTION_ID = '406cd44441421b58cea8309747129141947de9f499';

              function parseSubscriptionObject(sub) {
                if (!sub || typeof sub !== 'object') return null;
                var usage = sub.usage || {};
                var weeklyPct = typeof usage.percentUsed === 'number' ? Math.round(usage.percentUsed) : null;
                if (weeklyPct === null && typeof sub.usageRowValueLabel === 'string') {
                  var wm = sub.usageRowValueLabel.match(/(\d{1,3})\s*%/);
                  if (wm) weeklyPct = parseInt(wm[1], 10);
                }

                var resetText = '';
                if (typeof sub.statusSubtitle === 'string' && sub.statusSubtitle.trim()) {
                  resetText = sub.statusSubtitle
                    .replace(/^weekly\s+limit\s+resets?(?:\s+on)?\s+/i, '')
                    .replace(/^resets?(?:\s+on)?\s+/i, '')
                    .trim();
                } else if (typeof usage.resetsAt === 'number' && usage.resetsAt > 0) {
                  try {
                    var d = new Date(usage.resetsAt * 1000);
                    resetText = d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
                  } catch (e) {}
                }

                var planName = '';
                if (typeof sub.usageRowLabel === 'string' && sub.usageRowLabel.trim()) {
                  planName = sub.usageRowLabel.trim();
                } else if (sub.tier && typeof sub.tier.name === 'string') {
                  planName = sub.tier.name.trim();
                }

                var addPct = null;
                var addLeft = '';
                if (typeof sub.topupRowValueLabel === 'string' && sub.topupRowValueLabel.trim()) {
                  var am = sub.topupRowValueLabel.match(/(\d{1,3})\s*%\s*used(?:\s*\(([^)]+)\))?/i);
                  if (am) {
                    addPct = parseInt(am[1], 10);
                    if (am[2]) addLeft = am[2].trim();
                  } else {
                    addLeft = sub.topupRowValueLabel.trim();
                  }
                }
                if (addPct === null && typeof sub.topupTotal === 'number' && sub.topupTotal > 0 && typeof sub.topupBalance === 'number') {
                  addPct = Math.max(0, Math.min(100, Math.round((1 - (sub.topupBalance / sub.topupTotal)) * 100)));
                }
                var addPermanent = !!(
                  (typeof sub.topupTotal === 'number' && sub.topupTotal > 0) ||
                  (typeof sub.topupBalance === 'number' && sub.topupBalance > 0) ||
                  (typeof sub.topupRowLabel === 'string' && sub.topupRowLabel.trim())
                );

                if (weeklyPct === null && addPct === null) return null;
                return {
                  planName: planName,
                  weeklyUsedPercent: weeklyPct,
                  weeklyResetText: resetText,
                  additionalUsedPercent: addPct,
                  additionalLeftText: addLeft,
                  additionalPermanent: addPermanent
                };
              }

              function parseRscText(text) {
                if (!text || text.indexOf('"subscription"') === -1) return null;
                var lines = text.split(/\r?\n/);
                for (var i = 0; i < lines.length; i++) {
                  var line = lines[i].trim();
                  var colonIdx = line.indexOf(':');
                  var jsonPart = colonIdx > 0 && colonIdx <= 4 ? line.slice(colonIdx + 1) : line;
                  if (jsonPart.charAt(0) !== '{') continue;
                  try {
                    var parsed = JSON.parse(jsonPart);
                    if (parsed && parsed.subscription) {
                      return parseSubscriptionObject(parsed.subscription);
                    }
                  } catch (e) {}
                }
                return null;
              }

              function extractDomUsage() {
                var body = document.body;
                if (!body) return null;
                var rawText = body.innerText || '';
                if (!rawText || (rawText.indexOf('% used') === -1 && rawText.indexOf('Weekly limit') === -1)) {
                  return null;
                }

                var lines = rawText.split(/\r?\n/).map(function(s) { return s.trim(); }).filter(Boolean);
                var usageIdx = -1;
                for (var i = 0; i < lines.length; i++) {
                  if (/^usage$/i.test(lines[i])) {
                    usageIdx = i;
                    break;
                  }
                }

                var slice = usageIdx >= 0 ? lines.slice(usageIdx + 1, usageIdx + 24) : lines;
                var endIdx = slice.length;
                for (var j = 0; j < slice.length; j++) {
                  if (/^(language|appearance|meta account|redeem invite code)$/i.test(slice[j])) {
                    endIdx = j;
                    break;
                  }
                }
                var block = slice.slice(0, endIdx);
                var addIdx = -1;
                for (var k = 0; k < block.length; k++) {
                  if (/additional\s+tokens/i.test(block[k])) {
                    addIdx = k;
                    break;
                  }
                }

                var weeklyLines = addIdx >= 0 ? block.slice(0, addIdx) : block;
                var addLines = addIdx >= 0 ? block.slice(addIdx) : [];

                var weeklyText = weeklyLines.join('\n');
                var addText = addLines.join('\n');

                var weeklyPctMatch = weeklyText.match(/(\d{1,3})\s*%\s*used/i);
                var weeklyResetMatch = weeklyText.match(/weekly\s+limit\s+resets?(?:\s+on)?\s+([^\n]+)/i);
                var planName = '';
                for (var p = 0; p < weeklyLines.length; p++) {
                  var line = weeklyLines[p];
                  if (/%|\bweekly\b|\bupgrade\b|\bnever expires\b/i.test(line)) continue;
                  if (line.length >= 2 && line.length <= 36) {
                    planName = line;
                    break;
                  }
                }

                var addPctMatch = addText.match(/(\d{1,3})\s*%\s*used(?:\s*\(([^)]+)\))?/i);
                var addLeftMatch = addText.match(/\(([^)]*(?:left|tokens)[^)]*)\)/i);
                var addPermanent = /never\s+expires/i.test(addText);

                var weeklyPct = weeklyPctMatch ? parseInt(weeklyPctMatch[1], 10) : null;
                var addPct = addPctMatch ? parseInt(addPctMatch[1], 10) : null;
                if (weeklyPct === null && addPct === null) return null;

                return {
                  planName: planName,
                  weeklyUsedPercent: weeklyPct,
                  weeklyResetText: weeklyResetMatch ? weeklyResetMatch[1].trim() : '',
                  additionalUsedPercent: addPct,
                  additionalLeftText: addPctMatch && addPctMatch[2]
                    ? addPctMatch[2].trim()
                    : (addLeftMatch ? addLeftMatch[1].trim() : ''),
                  additionalPermanent: addPermanent
                };
              }

              function emitQuota(parsed, isManual) {
                if (!parsed) return false;
                var key = JSON.stringify(parsed);
                if (isManual || window.__museLastUsagePayload !== key) {
                  window.__museLastUsagePayload = key;
                  if (window.MuseContainerBridge && window.MuseContainerBridge.onUsageParsed) {
                    window.MuseContainerBridge.onUsageParsed(key, !!isManual);
                  }
                }
                return true;
              }

              async function resolveSubscriptionActionId() {
                if (window.__museSubActionId) return window.__museSubActionId;
                try {
                  var scripts = document.querySelectorAll('script[src*="/_next/static/"]');
                  for (var i = 0; i < scripts.length; i++) {
                    var src = scripts[i].src;
                    if (!src) continue;
                    try {
                      var res = await window.__museRawFetch(src, { cache: 'force-cache' });
                      var txt = await res.text();
                      var m = txt.match(/["']([0-9a-f]{40,42})["'][^;\n]{0,120}"fetchSubscriptionAction"/);
                      if (m && m[1]) {
                        window.__museSubActionId = m[1];
                        return m[1];
                      }
                    } catch (e) {}
                  }
                } catch (e) {}
                return FALLBACK_SUB_ACTION_ID;
              }

              async function fetchQuotaDirect(isManual) {
                if (window.__museQuotaFetching) return false;
                window.__museQuotaFetching = true;
                try {
                  var actionId = await resolveSubscriptionActionId();
                  var res = await window.__museRawFetch('/', {
                    method: 'POST',
                    credentials: 'include',
                    headers: {
                      'Accept': 'text/x-component',
                      'Content-Type': 'text/plain;charset=UTF-8',
                      'Next-Action': actionId
                    },
                    body: JSON.stringify([{ includeAgreement: false }])
                  });
                  if (res && res.ok) {
                    var txt = await res.text();
                    var parsed = parseRscText(txt);
                    if (parsed) {
                      return emitQuota(parsed, isManual);
                    }
                  }
                } catch (e) {
                } finally {
                  window.__museQuotaFetching = false;
                }
                return false;
              }

              window.__museSyncUsageNow = async function(isManual) {
                var ok = await fetchQuotaDirect(isManual);
                if (!ok) {
                  var domParsed = extractDomUsage();
                  ok = emitQuota(domParsed, isManual);
                }
                if (!ok && isManual && window.MuseContainerBridge && window.MuseContainerBridge.onSyncFailed) {
                  window.MuseContainerBridge.onSyncFailed();
                }
                return ok;
              };

              if (!window.__museRawFetch) {
                window.__museRawFetch = window.fetch.bind(window);
                window.fetch = async function() {
                  var args = arguments;
                  var url = typeof args[0] === 'string' ? args[0] : (args[0] && args[0].url) || '';
                  var res = await window.__museRawFetch.apply(window, args);
                  try {
                    if (url && url.indexOf('/api/session') !== -1) {
                      var sClone = res.clone();
                      sClone.json().then(function(sData) {
                        if (window.MuseContainerBridge && window.MuseContainerBridge.onSessionStatus) {
                          window.MuseContainerBridge.onSessionStatus(
                            sData && (sData.vm_state || sData.status) ? String(sData.vm_state || sData.status) : '',
                            sData && sData.vm_name ? String(sData.vm_name) : '',
                            res.status === 401
                          );
                        }
                      }).catch(function() {
                        if (res.status === 401 && window.MuseContainerBridge && window.MuseContainerBridge.onSessionStatus) {
                          window.MuseContainerBridge.onSessionStatus('', '', true);
                        }
                      });
                    } else if (res.status === 401 && url && url.indexOf('muse.ai') !== -1) {
                      if (window.MuseContainerBridge && window.MuseContainerBridge.onSessionStatus) {
                        window.MuseContainerBridge.onSessionStatus('', '', true);
                      }
                    }
                    if (url && (url === '/' || url.indexOf('muse.ai/') !== -1) && url.indexOf('/api/falco') === -1) {
                      var clone = res.clone();
                      clone.text().then(function(txt) {
                        var subParsed = parseRscText(txt);
                        if (subParsed) {
                          emitQuota(subParsed, false);
                        } else if (/\/api\/hatch\/.*(chat|message|run|agent|stream)/i.test(url)) {
                          if (window.__musePostChatTimer) clearTimeout(window.__musePostChatTimer);
                          window.__musePostChatTimer = setTimeout(function() {
                            window.__museSyncUsageNow(false);
                          }, 2200);
                        }
                      }).catch(function() {});
                    }
                  } catch (e) {}
                  return res;
                };
              }

              if (!window.__museUsageObserverInstalled) {
                window.__museUsageObserverInstalled = true;
                var timer = null;
                var observer = new MutationObserver(function() {
                  if (timer) clearTimeout(timer);
                  timer = setTimeout(function() {
                    var domParsed = extractDomUsage();
                    if (domParsed) emitQuota(domParsed, false);
                  }, 500);
                });
                if (document.body) {
                  observer.observe(document.body, { childList: true, subtree: true, characterData: true });
                }
              }

              if (!window.__museExtendedObserversInstalled) {
                window.__museExtendedObserversInstalled = true;
                window.__musePageSettled = false;
                window.__museLastAssistantCount = 0;
                window.__museLastIdentity = '';
                window.__museLastApprovals = -1;
                window.__museLastTasksJson = '';

                function detectIdentity() {
                  try {
                    var t = document.title || '';
                    var m = t.match(/Chat\s*[—\-]\s*(.+)$/i);
                    var name = m && m[1] ? m[1].trim() : '';
                    if (!name) {
                      var idEl = document.querySelector('[data-testid="hatch-status-panel-sliding-surface"] [data-testid*="identity"], header [data-testid*="user"]');
                      if (idEl && idEl.textContent) name = idEl.textContent.trim().split('\n')[0].trim();
                    }
                    if (name && name !== window.__museLastIdentity && window.MuseContainerBridge && window.MuseContainerBridge.onIdentityDetected) {
                      window.__museLastIdentity = name;
                      window.MuseContainerBridge.onIdentityDetected(name);
                    }
                  } catch (e) {}
                }

                function detectPanelState() {
                  try {
                    var panel = document.querySelector('[data-testid="hatch-status-panel-sliding-surface"]');
                    if (!panel) return;
                    var text = panel.innerText || '';
                    var apprMatch = text.match(/Approvals?\s*\(?(\d+)\)?/i);
                    var apprCount = apprMatch ? parseInt(apprMatch[1], 10) : 0;
                    if (apprCount !== window.__museLastApprovals && window.MuseContainerBridge && window.MuseContainerBridge.onApprovalsUpdated) {
                      window.__museLastApprovals = apprCount;
                      window.MuseContainerBridge.onApprovalsUpdated(apprCount);
                    }
                    var tasks = [];
                    var headings = panel.querySelectorAll('h3');
                    for (var i = 0; i < headings.length; i++) {
                      var ht = (headings[i].textContent || '').trim();
                      if (/scheduled tasks?/i.test(ht)) {
                        tasks.push(ht);
                        var nextEl = headings[i].nextElementSibling;
                        if (nextEl) {
                          var items = nextEl.querySelectorAll('li, [role="listitem"], p');
                          for (var j = 0; j < items.length && tasks.length < 6; j++) {
                            var it = (items[j].textContent || '').trim();
                            if (it) tasks.push(it);
                          }
                        }
                      }
                    }
                    var tJson = JSON.stringify(tasks);
                    if (tJson !== window.__museLastTasksJson && window.MuseContainerBridge && window.MuseContainerBridge.onScheduledTasksUpdated) {
                      window.__museLastTasksJson = tJson;
                      window.MuseContainerBridge.onScheduledTasksUpdated(tJson);
                    }
                  } catch (e) {}
                }

                function detectIncomingAssistant() {
                  try {
                    var msgs = document.querySelectorAll('[aria-label*="Assistant message" i], [data-testid*="assistant-message" i]');
                    var count = msgs.length;
                    if (!window.__musePageSettled) {
                      window.__museLastAssistantCount = count;
                      return;
                    }
                    if (count > window.__museLastAssistantCount) {
                      window.__museLastAssistantCount = count;
                      var last = msgs[count - 1];
                      var preview = last && last.innerText ? last.innerText.trim().slice(0, 140) : 'Pesan baru dari Muse';
                      if (window.MuseContainerBridge && window.MuseContainerBridge.onIncomingMessage) {
                        window.MuseContainerBridge.onIncomingMessage(preview);
                      }
                    }
                  } catch (e) {}
                }

                if (window.Notification && !window.__museNotifHooked) {
                  window.__museNotifHooked = true;
                  var OrigNotif = window.Notification;
                  window.Notification = function(title, opts) {
                    try {
                      var body = (opts && opts.body) ? String(opts.body) : String(title || '');
                      if (window.MuseContainerBridge && window.MuseContainerBridge.onIncomingMessage) {
                        window.MuseContainerBridge.onIncomingMessage(body.slice(0, 140));
                      }
                    } catch (e) {}
                    return new OrigNotif(title, opts);
                  };
                  window.Notification.permission = OrigNotif.permission;
                  window.Notification.requestPermission = OrigNotif.requestPermission ? OrigNotif.requestPermission.bind(OrigNotif) : undefined;
                }

                setTimeout(function() {
                  window.__musePageSettled = true;
                  detectIdentity();
                  detectPanelState();
                  var msgs = document.querySelectorAll('[aria-label*="Assistant message" i], [data-testid*="assistant-message" i]');
                  window.__museLastAssistantCount = msgs.length;
                }, 2500);

                var extTimer = null;
                var extObserver = new MutationObserver(function() {
                  if (extTimer) clearTimeout(extTimer);
                  extTimer = setTimeout(function() {
                    detectIdentity();
                    detectPanelState();
                    detectIncomingAssistant();
                  }, 600);
                });
                if (document.body) {
                  extObserver.observe(document.body, { childList: true, subtree: true, characterData: true });
                }
              }

              // Auto-sync once shortly after page load without needing to open General
              if (!window.__museInitialSyncScheduled) {
                window.__museInitialSyncScheduled = true;
                setTimeout(function() {
                  window.__museSyncUsageNow(false);
                }, 1400);
              }
            })();
        """.trimIndent()
    }
}
