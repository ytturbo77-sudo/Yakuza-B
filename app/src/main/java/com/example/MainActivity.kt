package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.attemptAutoSignIn
import com.example.config.configureAppCheck
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.INTERNAL_HOME_URL
import com.example.ui.BrowserViewModel
import com.example.ui.components.SitePermissionDialog
import com.example.ui.components.StrictSslWarningDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.ActiveBrowserScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.GeneralSettingsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomePageScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.TabsManagerScreen
import com.example.ui.screens.YakuzaAiSheet
import com.example.ui.theme.YakuzaBTheme

class MainActivity : ComponentActivity() {

    private var pendingViewUrl: String? = null
    private var activeViewModel: BrowserViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        pendingViewUrl = extractViewUrl(intent)

        setContent {
            val viewModel: BrowserViewModel = viewModel()
            activeViewModel = viewModel
            LaunchedEffect(pendingViewUrl) {
                pendingViewUrl?.let { url ->
                    viewModel.openExternalUrlInBrowser(url)
                    pendingViewUrl = null
                }
            }
            YakuzaBRoot(viewModel = viewModel)
        }
    }

    override fun onPause() {
        super.onPause()
        activeViewModel?.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        activeViewModel?.onAppResumed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractViewUrl(intent)?.let { url ->
            pendingViewUrl = url
        }
    }

    private fun extractViewUrl(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString ?: return null
            if (data.startsWith("http://", ignoreCase = true) ||
                data.startsWith("https://", ignoreCase = true)
            ) {
                return data
            }
        }
        return null
    }
}

