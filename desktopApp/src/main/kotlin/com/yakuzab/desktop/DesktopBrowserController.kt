package com.yakuzab.desktop

import com.yakuzab.shared.engine.SharedPrivacyGuard
import com.yakuzab.shared.engine.SharedTabManager
import com.yakuzab.shared.engine.SharedUrlResolver
import com.yakuzab.shared.model.AppLanguage
import com.yakuzab.shared.model.BookmarkRecord
import com.yakuzab.shared.model.BrowserSettings
import com.yakuzab.shared.model.BrowserTab
import com.yakuzab.shared.model.DownloadRecord
import com.yakuzab.shared.model.DownloadStatus
import com.yakuzab.shared.model.HistoryRecord
import com.yakuzab.shared.model.INTERNAL_HOME_URL
import com.yakuzab.shared.model.SslFailureEvent
import com.yakuzab.shared.model.ThemeMode
import com.yakuzab.shared.platform.BrowserEngineAdapter
import com.yakuzab.shared.platform.EngineEventListener
import com.yakuzab.shared.platform.SessionIsolationController
import com.yakuzab.shared.storage.DesktopFileStorageAdapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.awt.Component
import java.io.File

enum class DesktopPanel {
    BROWSER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SETTINGS,
}

class DesktopBrowserController(
    private val dataDir: File = defaultDataDir(),
) : EngineEventListener {

    val urlResolver = SharedUrlResolver()
    val privacyGuard = SharedPrivacyGuard(urlResolver)
    private val tabManager = SharedTabManager()
    private val storage = DesktopFileStorageAdapter(dataDir)

    private val _settings = MutableStateFlow(storage.loadSettings())
    val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

    private val _tabs = MutableStateFlow(tabManager.tabs)
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(tabManager.activeTabId)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _panel = MutableStateFlow(DesktopPanel.BROWSER)
    val panel: StateFlow<DesktopPanel> = _panel.asStateFlow()

    private val _bookmarks = MutableStateFlow(storage.listBookmarks())
    val bookmarks: StateFlow<List<BookmarkRecord>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow(storage.listHistory())
    val history: StateFlow<List<HistoryRecord>> = _history.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val downloads: StateFlow<List<DownloadRecord>> = _downloads.asStateFlow()

    private val _sslWarning = MutableStateFlow<SslFailureEvent?>(null)
    val sslWarning: StateFlow<SslFailureEvent?> = _sslWarning.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _blockedCount = MutableStateFlow(0)
    val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

    val engine: BrowserEngineAdapter = createPlatformEngine()
    private val isolation: SessionIsolationController? = engine as? SessionIsolationController

    val engineAvailable: Boolean
        get() = engine.isRuntimeAvailable

    fun startEngineSafely() {
        try {
            engine.initialize()
            isolation?.setThirdPartyCookiesBlocked(_settings.value.blockThirdPartyCookies)
        } catch (e: Exception) {
            privacyGuard.logDiagnostic("Engine init failed: ${e.javaClass.simpleName}")
            _statusMessage.value = "Engine startup error: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    fun engineComponentForActiveTab(): Component? {
        val active = tabManager.activeTab()
        if (active.url == INTERNAL_HOME_URL) return null
        return (engine as? LinuxCefBrowserEngine)?.getOrCreateUiComponent(
            tabId = active.id,
            initialUrl = active.url,
            isPrivate = active.isPrivate,
        )
    }

    fun activeTab(): BrowserTab = tabManager.activeTab()

    fun setPanel(next: DesktopPanel) {
        _panel.value = next
    }

    fun navigate(rawInput: String) {
        val s = _settings.value
        val resolved = urlResolver.resolveToUrl(rawInput, s.searchEngine, s.httpsFirst)
        val active = tabManager.activeTab()
        if (resolved == INTERNAL_HOME_URL) {
            tabManager.updateTab(active.id) {
                it.copy(url = INTERNAL_HOME_URL, title = "Home", isLoading = false, progress = 0)
            }
            syncTabs()
            _panel.value = DesktopPanel.BROWSER
            return
        }
        tabManager.updateTab(active.id) { it.copy(url = resolved, isLoading = true, progress = 15) }
        syncTabs()
        _panel.value = DesktopPanel.BROWSER
        engine.loadUrl(active.id, resolved, active.isPrivate)
        if (!active.isPrivate) {
            privacyGuard.logDiagnostic("Navigate: ${privacyGuard.redactUrlForLog(resolved)}")
        }
        _blockedCount.value = privacyGuard.blockedCount
    }

    fun newTab(url: String = INTERNAL_HOME_URL, isPrivate: Boolean = false) {
        val tab = tabManager.openNewTab(url, isPrivate, switchTo = true)
        syncTabs()
        _panel.value = DesktopPanel.BROWSER
        if (url != INTERNAL_HOME_URL) {
            engine.loadUrl(tab.id, url, isPrivate)
        }
    }

    fun selectTab(tabId: String) {
        tabManager.selectTab(tabId)
        syncTabs()
        _panel.value = DesktopPanel.BROWSER
    }

    fun closeTab(tabId: String) {
        val res = tabManager.closeTab(tabId)
        res.closedTab?.let { engine.destroyTab(it.id, it.isPrivate) }
        if (res.closedLastPrivateTab) {
            isolation?.clearPrivateSessionData()
        }
        syncTabs()
    }

    fun restoreClosedTab() {
        val restored = tabManager.restoreLastClosedTab() ?: return
        syncTabs()
        _panel.value = DesktopPanel.BROWSER
        engine.loadUrl(restored.id, restored.url, false)
    }

    fun goBack() {
        engine.goBack(tabManager.activeTabId)
    }

    fun goForward() {
        engine.goForward(tabManager.activeTabId)
    }

    fun reload() {
        engine.reload(tabManager.activeTabId)
    }

    fun findInPage(query: String, forward: Boolean = true) {
        engine.findInPage(tabManager.activeTabId, query, forward)
    }

    fun bookmarkActiveTab() {
        val tab = tabManager.activeTab()
        if (tab.url == INTERNAL_HOME_URL || !privacyGuard.isSafeWebScheme(tab.url)) return
        storage.upsertBookmark(
            BookmarkRecord(
                title = tab.title.ifBlank { privacyGuard.extractHost(tab.url) },
                url = tab.url,
            )
        )
        _bookmarks.value = storage.listBookmarks()
        _statusMessage.value = "Bookmarked ${privacyGuard.extractHost(tab.url)}"
    }

    fun deleteBookmark(id: String) {
        storage.deleteBookmark(id)
        _bookmarks.value = storage.listBookmarks()
    }

    fun clearHistory() {
        storage.clearHistory()
        _history.value = storage.listHistory()
        _statusMessage.value = "History cleared"
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        storage.saveSettings(next)
        isolation?.setThirdPartyCookiesBlocked(next.blockThirdPartyCookies)
    }

    fun toggleLanguage() = updateSettings {
        it.copy(language = if (it.language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN)
    }

    fun cycleTheme() = updateSettings {
        val next = when (it.themeMode) {
            ThemeMode.CHARCOAL -> ThemeMode.OLED
            ThemeMode.OLED -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.CHARCOAL
        }
        it.copy(themeMode = next)
    }

    fun dismissSslWarning() {
        _sslWarning.value = null
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun shutdown() {
        engine.shutdown()
    }

    // Engine callbacks
    override fun onNavigationChanged(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
    ) {
        val updated = tabManager.updateTab(tabId) {
            it.copy(
                url = url.ifBlank { it.url },
                title = title.ifBlank { it.title },
                canGoBack = canGoBack,
                canGoForward = canGoForward,
            )
        }
        syncTabs()
        if (updated != null &&
            privacyGuard.isSafeWebScheme(updated.url) &&
            tabManager.shouldRecordHistory(updated, _settings.value.excludePrivateFromHistory)
        ) {
            storage.appendHistory(HistoryRecord(title = updated.title, url = updated.url))
            _history.value = storage.listHistory()
        }
        _blockedCount.value = privacyGuard.blockedCount
    }

    override fun onProgressChanged(tabId: String, progress: Int, isLoading: Boolean) {
        tabManager.updateTab(tabId) { it.copy(progress = progress, isLoading = isLoading) }
        syncTabs()
    }

    override fun onSslErrorBlocked(event: SslFailureEvent) {
        _sslWarning.value = event
    }

    override fun onPopupBlocked(host: String) {
        _statusMessage.value = "Popup blocked ($host)"
    }

    override fun onOpenNewTabRequested(url: String, isPrivate: Boolean) {
        newTab(url, isPrivate)
    }

    override fun onDownloadRequested(url: String, suggestedFileName: String?, mimeType: String?) {
        val safeName = DesktopFileStorageAdapter.sanitizeDownloadFileName(suggestedFileName)
        val record = DownloadRecord(
            fileName = safeName,
            url = url,
            mimeType = mimeType ?: "application/octet-stream",
            filePath = File(File(System.getProperty("user.home"), "Downloads"), safeName).absolutePath,
            status = DownloadStatus.IN_PROGRESS,
        )
        _downloads.value = listOf(record) + _downloads.value
        _statusMessage.value = "Download queued: $safeName"
    }

    private fun syncTabs() {
        _tabs.value = tabManager.tabs
        _activeTabId.value = tabManager.activeTabId
    }

    private fun createPlatformEngine(): BrowserEngineAdapter {
        return if (WindowsWebView2BrowserEngine.isWindows()) {
            val hostExe = File(dataDir, "webview2-host/YakuzaB.WebView2Host.exe")
            WindowsWebView2BrowserEngine(
                hostExecutable = hostExe,
                privacyGuard = privacyGuard,
                listener = this,
            )
        } else {
            LinuxCefBrowserEngine(
                installDir = File(dataDir, "jcef-bundle"),
                normalCacheDir = File(dataDir, "cef-cache"),
                privacyGuard = privacyGuard,
                urlResolver = urlResolver,
                getSettings = { _settings.value },
                listener = this,
            )
        }
    }

    companion object {
        fun defaultDataDir(): File =
            File(System.getProperty("user.home"), ".local/share/yakuza-b")
    }
}
