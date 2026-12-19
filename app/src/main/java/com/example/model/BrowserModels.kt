package com.example.model

import java.util.UUID

const val INTERNAL_HOME_URL = "yakuza://home"

enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
    val suggestUrlTemplate: String?,
) {
    GOOGLE(
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"
    ),
    DUCKDUCKGO(
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        suggestUrlTemplate = "https://duckduckgo.com/ac/?q=%s&type=list"
    ),
    BING(
        displayName = "Bing",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        suggestUrlTemplate = "https://api.bing.com/osjson.aspx?query=%s"
    ),
    BRAVE(
        displayName = "Brave Search",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        suggestUrlTemplate = "https://search.brave.com/api/suggest?q=%s"
    );

    companion object {
        fun safeValueOf(raw: String?): SearchEngine =
            entries.firstOrNull { it.name == raw } ?: DUCKDUCKGO
    }
}

enum class AppLanguage {
    EN, AR;
    companion object {
        fun safeValueOf(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class ThemeMode {
    CHARCOAL, OLED, LIGHT;
    companion object {
        fun safeValueOf(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: CHARCOAL
    }
}

enum class AppScreen {
    HOME,
    BROWSER,
    TABS,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    PRIVACY_SETTINGS,
    GENERAL_SETTINGS,
    ACCOUNT,
    ABOUT,
}

enum class DownloadStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun safeValueOf(raw: String?): DownloadStatus =
            entries.firstOrNull { it.name == raw } ?: FAILED
    }
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = INTERNAL_HOME_URL,
    val title: String = "New Tab",
    val isPrivate: Boolean = false,
    val desktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
)

data class ClosedTabRecord(
    val url: String,
    val title: String,
    val closedAtMillis: Long = System.currentTimeMillis(),
)

data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val folder: String = "General",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class HistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAtMillis: Long = System.currentTimeMillis(),
)

data class ShortcutItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val sortOrder: Int = 0,
)

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val mimeType: String = "application/octet-stream",
    val filePath: String = "",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.IN_PROGRESS,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class SitePermissionItem(
    val origin: String,
    val permissionType: String,
    val granted: Boolean,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val homepage: String = INTERNAL_HOME_URL,
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: ThemeMode = ThemeMode.CHARCOAL,
    val fontScalePercent: Int = 100,
    val blockThirdPartyCookies: Boolean = true,
    val blockPopups: Boolean = true,
    val blockAdsAndTrackers: Boolean = true,
    val httpsFirst: Boolean = true,
    val excludePrivateFromHistory: Boolean = true,
    val notificationsEnabled: Boolean = true,
)

data class SslWarningInfo(
    val url: String,
    val host: String,
    val reason: String,
    val certificateSubject: String,
)

data class PendingSitePermission(
    val origin: String,
    val permissionTypes: List<String>,
    val isGeolocation: Boolean,
)

data class AiSourceLink(
    val title: String,
    val url: String,
)

data class AiMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val sources: List<AiSourceLink> = emptyList(),
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class PageContextPermission(
    val includeUrl: Boolean = true,
    val includeTitle: Boolean = true,
    val includeContent: Boolean = false,
)

enum class AiQuickAction {
    SUMMARIZE,
    EXPLAIN,
    TRANSLATE,
    EXTRACT,
    COMPARE_TABS,
    WEB_SEARCH,
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
