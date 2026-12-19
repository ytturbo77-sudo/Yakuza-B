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

    fun getOrCreate(tab: BrowserTab): WebView {
        val existing = webViews[tab.id]
        if (existing != null) {
            applyDynamicSettings(existing, tab)
            return existing
        }
        val webView = createConfiguredWebView(tab)
        webViews[tab.id] = webView
        if (tab.url != INTERNAL_HOME_URL && privacyService.isSafeWebScheme(tab.url)) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = webViews[tabId]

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

    fun destroyTab(tabId: String, wasPrivate: Boolean) {
        webViews.remove(tabId)?.let { wv ->
            if (wasPrivate) {
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearHistory()
            }
            wv.stopLoading()
            wv.removeAllViews()
            wv.destroy()
        }
        mobileUserAgents.remove(tabId)
    }

    fun destroyAll() {
        webViews.keys.toList().forEach { id ->
            destroyTab(id, wasPrivate = false)
        }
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
                databaseEnabled = !tab.isPrivate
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
                if (privacyService.shouldBlockRequest(url, getSettings().blockAdsAndTrackers)) {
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
                    if (getSettings().httpsFirst &&
                        scheme == "http" &&
                        !SearchEngineService().isLocalAddress(uri.toString())
                    ) {
                        // Allow explicit redirect back to HTTP only if server downgrades; start with loadUrl HTTPS
                        return false
                    }
                    return false
                }
                // Handle external links safely (mailto:, tel:, sms:, geo:, etc.)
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
                privacyService.logDiagnostic("SSL blocked: ${privacyService.extractHost(failedUrl)} ($reason)")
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
                    privacyService.logDiagnostic("Load error: ${error?.description}")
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
                    privacyService.logDiagnostic("Blocked popup window")
                    onPopupBlocked(targetUrl ?: "popup")
                    return false
                }
                if (!targetUrl.isNullOrBlank() && privacyService.isSafeWebScheme(targetUrl)) {
                    onOpenNewTab(targetUrl, tab.isPrivate)
                    return false
                }
                return false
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
                onDownloadStarted("$hint")
                privacyService.logDiagnostic("Queued download #$id: $hint")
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

    private fun applyCookiePolicy(webView: WebView, settings: BrowserSettings, isPrivate: Boolean) {
        try {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(!isPrivate)
            cm.setAcceptThirdPartyCookies(webView, !isPrivate && !settings.blockThirdPartyCookies)
        } catch (_: Exception) {
        }
    }

    private fun handleExternalUri(uri: Uri): Boolean {
        val allowedExternal = setOf("mailto", "tel", "sms", "geo")
        val scheme = uri.scheme?.lowercase() ?: return true
        if (scheme !in allowedExternal) {
            onMessage("Blocked external scheme: $scheme")
            return true
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            onMessage("No app installed for $scheme links")
            true
        }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
    }
}
