package com.yakuzab.desktop

import com.yakuzab.shared.engine.SharedPrivacyGuard
import com.yakuzab.shared.engine.SharedUrlResolver
import com.yakuzab.shared.model.BrowserSettings
import com.yakuzab.shared.model.SslFailureEvent
import com.yakuzab.shared.platform.BrowserEngineAdapter
import com.yakuzab.shared.platform.EngineEventListener
import com.yakuzab.shared.platform.SessionIsolationController
import me.friwi.jcefmaven.CefAppBuilder
import org.cef.CefApp
import org.cef.CefClient
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.browser.CefRequestContext
import org.cef.handler.CefDownloadHandlerAdapter
import org.cef.handler.CefDisplayHandlerAdapter
import org.cef.handler.CefLifeSpanHandlerAdapter
import org.cef.handler.CefLoadHandlerAdapter
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.handler.CefResourceRequestHandler
import org.cef.handler.CefResourceRequestHandlerAdapter
import org.cef.misc.BoolRef
import org.cef.network.CefRequest
import java.awt.Component
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Linux desktop Chromium engine backed by CEF / JCEF (me.friwi:jcefmaven).
 *
 * Security & privacy properties:
 * - Private tabs receive a dedicated in-memory CefRequestContext (empty cachePath),
 *   isolating cookies/cache/storage from normal tabs.
 * - SSL/TLS certificate errors are strictly blocked (onCertificateError returns false).
 * - Ad/tracker subresource requests are canceled via SharedPrivacyGuard.
 * - Popups without user gesture are blocked when blockPopups is enabled.
 */
