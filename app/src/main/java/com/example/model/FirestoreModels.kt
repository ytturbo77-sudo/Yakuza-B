package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SyncedBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val folder: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    @ServerTimestamp val visitedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedShortcut(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SyncedPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val searchEngine: String = SearchEngine.DUCKDUCKGO.name,
    val homepage: String = INTERNAL_HOME_URL,
    val language: String = AppLanguage.EN.name,
    val themeMode: String = ThemeMode.CHARCOAL.name,
    val fontScalePercent: Long = 100L,
    val blockThirdPartyCookies: Boolean = true,
    val blockPopups: Boolean = true,
    val blockAdsAndTrackers: Boolean = true,
    val httpsFirst: Boolean = true,
    val excludePrivateFromHistory: Boolean = true,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
