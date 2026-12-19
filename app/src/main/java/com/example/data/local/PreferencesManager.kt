package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.BrowserSettings
import com.example.model.INTERNAL_HOME_URL
import com.example.model.SearchEngine
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yakuzaDataStore: DataStore<Preferences> by preferencesDataStore(name = "yakuza_b_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val HOMEPAGE = stringPreferencesKey("homepage")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SCALE = intPreferencesKey("font_scale_percent")
        val BLOCK_THIRD_PARTY_COOKIES = booleanPreferencesKey("block_third_party_cookies")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val BLOCK_ADS = booleanPreferencesKey("block_ads_and_trackers")
        val HTTPS_FIRST = booleanPreferencesKey("https_first")
        val EXCLUDE_PRIVATE_HISTORY = booleanPreferencesKey("exclude_private_history")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    }

    val settingsFlow: Flow<BrowserSettings> = context.yakuzaDataStore.data.map { prefs ->
        BrowserSettings(
            searchEngine = SearchEngine.safeValueOf(prefs[Keys.SEARCH_ENGINE]),
            homepage = prefs[Keys.HOMEPAGE]?.ifBlank { INTERNAL_HOME_URL } ?: INTERNAL_HOME_URL,
            language = AppLanguage.safeValueOf(prefs[Keys.LANGUAGE]),
            themeMode = ThemeMode.safeValueOf(prefs[Keys.THEME_MODE]),
            fontScalePercent = (prefs[Keys.FONT_SCALE] ?: 100).coerceIn(75, 150),
            blockThirdPartyCookies = prefs[Keys.BLOCK_THIRD_PARTY_COOKIES] ?: true,
            blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
            blockAdsAndTrackers = prefs[Keys.BLOCK_ADS] ?: true,
            httpsFirst = prefs[Keys.HTTPS_FIRST] ?: true,
            excludePrivateFromHistory = prefs[Keys.EXCLUDE_PRIVATE_HISTORY] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
        )
    }

    suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        context.yakuzaDataStore.edit { prefs ->
            val current = BrowserSettings(
                searchEngine = SearchEngine.safeValueOf(prefs[Keys.SEARCH_ENGINE]),
                homepage = prefs[Keys.HOMEPAGE]?.ifBlank { INTERNAL_HOME_URL } ?: INTERNAL_HOME_URL,
                language = AppLanguage.safeValueOf(prefs[Keys.LANGUAGE]),
                themeMode = ThemeMode.safeValueOf(prefs[Keys.THEME_MODE]),
                fontScalePercent = (prefs[Keys.FONT_SCALE] ?: 100).coerceIn(75, 150),
                blockThirdPartyCookies = prefs[Keys.BLOCK_THIRD_PARTY_COOKIES] ?: true,
                blockPopups = prefs[Keys.BLOCK_POPUPS] ?: true,
                blockAdsAndTrackers = prefs[Keys.BLOCK_ADS] ?: true,
                httpsFirst = prefs[Keys.HTTPS_FIRST] ?: true,
                excludePrivateFromHistory = prefs[Keys.EXCLUDE_PRIVATE_HISTORY] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            )
            val updated = transform(current)
            prefs[Keys.SEARCH_ENGINE] = updated.searchEngine.name
            prefs[Keys.HOMEPAGE] = updated.homepage.ifBlank { INTERNAL_HOME_URL }
            prefs[Keys.LANGUAGE] = updated.language.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.FONT_SCALE] = updated.fontScalePercent.coerceIn(75, 150)
            prefs[Keys.BLOCK_THIRD_PARTY_COOKIES] = updated.blockThirdPartyCookies
            prefs[Keys.BLOCK_POPUPS] = updated.blockPopups
            prefs[Keys.BLOCK_ADS] = updated.blockAdsAndTrackers
            prefs[Keys.HTTPS_FIRST] = updated.httpsFirst
            prefs[Keys.EXCLUDE_PRIVATE_HISTORY] = updated.excludePrivateFromHistory
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
        }
    }

    suspend fun replaceSettings(settings: BrowserSettings) {
        updateSettings { settings }
    }
}
