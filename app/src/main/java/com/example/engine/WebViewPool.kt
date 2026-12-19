package com.example.engine

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.model.INTERNAL_HOME_URL
import com.example.model.PendingSitePermission
import com.example.model.SslWarningInfo
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

class WebViewPool(
    private val context: Context,
    private val privacyService: PrivacySecurityService,
    private val downloadService: DownloadManagerService,
    private val searchService: SearchEngineService = SearchEngineService(),
    private val getSettings: () -> BrowserSettings,
    private val onTabStateChanged: (tabId: String, updater: (BrowserTab) -> BrowserTab) -> Unit,
    private val onPageVisited: (tabId: String, url: String, title: String) -> Unit,
    private val onSslError: (SslWarningInfo) -> Unit,
    private val onPopupBlocked: (url: String) -> Unit,
    private val onOpenNewTab: (url: String, isPrivate: Boolean) -> Unit,
    private val onPermissionPrompt: (
        pending: PendingSitePermission,
        onDecision: (Boolean) -> Unit
    ) -> Unit,
    private val onCustomViewChanged: (View?, WebChromeClient.CustomViewCallback?) -> Unit,
    private val onDownloadStarted: (fileNameHint: String) -> Unit,
    private val onMessage: (String) -> Unit,
) {
    private val webViews = ConcurrentHashMap<String, WebView>()
    private val mobileUserAgents = ConcurrentHashMap<String, String>()
    private val privateTabIds = ConcurrentHashMap.newKeySet<String>()
    private val attemptedHttpsUpgrades = ConcurrentHashMap.newKeySet<String>()

    fun getOrCreate(tab: BrowserTab): WebView {
        val existing = webViews[tab.id]
        if (existing != null) {
            if (tab.isPrivate) privateTabIds.add(tab.id) else privateTabIds.remove(tab.id)
            applyDynamicSettings(existing, tab)
            return existing
        }
        val webView = createConfiguredWebView(tab)
        webViews[tab.id] = webView
        if (tab.isPrivate) privateTabIds.add(tab.id)
        if (tab.url != INTERNAL_HOME_URL && privacyService.isSafeWebScheme(tab.url)) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = webViews[tabId]

    fun pauseAll() {
        webViews.values.forEach { wv ->
            try {
                wv.onPause()
            } catch (_: Exception) {
            }
        }
    }

    fun resumeTab(tabId: String) {
        webViews.forEach { (id, wv) ->
            try {
                if (id == tabId) wv.onResume() else wv.onPause()
            } catch (_: Exception) {
            }
        }
    }

    fun applySettingsToAll(tabs: List<BrowserTab>) {
        tabs.forEach { tab ->
            webViews[tab.id]?.let { applyDynamicSettings(it, tab) }
        }
    }

    fun loadUrl(tab: BrowserTab, url: String) {
        if (url == INTERNAL_HOME_URL) {
            webViews[tab.id]?.stopLoading()
            return
        }
        if (!privacyService.isSafeWebScheme(url)) {
            onMessage("Blocked unsupported URL scheme")
            return
        }
        getOrCreate(tab).loadUrl(url)
    }

    fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    fun goBack(tabId: String): Boolean {
        val wv = webViews[tabId] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: String): Boolean {
        val wv = webViews[tabId] ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }

    fun findAllAsync(tabId: String, query: String) {
        webViews[tabId]?.findAllAsync(query)
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearMatches(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    /**
     * Destroys a tab's WebView and returns true if this closed the last active private tab.
     */
    fun destroyTab(tabId: String, wasPrivate: Boolean): Boolean {
        webViews.remove(tabId)?.let { wv ->
            if (wasPrivate) {
                wv.clearFormData()
                wv.clearHistory()
            }
            wv.stopLoading()
            wv.onPause()
            wv.removeAllViews()
            wv.destroy()
        }
        mobileUserAgents.remove(tabId)
        val removedPrivate = privateTabIds.remove(tabId) || wasPrivate
        return removedPrivate && privateTabIds.isEmpty()
    }

    fun destroyAll() {
        webViews.keys.toList().forEach { id ->
            destroyTab(id, wasPrivate = privateTabIds.contains(id))
        }
        attemptedHttpsUpgrades.clear()
    }

    fun clearAllCaches() {
        webViews.values.forEach { it.clearCache(true) }
    }

    fun extractReadableText(tabId: String, callback: (String) -> Unit) {
        val wv = webViews[tabId] ?: run {
            callback("")
            return
        }
        val script = """
            (function() {
              try {
                var sel = window.getSelection ? String(window.getSelection()).trim() : '';
                if (sel && sel.length > 10) return '[SELECTED TEXT]\n' + sel.slice(0, 8000);
                var body = document.body ? document.body.innerText : '';
                return String(body || '').replace(/\s+\n/g, '\n').trim().slice(0, 12000);
              } catch (e) { return ''; }
            })();
        """.trimIndent()
        wv.evaluateJavascript(script) { result ->
            val decoded = try {
                if (result == null || result == "null") "" else JSONTokener(result).nextValue().toString()
            } catch (_: Exception) {
                ""
            }
            callback(decoded)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(tab: BrowserTab): WebView {
        val settingsSnapshot = getSettings()
        val webView = WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#0A0B0E"))
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = true
            mobileUserAgents[tab.id] = settings.userAgentString

            with(settings) {
                javaScriptEnabled = true
                domStorageEnabled = !tab.isPrivate
                allowFileAccess = false
                allowContentAccess = false
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = !settingsSnapshot.blockPopups
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = true
                cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
                textZoom = settingsSnapshot.fontScalePercent.coerceIn(75, 150)
                if (tab.desktopMode) {
                    userAgentString = DESKTOP_USER_AGENT
                }
            }
        }

        applyCookiePolicy(webView, settingsSnapshot, tab.isPrivate)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                val url = request?.url?.toString()
                if (privacyService.shouldBlockRequest(url, getSettings().blockAdsAndTrackers, tab.isPrivate)) {
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https") {
                    val rawUrl = uri.toString()
                    if (request.isForMainFrame && scheme == "http") {
                        val upgradeKey = privacyService.extractOrigin(rawUrl)
                        val upgraded = privacyService.shouldUpgradeToHttps(
                            url = rawUrl,
                            httpsFirst = getSettings().httpsFirst,
                            isLocalAddress = searchService.isLocalAddress(rawUrl),
                            alreadyAttempted = attemptedHttpsUpgrades.contains(upgradeKey),
                        )
                        if (upgraded != null) {
                            attemptedHttpsUpgrades.add(upgradeKey)
                            if (!tab.isPrivate) {
                                privacyService.logDiagnostic("HTTPS-first upgrade: ${privacyService.extractHost(rawUrl)}")
                            }
                            view?.loadUrl(upgraded)
                            return true
                        }
                    }
                    return false
                }
                // Handle external links safely (mailto:, tel:, sms:, geo:)
                return handleExternalUri(uri)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val safeUrl = url ?: return
                onTabStateChanged(tab.id) { current ->
                    current.copy(
                        url = safeUrl,
                        isLoading = true,
                        progress = 12,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url ?: return
                val pageTitle = view?.title?.ifBlank { safeUrl } ?: safeUrl
                onTabStateChanged(tab.id) { current ->
                    current.copy(
                        url = safeUrl,
                        title = pageTitle,
                        isLoading = false,
                        progress = 100,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false,
                        lastUpdatedMillis = System.currentTimeMillis(),
                    )
                }
                if (privacyService.isSafeWebScheme(safeUrl)) {
                    onPageVisited(tab.id, safeUrl, pageTitle)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?,
            ) {
                // Strictly cancel — NEVER automatically bypass SSL certificate warnings!
                handler?.cancel()
                val failedUrl = error?.url ?: view?.url.orEmpty()
                val reason = when (error?.primaryError) {
                    SslError.SSL_UNTRUSTED -> "Certificate authority is not trusted"
                    SslError.SSL_EXPIRED -> "Certificate has expired"
                    SslError.SSL_IDMISMATCH -> "Hostname does not match certificate"
                    SslError.SSL_NOTYETVALID -> "Certificate is not yet valid"
                    SslError.SSL_DATE_INVALID -> "Certificate date is invalid"
                    else -> "Invalid TLS/SSL certificate"
                }
                val subject = error?.certificate?.issuedTo?.dName?.ifBlank { "Unknown" } ?: "Unknown"
                if (!tab.isPrivate) {
                    privacyService.logDiagnostic("SSL blocked: ${privacyService.extractHost(failedUrl)} ($reason)")
                }
                onSslError(
                    SslWarningInfo(
                        url = failedUrl,
                        host = privacyService.extractHost(failedUrl),
                        reason = reason,
                        certificateSubject = subject,
                    )
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    if (!tab.isPrivate) {
                        privacyService.logDiagnostic("Load error: ${error?.description}")
                    }
                    onTabStateChanged(tab.id) { current ->
                        current.copy(isLoading = false, progress = 0)
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onTabStateChanged(tab.id) { current ->
                    current.copy(
                        progress = newProgress,
                        isLoading = newProgress < 100,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false,
                    )
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTabStateChanged(tab.id) { current ->
                        current.copy(title = title)
                    }
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                val hitTest = view?.hitTestResult
                val targetUrl = hitTest?.extra
                if (getSettings().blockPopups && !isUserGesture) {
                    if (!tab.isPrivate) {
                        privacyService.logDiagnostic("Blocked popup window")
                    }
                    onPopupBlocked(targetUrl?.let(privacyService::extractHost) ?: "popup")
                    return false
                }
                if (!targetUrl.isNullOrBlank() && privacyService.isSafeWebScheme(targetUrl)) {
                    onOpenNewTab(targetUrl, tab.isPrivate)
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val transient = WebView(context).apply {
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            childView: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val popupUrl = request?.url?.toString()
                            if (!popupUrl.isNullOrBlank() && privacyService.isSafeWebScheme(popupUrl)) {
                                onOpenNewTab(popupUrl, tab.isPrivate)
                            }
                            childView?.stopLoading()
                            childView?.destroy()
                            return true
                        }
                    }
                }
                transport.webView = transient
                resultMsg.sendToTarget()
                return true
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                val req = request ?: return
                val origin = req.origin?.toString() ?: "Unknown site"
                val labels = req.resources.map { res ->
                    when (res) {
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "Camera"
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "Microphone"
                        PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> "Protected Media"
                        else -> res.substringAfterLast('.')
                    }
                }
                onPermissionPrompt(
                    PendingSitePermission(
                        origin = origin,
                        permissionTypes = labels,
                        isGeolocation = false,
                    )
                ) { granted ->
                    if (granted) req.grant(req.resources) else req.deny()
                }
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?,
            ) {
                val safeOrigin = origin ?: return
                onPermissionPrompt(
                    PendingSitePermission(
                        origin = safeOrigin,
                        permissionTypes = listOf("Location"),
                        isGeolocation = true,
                    )
                ) { granted ->
                    callback?.invoke(safeOrigin, granted, false)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                onCustomViewChanged(view, callback)
            }

            override fun onHideCustomView() {
                onCustomViewChanged(null, null)
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            if (!url.isNullOrBlank()) {
                val id = downloadService.startDownload(url, userAgent, contentDisposition, mimetype)
                val hint = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimetype)
                onDownloadStarted(hint)
                if (!tab.isPrivate) {
                    privacyService.logDiagnostic("Queued download #$id")
                }
            }
        }

        return webView
    }

    private fun applyDynamicSettings(webView: WebView, tab: BrowserTab) {
        val currentSettings = getSettings()
        with(webView.settings) {
            textZoom = currentSettings.fontScalePercent.coerceIn(75, 150)
            javaScriptCanOpenWindowsAutomatically = !currentSettings.blockPopups
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            val targetUa = if (tab.desktopMode) {
                DESKTOP_USER_AGENT
            } else {
                mobileUserAgents[tab.id] ?: userAgentString
            }
            if (userAgentString != targetUa) {
                userAgentString = targetUa
            }
        }
        applyCookiePolicy(webView, currentSettings, tab.isPrivate)
    }

    /**
     * Applies per-WebView third-party cookie controls.
     * Note: CookieManager.setAcceptCookie() is process-global on Android WebView, so we avoid
     * flipping it off for a single private tab when normal tabs are active; instead we block
     * third-party cookies, disable DOM storage & disk cache on private WebViews, and flush session
     * cookies when the last private tab closes.
     */
    private fun applyCookiePolicy(webView: WebView, settings: BrowserSettings, isPrivate: Boolean) {
        try {
            val cm = CookieManager.getInstance()
            val hasOnlyPrivateTabs = isPrivate && webViews.keys.all { it in privateTabIds }
            if (hasOnlyPrivateTabs) {
                cm.setAcceptCookie(false)
            } else if (!isPrivate) {
                cm.setAcceptCookie(true)
            }
            cm.setAcceptThirdPartyCookies(webView, !isPrivate && !settings.blockThirdPartyCookies)
        } catch (_: Exception) {
        }
    }

    private fun handleExternalUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase()
        if (!privacyService.isAllowedExternalUri(scheme, uri.toString())) {
            onMessage("Blocked external scheme: ${scheme ?: "unknown"}")
            return true
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                selector = null
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            onMessage("No app installed for $scheme links")
            true
        } catch (_: SecurityException) {
            onMessage("Blocked unsafe external link")
            true
        }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
    }
}
