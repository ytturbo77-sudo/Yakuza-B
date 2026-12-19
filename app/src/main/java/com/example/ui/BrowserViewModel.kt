package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.YakuzaAiRepository
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ShortcutEntity
import com.example.data.local.SitePermissionEntity
import com.example.data.local.YakuzaDatabase
import com.example.data.remote.CloudSyncRepository
import com.example.engine.DownloadManagerService
import com.example.engine.PrivacySecurityService
import com.example.engine.SearchEngineService
import com.example.engine.WebViewPool
import com.example.model.AiMessage
import com.example.model.AiQuickAction
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.BookmarkItem
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.model.ClosedTabRecord
import com.example.model.DownloadItem
import com.example.model.HistoryItem
import com.example.model.INTERNAL_HOME_URL
import com.example.model.PageContextPermission
import com.example.model.PendingSitePermission
import com.example.model.SearchEngine
import com.example.model.ShortcutItem
import com.example.model.SitePermissionItem
import com.example.model.SslWarningInfo
import com.example.model.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class PendingPermissionPrompt(
    val info: PendingSitePermission,
    val onDecision: (Boolean) -> Unit,
)

class BrowserViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val db: YakuzaDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        YakuzaDatabase.getInstance(application)
    }
    private val prefsManager: PreferencesManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PreferencesManager(application)
    }
    private val searchService = SearchEngineService()
    val privacyService = PrivacySecurityService()
    val downloadService: DownloadManagerService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        DownloadManagerService(application, db.downloadDao(), privacyService)
    }
    private val aiRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        YakuzaAiRepository()
    }

    private val cloudSyncRepo: CloudSyncRepository by lazy {
        val databaseId = application.getString(com.example.R.string.firestore_database_id)
        CloudSyncRepository(FirebaseFirestore.getInstance(databaseId))
    }

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _settings = MutableStateFlow(BrowserSettings())
    val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

    private val _tabs = MutableStateFlow(listOf(BrowserTab(title = "Home")))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _closedTabs = MutableStateFlow<List<ClosedTabRecord>>(emptyList())
    val closedTabs: StateFlow<List<ClosedTabRecord>> = _closedTabs.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()
    private var suggestJob: Job? = null

    private val _sslWarning = MutableStateFlow<SslWarningInfo?>(null)
    val sslWarning: StateFlow<SslWarningInfo?> = _sslWarning.asStateFlow()

    private val _permissionPrompt = MutableStateFlow<PendingPermissionPrompt?>(null)
    val permissionPrompt: StateFlow<PendingPermissionPrompt?> = _permissionPrompt.asStateFlow()

    private val _customFullscreenView = MutableStateFlow<View?>(null)
    val customFullscreenView: StateFlow<View?> = _customFullscreenView.asStateFlow()
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val _isAiOpen = MutableStateFlow(false)
    val isAiOpen: StateFlow<Boolean> = _isAiOpen.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _pageContextPermission = MutableStateFlow(PageContextPermission())
    val pageContextPermission: StateFlow<PageContextPermission> = _pageContextPermission.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    val bookmarks: StateFlow<List<BookmarkItem>> by lazy {
        db.bookmarkDao().observeAll()
            .map { list ->
                list.map {
                    BookmarkItem(
                        id = it.id,
                        title = it.title,
                        url = it.url,
                        folder = it.folder,
                        createdAtMillis = it.createdAtMillis,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                }
            }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _shortcuts = MutableStateFlow<List<ShortcutItem>>(emptyList())
    val shortcuts: StateFlow<List<ShortcutItem>> = _shortcuts.asStateFlow()

    val downloads: StateFlow<List<DownloadItem>> by lazy {
        downloadService.downloadsFlow
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val sitePermissions: StateFlow<List<SitePermissionItem>> by lazy {
        db.sitePermissionDao().observeAll()
            .map { list ->
                list.map {
                    SitePermissionItem(
                        origin = it.origin,
                        permissionType = it.permissionType,
                        granted = it.granted,
                        updatedAtMillis = it.updatedAtMillis,
                    )
                }
            }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val blockedRequestsCount: StateFlow<Int> = privacyService.blockedRequestsCount
    val diagnosticsLog: StateFlow<List<String>> = privacyService.diagnosticsLog

    private var webViewPoolInitialized = false
    val webViewPool: WebViewPool by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        webViewPoolInitialized = true
        WebViewPool(
            context = application,
            privacyService = privacyService,
            downloadService = downloadService,
            searchService = searchService,
            getSettings = { _settings.value },
            onTabStateChanged = { tabId, updater ->
                _tabs.value = _tabs.value.map { if (it.id == tabId) updater(it) else it }
            },
            onPageVisited = { tabId, url, title ->
                val tab = _tabs.value.firstOrNull { it.id == tabId }
                if (tab != null && !(tab.isPrivate && _settings.value.excludePrivateFromHistory)) {
                    recordHistory(title, url)
                }
            },
            onSslError = { info -> _sslWarning.value = info },
            onPopupBlocked = { emitToast("Popup blocked") },
            onOpenNewTab = { url, isPrivate -> openNewTab(url, isPrivate, switchTo = true) },
            onPermissionPrompt = { pending, onDecision ->
                viewModelScope.launch {
                    val saved = db.sitePermissionDao().get(
                        privacyService.extractOrigin(pending.origin),
                        pending.permissionTypes.joinToString(",")
                    )
                    if (saved != null) {
                        onDecision(saved.granted)
                    } else {
                        _permissionPrompt.value = PendingPermissionPrompt(pending, onDecision)
                    }
                }
            },
            onCustomViewChanged = { view, callback ->
                fullscreenCallback = callback
                _customFullscreenView.value = view
            },
            onDownloadStarted = { hint -> emitToast("Downloading $hint") },
            onMessage = { msg -> emitToast(msg) },
        )
    }

    private var authListener: FirebaseAuth.AuthStateListener? = null
    private var cloudSyncJobs: MutableList<Job> = mutableListOf()
    private var postLaunchStarted = false

    fun onFirstFrameRendered() {
        if (postLaunchStarted) return
        postLaunchStarted = true

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                prefsManager.settingsFlow.collect { loaded ->
                    _settings.value = loaded
                    if (webViewPoolInitialized) {
                        withContext(Dispatchers.Main.immediate) {
                            webViewPool.applySettingsToAll(_tabs.value)
                        }
                    }
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            seedDefaultShortcutsIfEmpty()
        }
        viewModelScope.launch {
            db.shortcutDao().observeAll()
                .map { list ->
                    list.map {
                        ShortcutItem(
                            id = it.id,
                            title = it.title,
                            url = it.url,
                            sortOrder = it.sortOrder,
                        )
                    }
                }
                .flowOn(Dispatchers.IO)
                .collect { _shortcuts.value = it }
        }
        viewModelScope.launch {
            db.historyDao().observeRecent()
                .map { list ->
                    list.map {
                        HistoryItem(
                            id = it.id,
                            title = it.title,
                            url = it.url,
                            visitedAtMillis = it.visitedAtMillis,
                        )
                    }
                }
                .flowOn(Dispatchers.IO)
                .collect { _history.value = it }
        }
        viewModelScope.launch {
            delay(500)
            setupAuthObserver()
        }
    }

    private fun setupAuthObserver() {
        try {
            val auth = Firebase.auth
            _currentUser.value = auth.currentUser
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                _currentUser.value = user
                stopCloudListeners()
                if (user != null) {
                    startCloudListeners(user.uid)
                } else {
                    _syncStatus.value = null
                }
            }
            authListener = listener
            auth.addAuthStateListener(listener)
        } catch (_: Exception) {
            // Firebase unavailable in local unit test JVM contexts.
        }
    }

    private fun startCloudListeners(uid: String) {
        if (uid.isBlank()) return
        stopCloudListeners()
        _syncStatus.value = "Cloud sync connected"
        cloudSyncJobs.add(
            viewModelScope.launch {
                try {
                    cloudSyncRepo.observeBookmarks(uid).collect { remote ->
                        if (remote.isNotEmpty()) {
                            db.bookmarkDao().upsertAll(
                                remote.mapNotNull { bm ->
                                    if (bm.id.isBlank() || bm.url.isBlank()) null else BookmarkEntity(
                                        id = bm.id,
                                        title = bm.title.ifBlank { bm.url },
                                        url = bm.url,
                                        folder = bm.folder.ifBlank { "General" },
                                        createdAtMillis = bm.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                        updatedAtMillis = bm.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    )
                                }
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _syncStatus.value = "Sync listener paused: ${e.localizedMessage}"
                }
            }
        )
        cloudSyncJobs.add(
            viewModelScope.launch {
                try {
                    cloudSyncRepo.observeShortcuts(uid).collect { remote ->
                        if (remote.isNotEmpty()) {
                            db.shortcutDao().upsertAll(
                                remote.mapNotNull { sc ->
                                    if (sc.id.isBlank() || sc.url.isBlank()) null else ShortcutEntity(
                                        id = sc.id,
                                        title = sc.title.ifBlank { sc.url },
                                        url = sc.url,
                                        sortOrder = sc.sortOrder.toInt(),
                                    )
                                }
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        )
        cloudSyncJobs.add(
            viewModelScope.launch {
                try {
                    cloudSyncRepo.observeHistory(uid).collect { remote ->
                        if (remote.isNotEmpty()) {
                            db.historyDao().upsertAll(
                                remote.mapNotNull { h ->
                                    if (h.id.isBlank() || h.url.isBlank()) null else HistoryEntity(
                                        id = h.id,
                                        title = h.title.ifBlank { h.url },
                                        url = h.url,
                                        visitedAtMillis = h.visitedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    )
                                }
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        )
    }

    private fun stopCloudListeners() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
    }

    private suspend fun seedDefaultShortcutsIfEmpty() {
        if (db.shortcutDao().count() == 0) {
            val defaults = listOf(
                ShortcutEntity("sc_wikipedia", "Wikipedia", "https://www.wikipedia.org", 0),
                ShortcutEntity("sc_github", "GitHub", "https://github.com", 1),
                ShortcutEntity("sc_mdn", "MDN Docs", "https://developer.mozilla.org", 2),
                ShortcutEntity("sc_ddg", "DuckDuckGo", "https://duckduckgo.com", 3),
                ShortcutEntity("sc_bbc", "BBC News", "https://www.bbc.com/news", 4),
                ShortcutEntity("sc_arxiv", "arXiv", "https://arxiv.org", 5),
            )
            db.shortcutDao().upsertAll(defaults)
        }
    }

    fun activeTab(): BrowserTab =
        _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun navigateBackToBrowserOrHome() {
        val tab = activeTab()
        _currentScreen.value = if (tab.url == INTERNAL_HOME_URL) AppScreen.HOME else AppScreen.BROWSER
    }

    fun submitAddressInput(rawInput: String) {
        _suggestions.value = emptyList()
        val resolved = searchService.resolveToUrl(
            rawInput = rawInput,
            searchEngine = _settings.value.searchEngine,
            httpsFirst = _settings.value.httpsFirst,
        )
        val tab = activeTab()
        if (resolved == INTERNAL_HOME_URL) {
            _tabs.value = _tabs.value.map {
                if (it.id == tab.id) it.copy(url = INTERNAL_HOME_URL, title = "Home", isLoading = false, progress = 0) else it
            }
            _currentScreen.value = AppScreen.HOME
            return
        }
        val updated = tab.copy(url = resolved, isLoading = true, progress = 10)
        _tabs.value = _tabs.value.map { if (it.id == tab.id) updated else it }
        _currentScreen.value = AppScreen.BROWSER
        webViewPool.loadUrl(updated, resolved)
        if (!updated.isPrivate) {
            privacyService.logDiagnostic("Navigate: ${privacyService.redactUrlForLog(resolved)}")
        }
    }

    fun openExternalUrlInBrowser(url: String) {
        val resolved = searchService.resolveToUrl(url, _settings.value.searchEngine, _settings.value.httpsFirst)
        openNewTab(resolved, isPrivate = activeTab().isPrivate, switchTo = true)
    }

    fun onAddressQueryChanged(query: String) {
        suggestJob?.cancel()
        if (query.trim().length < 2) {
            _suggestions.value = emptyList()
            return
        }
        suggestJob = viewModelScope.launch {
            delay(220)
            _suggestions.value = searchService.fetchSuggestions(query, _settings.value.searchEngine)
        }
    }

    fun clearSuggestions() {
        _suggestions.value = emptyList()
    }

    fun openNewTab(url: String = INTERNAL_HOME_URL, isPrivate: Boolean = false, switchTo: Boolean = true) {
        val newTab = BrowserTab(
            url = url,
            title = if (url == INTERNAL_HOME_URL) (if (isPrivate) "Private Tab" else "New Tab") else url,
            isPrivate = isPrivate,
        )
        _tabs.value = _tabs.value + newTab
        if (switchTo) {
            _activeTabId.value = newTab.id
            _currentScreen.value = if (url == INTERNAL_HOME_URL) AppScreen.HOME else AppScreen.BROWSER
            if (webViewPoolInitialized) {
                webViewPool.resumeTab(newTab.id)
            }
        }
        if (url != INTERNAL_HOME_URL) {
            webViewPool.loadUrl(newTab, url)
        }
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = target.id
        _currentScreen.value = if (target.url == INTERNAL_HOME_URL) AppScreen.HOME else AppScreen.BROWSER
        if (webViewPoolInitialized) {
            webViewPool.resumeTab(target.id)
        }
    }

    fun onAppPaused() {
        if (webViewPoolInitialized) {
            webViewPool.pauseAll()
        }
    }

    fun onAppResumed() {
        if (webViewPoolInitialized) {
            val active = activeTab()
            if (_currentScreen.value == AppScreen.BROWSER && active.url != INTERNAL_HOME_URL) {
                webViewPool.resumeTab(active.id)
            }
        }
    }

    fun closeTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (!target.isPrivate && target.url != INTERNAL_HOME_URL) {
            _closedTabs.value = (listOf(ClosedTabRecord(target.url, target.title)) + _closedTabs.value).take(15)
        }
        val wasLastPrivate = webViewPool.destroyTab(tabId, target.isPrivate)
        if (wasLastPrivate) {
            privacyService.clearPrivateSessionData()
        }
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val replacement = BrowserTab(title = "Home", isPrivate = false)
            _tabs.value = listOf(replacement)
            _activeTabId.value = replacement.id
            _currentScreen.value = AppScreen.HOME
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.last().id
            }
        }
    }

    fun closeAllTabs(privateOnly: Boolean) {
        val toClose = _tabs.value.filter { if (privateOnly) it.isPrivate else true }
        var closedLastPrivate = false
        toClose.forEach { tab ->
            if (!tab.isPrivate && tab.url != INTERNAL_HOME_URL) {
                _closedTabs.value = (listOf(ClosedTabRecord(tab.url, tab.title)) + _closedTabs.value).take(15)
            }
            if (webViewPool.destroyTab(tab.id, tab.isPrivate)) {
                closedLastPrivate = true
            }
        }
        if (closedLastPrivate) {
            privacyService.clearPrivateSessionData()
        }
        val remaining = _tabs.value.filterNot { if (privateOnly) it.isPrivate else true }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(title = "Home", isPrivate = false)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
            _currentScreen.value = AppScreen.HOME
        } else {
            _tabs.value = remaining
            if (remaining.none { it.id == _activeTabId.value }) {
                _activeTabId.value = remaining.last().id
            }
        }
    }

    fun restoreLastClosedTab() {
        val record = _closedTabs.value.firstOrNull() ?: return
        _closedTabs.value = _closedTabs.value.drop(1)
        openNewTab(url = record.url, isPrivate = false, switchTo = true)
    }

    fun toggleDesktopMode() {
        val tab = activeTab()
        val updated = tab.copy(desktopMode = !tab.desktopMode)
        _tabs.value = _tabs.value.map { if (it.id == tab.id) updated else it }
        webViewPool.getExisting(tab.id)?.let {
            webViewPool.applySettingsToAll(listOf(updated))
            if (updated.url != INTERNAL_HOME_URL) it.reload()
        }
        emitToast(if (updated.desktopMode) "Desktop site enabled" else "Mobile site enabled")
    }

    fun goBackInActiveTab(): Boolean {
        val tab = activeTab()
        if (tab.url == INTERNAL_HOME_URL) return false
        return if (webViewPool.goBack(tab.id)) {
            true
        } else {
            submitAddressInput(INTERNAL_HOME_URL)
            true
        }
    }

    fun goForwardInActiveTab() {
        webViewPool.goForward(activeTab().id)
    }

    fun reloadOrStopActiveTab() {
        val tab = activeTab()
        if (tab.isLoading) {
            webViewPool.stopLoading(tab.id)
            _tabs.value = _tabs.value.map { if (it.id == tab.id) it.copy(isLoading = false, progress = 0) else it }
        } else if (tab.url != INTERNAL_HOME_URL) {
            webViewPool.reload(tab.id)
        }
    }

    fun copyUrlToClipboard(url: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("URL", url))
        emitToast("URL copied")
    }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        _customFullscreenView.value = null
    }

    fun dismissSslWarning() {
        _sslWarning.value = null
    }

    fun resolvePermissionPrompt(granted: Boolean, remember: Boolean) {
        val prompt = _permissionPrompt.value ?: return
        _permissionPrompt.value = null
        prompt.onDecision(granted)
        if (remember) {
            viewModelScope.launch {
                db.sitePermissionDao().upsert(
                    SitePermissionEntity(
                        origin = privacyService.extractOrigin(prompt.info.origin),
                        permissionType = prompt.info.permissionTypes.joinToString(","),
                        granted = granted,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun deleteSitePermission(item: SitePermissionItem) {
        viewModelScope.launch {
            db.sitePermissionDao().delete(item.origin, item.permissionType)
        }
    }

    fun clearAllSitePermissions() {
        viewModelScope.launch {
            db.sitePermissionDao().clearAll()
        }
    }

    // Bookmarks
    fun addOrUpdateBookmark(
        id: String? = null,
        title: String,
        url: String,
        folder: String = "General",
    ) {
        val cleanUrl = url.trim()
        if (!privacyService.isSafeWebScheme(cleanUrl)) {
            emitToast("Enter a valid http:// or https:// URL")
            return
        }
        val now = System.currentTimeMillis()
        val item = BookmarkItem(
            id = id ?: UUID.randomUUID().toString(),
            title = title.trim().ifBlank { privacyService.extractHost(cleanUrl) }.take(200),
            url = cleanUrl.take(2048),
            folder = folder.trim().ifBlank { "General" }.take(60),
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        viewModelScope.launch {
            db.bookmarkDao().upsert(
                BookmarkEntity(item.id, item.title, item.url, item.folder, item.createdAtMillis, item.updatedAtMillis)
            )
            emitToast("Bookmark saved")
            if (_currentUser.value != null) {
                cloudSyncRepo.upsertBookmark(item)
            }
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch {
            db.bookmarkDao().deleteById(id)
            if (_currentUser.value != null) {
                cloudSyncRepo.deleteBookmark(id)
            }
        }
    }

    // Shortcuts
    fun addShortcut(title: String, url: String) {
        val cleanUrl = searchService.resolveToUrl(url, _settings.value.searchEngine, _settings.value.httpsFirst)
        if (!privacyService.isSafeWebScheme(cleanUrl)) {
            emitToast("Enter a valid website address")
            return
        }
        val item = ShortcutItem(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { privacyService.extractHost(cleanUrl) }.take(60),
            url = cleanUrl.take(2048),
            sortOrder = (shortcuts.value.maxOfOrNull { it.sortOrder } ?: -1) + 1,
        )
        viewModelScope.launch {
            db.shortcutDao().upsert(ShortcutEntity(item.id, item.title, item.url, item.sortOrder))
            if (_currentUser.value != null) {
                cloudSyncRepo.upsertShortcut(item)
            }
        }
    }

    fun deleteShortcut(id: String) {
        viewModelScope.launch {
            db.shortcutDao().deleteById(id)
            if (_currentUser.value != null) {
                cloudSyncRepo.deleteShortcut(id)
            }
        }
    }

    // History
    private fun recordHistory(title: String, url: String) {
        val item = HistoryItem(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { url }.take(200),
            url = url.take(2048),
            visitedAtMillis = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            db.historyDao().upsert(HistoryEntity(item.id, item.title, item.url, item.visitedAtMillis))
            if (_currentUser.value != null) {
                cloudSyncRepo.upsertHistory(item)
            }
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            db.historyDao().deleteById(id)
            if (_currentUser.value != null) {
                cloudSyncRepo.deleteHistory(id)
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            db.historyDao().clearAll()
            emitToast(
                if (_currentUser.value != null) {
                    "Local history cleared (cloud-synced copies remain in your account)"
                } else {
                    "History cleared"
                }
            )
        }
    }

    fun clearAllBrowsingData() {
        privacyService.clearAllCookiesAndWebStorage()
        webViewPool.clearAllCaches()
        privacyService.resetBlockedCounter()
        viewModelScope.launch {
            db.historyDao().clearAll()
            db.sitePermissionDao().clearAll()
            emitToast("Cookies, cache, history & permissions cleared")
        }
    }

    // Settings
    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        viewModelScope.launch {
            prefsManager.updateSettings(transform)
            val updated = prefsManager.settingsFlow.first()
            _settings.value = updated
            webViewPool.applySettingsToAll(_tabs.value)
            if (_currentUser.value != null) {
                cloudSyncRepo.saveSettings(updated)
            }
        }
    }

    fun setSearchEngine(engine: SearchEngine) = updateSettings { it.copy(searchEngine = engine) }
    fun setLanguage(language: AppLanguage) = updateSettings { it.copy(language = language) }
    fun setThemeMode(themeMode: ThemeMode) = updateSettings { it.copy(themeMode = themeMode) }
    fun setFontScale(percent: Int) = updateSettings { it.copy(fontScalePercent = percent.coerceIn(75, 150)) }

    // Manual full cloud sync
    fun triggerManualSync() {
        if (_currentUser.value == null) {
            emitToast("Sign in with Google first to sync")
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            _syncStatus.value = "Syncing..."
            val result = cloudSyncRepo.syncAllUp(
                bookmarks = bookmarks.value,
                history = history.value,
                shortcuts = shortcuts.value,
                settings = _settings.value,
            )
            _isSyncing.value = false
            result.fold(
                onSuccess = { count ->
                    _syncStatus.value = "Synced $count records to cloud"
                    emitToast("Cloud sync complete")
                },
                onFailure = { err ->
                    _syncStatus.value = "Sync error: ${err.localizedMessage ?: "Permission or network issue"}"
                }
            )
        }
    }

    // Yakuza AI
    fun openAiSheet() {
        _isAiOpen.value = true
    }

    fun closeAiSheet() {
        _isAiOpen.value = false
    }

    fun updatePageContextPermission(transform: (PageContextPermission) -> PageContextPermission) {
        _pageContextPermission.value = transform(_pageContextPermission.value)
    }

    fun clearAiChat() {
        _aiMessages.value = emptyList()
    }

    fun triggerAiQuickAction(action: AiQuickAction, customQuery: String = "") {
        val tab = activeTab()
        val isArabic = _settings.value.language == AppLanguage.AR
        val prompt = when (action) {
            AiQuickAction.SUMMARIZE ->
                if (isArabic) "لخّص الصفحة الحالية في نقاط واضحة وموجزة." else "Summarize the current webpage in clear bullet points."
            AiQuickAction.EXPLAIN ->
                if (isArabic) "اشرح محتوى هذه المقالة أو النص المحدد بأسلوب مبسط وواضح." else "Explain this article or selected text simply and clearly."
            AiQuickAction.TRANSLATE ->
                if (isArabic) "ترجم المحتوى الرئيسي للصفحة إلى اللغة العربية بشكل طبيعي ودقيق." else "Translate the main content of this page into clear English."
            AiQuickAction.EXTRACT ->
                if (isArabic) "استخرج الحقائق الأساسية والتواريخ والأرقام والنقاط المهمة من الصفحة." else "Extract the key facts, dates, figures, and takeaways from this page."
            AiQuickAction.COMPARE_TABS -> {
                val perm = _pageContextPermission.value
                if (!perm.includeUrl && !perm.includeTitle) {
                    emitToast("Enable Share Title or Share URL to compare tabs")
                    return
                }
                val tabSummary = aiRepository.buildCompareTabsSummary(
                    tabs = _tabs.value.map { Triple(it.title, it.url, it.isPrivate) },
                    permission = perm,
                    internalHomeUrl = INTERNAL_HOME_URL,
                )
                if (tabSummary.isBlank()) {
                    emitToast("Open regular (non-private) websites to compare tabs")
                    return
                }
                if (isArabic) "قارن بين التبويبات المفتوحة التالية وأوضح الفروق بينها:\n$tabSummary"
                else "Compare these currently open browser tabs and highlight how they differ:\n$tabSummary"
            }
            AiQuickAction.WEB_SEARCH -> {
                val q = customQuery.trim().ifBlank { tab.title }
                if (isArabic) "قدّم إجابة موثقة ومحدثة حول: $q مع تضمين روابط مصادر https:// قابلة للنقر."
                else "Provide a grounded, well-sourced answer for: $q and include clickable https:// source links."
            }
        }
        sendAiPrompt(prompt)
    }

    fun sendAiPrompt(userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty() || _aiBusy.value) return

        val tab = activeTab()
        val perm = _pageContextPermission.value
        val shouldReadDom = perm.includeContent && tab.url != INTERNAL_HOME_URL

        _aiBusy.value = true
        val userMessage = AiMessage(isUser = true, text = clean)
        val assistantMsgId = UUID.randomUUID().toString()
        _aiMessages.value = _aiMessages.value + userMessage + AiMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true,
        )

        val executeCall: (String) -> Unit = { domText ->
            viewModelScope.launch {
                try {
                    val contextBlock = if (tab.url != INTERNAL_HOME_URL) {
                        aiRepository.buildPageContextBlock(perm, tab.url, tab.title, domText)
                    } else ""
                    val fullPrompt = if (contextBlock.isNotBlank()) {
                        "$contextBlock\n\nUser request:\n$clean"
                    } else {
                        clean
                    }
                    val historyContents = _aiMessages.value
                        .filter { !it.isStreaming && !it.isError && it.id != userMessage.id }
                        .takeLast(8)
                        .map { msg ->
                            com.google.firebase.ai.type.content(if (msg.isUser) "user" else "model") {
                                text(msg.text)
                            }
                        }

                    val finalReply = aiRepository.streamChatTurn(
                        history = historyContents,
                        userPrompt = fullPrompt,
                        onChunk = { accumulated ->
                            _aiMessages.value = _aiMessages.value.map {
                                if (it.id == assistantMsgId) it.copy(text = accumulated, isStreaming = true) else it
                            }
                        }
                    )
                    if (finalReply.isBlank()) {
                        _aiMessages.value = _aiMessages.value.map {
                            if (it.id == assistantMsgId) {
                                it.copy(
                                    text = "AI returned an empty response. Please try again.",
                                    isStreaming = false,
                                    isError = true,
                                )
                            } else it
                        }
                    } else {
                        val links = aiRepository.extractSourceLinks(
                            finalReply,
                            if (perm.includeUrl && tab.url != INTERNAL_HOME_URL) tab.url else null
                        )
                        _aiMessages.value = _aiMessages.value.map {
                            if (it.id == assistantMsgId) {
                                it.copy(text = finalReply, sources = links, isStreaming = false, isError = false)
                            } else it
                        }
                    }
                } catch (e: TimeoutCancellationException) {
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == assistantMsgId) {
                            it.copy(
                                text = "Yakuza AI request timed out. Check your connection and try again.",
                                isStreaming = false,
                                isError = true,
                            )
                        } else it
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _aiMessages.value = _aiMessages.value.map {
                        if (it.id == assistantMsgId) {
                            it.copy(
                                text = "Yakuza AI error: ${e.localizedMessage ?: "Unable to reach Firebase AI Logic. Verify App Check and project provisioning."}",
                                isStreaming = false,
                                isError = true,
                            )
                        } else it
                    }
                } finally {
                    _aiBusy.value = false
                }
            }
        }

        if (shouldReadDom) {
            webViewPool.extractReadableText(tab.id) { extracted ->
                executeCall(extracted)
            }
        } else {
            executeCall("")
        }
    }

    fun emitToast(message: String) {
        viewModelScope.launch { _toastEvents.emit(message) }
    }

    override fun onCleared() {
        super.onCleared()
        stopCloudListeners()
        authListener?.let {
            try { Firebase.auth.removeAuthStateListener(it) } catch (_: Exception) {}
        }
        if (webViewPoolInitialized) {
            webViewPool.destroyAll()
        }
    }
}