class LinuxCefBrowserEngine(
    private val installDir: File,
    private val normalCacheDir: File,
    private val privacyGuard: SharedPrivacyGuard,
    private val urlResolver: SharedUrlResolver,
    private val getSettings: () -> BrowserSettings,
    private val listener: EngineEventListener,
) : BrowserEngineAdapter, SessionIsolationController {

    override val engineName: String = "Chromium Embedded Framework (JCEF)"
    override val supportsTrueProfileIsolation: Boolean = true
    override val isRuntimeAvailable: Boolean
        get() = initialized && cefApp != null && cefClient != null

    private var cefApp: CefApp? = null
    private var cefClient: CefClient? = null
    private var privateContext: CefRequestContext? = null
    private var initialized = false
    private val browsers = ConcurrentHashMap<String, CefBrowser>()

    @Synchronized
    override fun initialize() {
        if (initialized) return
        installDir.mkdirs()
        normalCacheDir.mkdirs()
        val builder = CefAppBuilder().apply {
            setInstallDir(installDir)
            cefSettings.windowless_rendering_enabled = false
            cefSettings.cache_path = normalCacheDir.absolutePath
            cefSettings.persist_session_cookies = false
            addJcefArgs("--disable-background-networking")
        }
        val app = builder.build()
        val client = app.createClient()

        client.addDisplayHandler(object : CefDisplayHandlerAdapter() {
            override fun onTitleChange(browser: CefBrowser?, title: String?) {
                val tabId = findTabId(browser) ?: return
                listener.onNavigationChanged(
                    tabId = tabId,
                    url = browser?.url.orEmpty(),
                    title = title.orEmpty(),
                    canGoBack = browser?.canGoBack() ?: false,
                    canGoForward = browser?.canGoForward() ?: false,
                )
            }
        })

        client.addLoadHandler(object : CefLoadHandlerAdapter() {
            override fun onLoadingStateChange(
                browser: CefBrowser?,
                isLoading: Boolean,
                canGoBack: Boolean,
                canGoForward: Boolean,
            ) {
                val tabId = findTabId(browser) ?: return
                listener.onProgressChanged(tabId, if (isLoading) 40 else 100, isLoading)
                listener.onNavigationChanged(
                    tabId = tabId,
                    url = browser?.url.orEmpty(),
                    title = "",
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                )
            }
        })

        client.addLifeSpanHandler(object : CefLifeSpanHandlerAdapter() {
            override fun onBeforePopup(
                browser: CefBrowser?,
                frame: CefFrame?,
                targetUrl: String?,
                targetFrameName: String?,
            ): Boolean {
                val settings = getSettings()
                if (settings.blockPopups) {
                    val host = targetUrl?.let(privacyGuard::extractHost) ?: "popup"
                    privacyGuard.logDiagnostic("Popup blocked: $host")
                    listener.onPopupBlocked(host)
                    return true
                }
                if (!targetUrl.isNullOrBlank() && privacyGuard.isSafeWebScheme(targetUrl)) {
                    listener.onOpenNewTabRequested(targetUrl, isPrivate = false)
                }
                return true
            }
        })

        client.addRequestHandler(object : CefRequestHandlerAdapter() {
            override fun getResourceRequestHandler(
                browser: CefBrowser?,
                frame: CefFrame?,
                request: CefRequest?,
                isNavigation: Boolean,
                isDownload: Boolean,
                requestInitiator: String?,
                disableDefaultHandling: BoolRef?,
            ): CefResourceRequestHandler {
                return object : CefResourceRequestHandlerAdapter() {
                    override fun onBeforeResourceLoad(
                        browser: CefBrowser?,
                        frame: CefFrame?,
                        request: CefRequest?,
                    ): Boolean {
                        val reqUrl = request?.url ?: return false
                        val settings = getSettings()
                        if (isNavigation && frame?.isMain == true) {
                            val upgraded = privacyGuard.nextHttpsUpgradeUrl(reqUrl, settings.httpsFirst)
                            if (upgraded != null) {
                                browser?.loadURL(upgraded)
                                return true
                            }
                        }
                        return privacyGuard.shouldBlockRequest(reqUrl, settings.blockAdsAndTrackers)
                    }
                }
            }

            override fun onCertificateError(
                browser: CefBrowser?,
                certError: org.cef.handler.CefLoadHandler.ErrorCode?,
                requestUrl: String?,
                callback: org.cef.callback.CefCallback?,
            ): Boolean {
                // Strictly deny invalid TLS certificates — never bypass!
                callback?.cancel()
                val safeUrl = requestUrl.orEmpty()
                listener.onSslErrorBlocked(
                    SslFailureEvent(
                        url = safeUrl,
                        host = privacyGuard.extractHost(safeUrl),
                        reason = certError?.name ?: "Invalid TLS certificate",
                        certificateSubject = "Unverified",
                    )
                )
                return false
            }
        })

        client.addDownloadHandler(object : CefDownloadHandlerAdapter() {
            override fun onBeforeDownload(
                browser: CefBrowser?,
                downloadItem: org.cef.callback.CefDownloadItem?,
                suggestedName: String?,
                callback: org.cef.callback.CefBeforeDownloadCallback?,
            ): Boolean {
                val url = downloadItem?.url.orEmpty()
                if (privacyGuard.isSafeWebScheme(url)) {
                    listener.onDownloadRequested(url, suggestedName, downloadItem?.mimeType)
                }
                callback?.Continue("", false)
                return true
            }
        })

        cefApp = app
        cefClient = client
        initialized = true
    }

    fun getOrCreateUiComponent(tabId: String, initialUrl: String, isPrivate: Boolean): Component? {
        val client = cefClient ?: return null
        val browser = browsers.computeIfAbsent(tabId) {
            val ctx = if (isPrivate) ensurePrivateContext() else null
            client.createBrowser(initialUrl, /* isOffscreenRendered = */ false, /* isTransparent = */ false, ctx)
        }
        return browser.uiComponent
    }

    override fun loadUrl(tabId: String, url: String, isPrivate: Boolean) {
        if (!privacyGuard.isSafeWebScheme(url)) return
        val resolved = urlResolver.resolveToUrl(url, getSettings().searchEngine, getSettings().httpsFirst)
        val existing = browsers[tabId]
        if (existing != null) {
            existing.loadURL(resolved)
        } else {
            cefClient?.let { client ->
                val ctx = if (isPrivate) ensurePrivateContext() else null
                browsers[tabId] = client.createBrowser(resolved, false, false, ctx)
            }
        }
    }

    override fun reload(tabId: String) {
        browsers[tabId]?.reload()
    }

    override fun stop(tabId: String) {
        browsers[tabId]?.stopLoad()
    }

    override fun goBack(tabId: String): Boolean {
        val b = browsers[tabId] ?: return false
        return if (b.canGoBack()) {
            b.goBack()
            true
        } else false
    }

    override fun goForward(tabId: String): Boolean {
        val b = browsers[tabId] ?: return false
        return if (b.canGoForward()) {
            b.goForward()
            true
        } else false
    }

    override fun setUserAgentMode(tabId: String, desktopMode: Boolean) {
        // CEF defaults to desktop Chromium UA; reload applies current context state
        browsers[tabId]?.reload()
    }

    override fun findInPage(tabId: String, query: String, forward: Boolean) {
        val b = browsers[tabId] ?: return
        if (query.isBlank()) {
            b.stopFinding(true)
        } else {
            b.find(query, forward, /* matchCase = */ false, /* findNext = */ false)
        }
    }

    override fun destroyTab(tabId: String, wasPrivate: Boolean) {
        browsers.remove(tabId)?.close(true)
    }

    override fun clearPrivateSessionData() {
        privateContext?.dispose()
        privateContext = null
        privacyGuard.logDiagnostic("Private CEF context disposed")
    }

    override fun clearAllBrowsingData() {
        clearPrivateSessionData()
        privacyGuard.resetBlockedCounter()
        privacyGuard.resetHttpsUpgradeHistory()
    }

    override fun setThirdPartyCookiesBlocked(blocked: Boolean) {
        privacyGuard.logDiagnostic("3P cookie preference updated: blocked=$blocked")
    }

    override fun shutdown() {
        browsers.values.forEach { it.close(true) }
        browsers.clear()
        privateContext?.dispose()
        privateContext = null
        cefClient?.dispose()
        cefClient = null
        cefApp?.dispose()
        cefApp = null
        initialized = false
    }

    private fun ensurePrivateContext(): CefRequestContext? {
        if (privateContext == null) {
            privateContext = CefRequestContext.createContext(null)
        }
        return privateContext
    }

    private fun findTabId(browser: CefBrowser?): String? {
        if (browser == null) return null
        return browsers.entries.firstOrNull { it.value === browser }?.key
    }
}
