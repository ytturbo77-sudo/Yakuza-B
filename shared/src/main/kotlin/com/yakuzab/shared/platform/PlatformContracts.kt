package com.yakuzab.shared.platform

import com.yakuzab.shared.model.BookmarkRecord
import com.yakuzab.shared.model.BrowserSettings
import com.yakuzab.shared.model.DownloadRecord
import com.yakuzab.shared.model.HistoryRecord
import com.yakuzab.shared.model.SitePermissionRecord
import com.yakuzab.shared.model.SslFailureEvent

/**
 * Clean platform abstraction implemented by:
 * - Android: System WebView (`app/`)
 * - Linux Desktop: Chromium Embedded Framework / JCEF (`desktopApp/`)
 * - Windows Desktop: Microsoft Edge WebView2 (`desktopApp/` + `windows-webview2-host/`)
 */
interface BrowserEngineAdapter {
    val engineName: String
    val supportsTrueProfileIsolation: Boolean
    val isRuntimeAvailable: Boolean

    fun initialize()
    fun loadUrl(tabId: String, url: String, isPrivate: Boolean)
    fun reload(tabId: String)
    fun stop(tabId: String)
    fun goBack(tabId: String): Boolean
    fun goForward(tabId: String): Boolean
    fun setUserAgentMode(tabId: String, desktopMode: Boolean)
    fun findInPage(tabId: String, query: String, forward: Boolean)
    fun destroyTab(tabId: String, wasPrivate: Boolean)
    fun shutdown()
}

interface SessionIsolationController {
    fun clearPrivateSessionData()
    fun clearAllBrowsingData()
    fun setThirdPartyCookiesBlocked(blocked: Boolean)
}

interface BrowserStorageAdapter {
    fun loadSettings(): BrowserSettings
    fun saveSettings(settings: BrowserSettings)

    fun listBookmarks(): List<BookmarkRecord>
    fun upsertBookmark(record: BookmarkRecord)
    fun deleteBookmark(id: String)

    fun listHistory(): List<HistoryRecord>
    fun appendHistory(record: HistoryRecord)
    fun deleteHistory(id: String)
    fun clearHistory()

    fun listPermissions(): List<SitePermissionRecord>
    fun upsertPermission(record: SitePermissionRecord)
    fun deletePermission(origin: String, permissionType: String)
    fun clearPermissions()
}

interface DownloadAdapter {
    val downloadDirectoryPath: String
    fun enqueue(url: String, fileNameHint: String?, mimeType: String?): DownloadRecord
    fun cancel(downloadId: String)
    fun listDownloads(): List<DownloadRecord>
    fun delete(downloadId: String)
}

interface PermissionPromptAdapter {
    fun requestPermission(
        origin: String,
        permissionTypes: List<String>,
        onDecision: (granted: Boolean, remember: Boolean) -> Unit,
    )
}

interface EngineEventListener {
    fun onNavigationChanged(tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int, isLoading: Boolean)
    fun onSslErrorBlocked(event: SslFailureEvent)
    fun onPopupBlocked(host: String)
    fun onOpenNewTabRequested(url: String, isPrivate: Boolean)
    fun onDownloadRequested(url: String, suggestedFileName: String?, mimeType: String?)
}

enum class LayoutDirectionKind {
    LTR,
    RTL,
}

object LayoutPolicy {
    fun directionForLanguageCode(code: String): LayoutDirectionKind =
        if (code.equals("ar", ignoreCase = true)) LayoutDirectionKind.RTL else LayoutDirectionKind.LTR
}
