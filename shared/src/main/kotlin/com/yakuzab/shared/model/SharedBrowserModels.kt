package com.yakuzab.shared.model

import java.util.UUID

const val INTERNAL_HOME_URL = "yakuza://home"

enum class PlatformTarget {
    ANDROID,
    LINUX_DESKTOP,
    WINDOWS_DESKTOP,
}

enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
    val suggestUrlTemplate: String?,
) {
    DUCKDUCKGO(
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        suggestUrlTemplate = "https://duckduckgo.com/ac/?q=%s&type=list",
    ),
    GOOGLE(
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&q=%s",
    ),
    BRAVE(
        displayName = "Brave",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        suggestUrlTemplate = "https://search.brave.com/api/suggest?q=%s",
    ),
    BING(
        displayName = "Bing",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        suggestUrlTemplate = "https://api.bing.com/osjson.aspx?query=%s",
    ),
}

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    EN("en", false),
    AR("ar", true),
}

enum class ThemeMode {
    CHARCOAL,
    OLED,
    LIGHT,
}

enum class DownloadStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun safeValueOf(raw: String): DownloadStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FAILED
    }
}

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
    val desktopUserAgent: Boolean = true,
)

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = INTERNAL_HOME_URL,
    val title: String = "New Tab",
    val isPrivate: Boolean = false,
    val desktopMode: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
)

data class ClosedTabRecord(
    val url: String,
    val title: String,
    val closedAtMillis: Long = System.currentTimeMillis(),
)

data class BookmarkRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val folder: String = "General",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class HistoryRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAtMillis: Long = System.currentTimeMillis(),
)

data class DownloadRecord(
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

data class SitePermissionRecord(
    val origin: String,
    val permissionType: String,
    val granted: Boolean,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class PageContextPermission(
    val includeUrl: Boolean = true,
    val includeTitle: Boolean = true,
    val includeContent: Boolean = true,
)

data class AiSourceLink(
    val title: String,
    val url: String,
)

data class SslFailureEvent(
    val url: String,
    val host: String,
    val reason: String,
    val certificateSubject: String,
)