@Composable
private fun YakuzaBRoot(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val closedTabs by viewModel.closedTabs.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val blockedCount by viewModel.blockedRequestsCount.collectAsStateWithLifecycle()
    val diagnosticsLog by viewModel.diagnosticsLog.collectAsStateWithLifecycle()
    val sslWarning by viewModel.sslWarning.collectAsStateWithLifecycle()
    val permissionPrompt by viewModel.permissionPrompt.collectAsStateWithLifecycle()
    val fullscreenView by viewModel.customFullscreenView.collectAsStateWithLifecycle()
    val isAiOpen by viewModel.isAiOpen.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiBusy by viewModel.aiBusy.collectAsStateWithLifecycle()
    val pageContextPermission by viewModel.pageContextPermission.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val snackbarHostState = remember { SnackbarHostState() }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Permission outcome is handled gracefully by Android runtime checks.
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Trigger deferred data/auth startup only after initial frames have rendered so
    // SurfaceSyncGroup completes well under 1000ms on cold start.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        viewModel.onFirstFrameRendered()
        delay(1200)
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            scope = scope,
            onAuthSuccess = { },
            onUnauthenticated = { },
        )
    }

    YakuzaBTheme(
        themeMode = settings.themeMode,
        language = settings.language,
        fontScalePercent = settings.fontScalePercent,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(targetState = currentScreen, label = "yakuza_screen_transition") { screen ->
                when (screen) {
                    AppScreen.HOME -> HomePageScreen(
                        isPrivate = activeTab.isPrivate,
                        tabsCount = tabs.size,
                        settings = settings,
                        shortcuts = shortcuts,
                        recentHistory = history,
                        suggestions = suggestions,
                        blockedCount = blockedCount,
                        onQueryChanged = viewModel::onAddressQueryChanged,
                        onSubmitAddress = viewModel::submitAddressInput,
                        onOpenShortcut = viewModel::submitAddressInput,
                        onAddShortcut = viewModel::addShortcut,
                        onSelectSearchEngine = viewModel::setSearchEngine,
                        onToggleLanguage = {
                            val next = if (settings.language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN
                            viewModel.setLanguage(next)
                        },
                        onToggleAdBlock = {
                            viewModel.updateSettings { it.copy(blockAdsAndTrackers = !it.blockAdsAndTrackers) }
                        },
                        onNewPrivateTab = { viewModel.openNewTab(isPrivate = true) },
                        onOpenScreen = viewModel::navigateTo,
                        onOpenAi = viewModel::openAiSheet,
                    )

                    AppScreen.BROWSER -> ActiveBrowserScreen(
                        tab = activeTab,
                        tabsCount = tabs.size,
                        suggestions = suggestions,
                        webViewPool = viewModel.webViewPool,
                        fullscreenView = fullscreenView,
                        onExitFullscreen = viewModel::exitFullscreen,
                        onSubmitAddress = viewModel::submitAddressInput,
                        onQueryChanged = viewModel::onAddressQueryChanged,
                        onClearSuggestions = viewModel::clearSuggestions,
                        onBack = { viewModel.goBackInActiveTab() },
                        onForward = viewModel::goForwardInActiveTab,
                        onReloadOrStop = viewModel::reloadOrStopActiveTab,
                        onGoHome = { viewModel.submitAddressInput(INTERNAL_HOME_URL) },
                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                        onBookmarkCurrent = {
                            viewModel.addOrUpdateBookmark(
                                title = activeTab.title,
                                url = activeTab.url,
                            )
                        },
                        onCopyUrl = viewModel::copyUrlToClipboard,
                        onOpenScreen = viewModel::navigateTo,
                        onOpenAi = viewModel::openAiSheet,
                    )

                    AppScreen.TABS -> TabsManagerScreen(
                        tabs = tabs,
                        activeTabId = activeTabId,
                        closedTabs = closedTabs,
                        onBack = viewModel::navigateBackToBrowserOrHome,
                        onSelectTab = viewModel::selectTab,
                        onCloseTab = viewModel::closeTab,
                        onCloseAll = viewModel::closeAllTabs,
                        onNewTab = { isPrivate -> viewModel.openNewTab(isPrivate = isPrivate) },
                        onRestoreClosed = viewModel::restoreLastClosedTab,
                    )

                    AppScreen.BOOKMARKS -> {
                        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                        BookmarksScreen(
                            bookmarks = bookmarks,
                            onBack = viewModel::navigateBackToBrowserOrHome,
                            onOpenUrl = viewModel::submitAddressInput,
                            onAddOrUpdate = viewModel::addOrUpdateBookmark,
                            onDelete = viewModel::deleteBookmark,
                            onPromoteToShortcut = viewModel::addShortcut,
                        )
                    }

                    AppScreen.HISTORY -> HistoryScreen(
                        history = history,
                        excludePrivateEnabled = settings.excludePrivateFromHistory,
                        onBack = viewModel::navigateBackToBrowserOrHome,
                        onOpenUrl = viewModel::submitAddressInput,
                        onDeleteItem = viewModel::deleteHistoryItem,
                        onClearAll = viewModel::clearAllHistory,
                    )

                    AppScreen.DOWNLOADS -> {
                        val downloads by viewModel.downloads.collectAsStateWithLifecycle()
                        DownloadsScreen(
                            downloads = downloads,
                            downloadFolderPath = viewModel.downloadService.getDownloadLocationLabel(),
                            onBack = viewModel::navigateBackToBrowserOrHome,
                            onCancel = viewModel.downloadService::cancelDownload,
                            onRetry = viewModel.downloadService::retryDownload,
                            onOpen = { item ->
                                if (!viewModel.downloadService.openDownloadedFile(item)) {
                                    viewModel.emitToast("No app available to open ${item.fileName}")
                                }
                            },
                            onShare = { item ->
                                if (!viewModel.downloadService.shareDownloadedFile(item)) {
                                    viewModel.emitToast("Unable to share ${item.fileName}")
                                }
                            },
                            onDelete = viewModel.downloadService::deleteDownload,
                        )
                    }

                    AppScreen.PRIVACY_SETTINGS -> {
                        val sitePermissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
                        PrivacySettingsScreen(
                            settings = settings,
                            blockedCount = blockedCount,
                            sitePermissions = sitePermissions,
                            onBack = viewModel::navigateBackToBrowserOrHome,
                            onUpdateSettings = viewModel::updateSettings,
                            onDeletePermission = viewModel::deleteSitePermission,
                            onClearAllPermissions = viewModel::clearAllSitePermissions,
                            onClearAllBrowsingData = viewModel::clearAllBrowsingData,
                        )
                    }

                    AppScreen.GENERAL_SETTINGS -> GeneralSettingsScreen(
                        settings = settings,
                        downloadFolderPath = viewModel.downloadService.getDownloadLocationLabel(),
                        onBack = viewModel::navigateBackToBrowserOrHome,
                        onUpdateSettings = viewModel::updateSettings,
                        onOpenScreen = viewModel::navigateTo,
                        onClearAllBrowsingData = viewModel::clearAllBrowsingData,
                    )

                    AppScreen.ACCOUNT -> {
                        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                        AccountScreen(
                            currentUser = currentUser,
                            syncStatus = syncStatus,
                            isSyncing = isSyncing,
                            bookmarksCount = bookmarks.size,
                            historyCount = history.size,
                            shortcutsCount = shortcuts.size,
                            onBack = viewModel::navigateBackToBrowserOrHome,
                            onSyncNow = viewModel::triggerManualSync,
                            onAuthFeedback = viewModel::emitToast,
                        )
                    }

                    AppScreen.ABOUT -> AboutScreen(
                        diagnosticsLog = diagnosticsLog,
                        onBack = viewModel::navigateBackToBrowserOrHome,
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp),
            )
        }

        // Strict SSL Warning Dialog (never auto-bypassed)
        sslWarning?.let { warning ->
            StrictSslWarningDialog(
                warning = warning,
                onDismissSafe = viewModel::dismissSslWarning,
            )
        }

        // Website Camera / Microphone / Location permission dialog with runtime OS check
        permissionPrompt?.let { prompt ->
            SitePermissionDialog(
                prompt = prompt,
                onResolve = { granted, rememberDecision ->
                    if (granted) {
                        val needed = mutableListOf<String>()
                        prompt.info.permissionTypes.forEach { type ->
                            when (type) {
                                "Camera" -> needed.add(Manifest.permission.CAMERA)
                                "Microphone" -> needed.add(Manifest.permission.RECORD_AUDIO)
                                "Location" -> needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            settings.notificationsEnabled
                        ) {
                            // Notifications requested separately when needed
                        }
                        val missing = needed.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isNotEmpty()) {
                            runtimePermissionLauncher.launch(missing.toTypedArray())
                        }
                    }
                    viewModel.resolvePermissionPrompt(granted, rememberDecision)
                },
            )
        }

        // Built-in Yakuza AI Assistant Sheet
        if (isAiOpen) {
            YakuzaAiSheet(
                activeUrl = activeTab.url,
                activeTitle = activeTab.title,
                messages = aiMessages,
                isBusy = aiBusy,
                pageContextPermission = pageContextPermission,
                onUpdatePermission = viewModel::updatePageContextPermission,
                onQuickAction = viewModel::triggerAiQuickAction,
                onSendPrompt = viewModel::sendAiPrompt,
                onOpenSourceLink = { url ->
                    viewModel.closeAiSheet()
                    viewModel.submitAddressInput(url)
                },
                onClearChat = viewModel::clearAiChat,
                onDismiss = viewModel::closeAiSheet,
            )
        }
    }
}
