package com.example.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI
import java.util.Locale

class PrivacySecurityService {

    private val _blockedRequestsCount = MutableStateFlow(0)
    val blockedRequestsCount: StateFlow<Int> = _blockedRequestsCount.asStateFlow()

    private val _diagnosticsLog = MutableStateFlow<List<String>>(emptyList())
    val diagnosticsLog: StateFlow<List<String>> = _diagnosticsLog.asStateFlow()

    // Curated well-known ad/analytics/tracker host list for fast on-device WebView request blocking
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "connect.facebook.net",
        "an.facebook.com",
        "pixel.facebook.com",
        "ads.twitter.com",
        "analytics.tiktok.com",
        "ads-api.tiktok.com",
        "taboola.com",
        "outbrain.com",
        "scorecardresearch.com",
        "quantserve.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "adnxs.com",
        "openx.net",
        "amazon-adsystem.com",
        "moatads.com",
        "mixpanel.com",
        "segment.io",
        "hotjar.com",
        "fullstory.com",
        "amplitude.com",
        "bugsnag.com",
        "sentry.io",
        "bat.bing.com",
        "ads.linkedin.com",
        "snap.licdn.com",
    )

    fun shouldBlockRequest(url: String?, blockingEnabled: Boolean): Boolean {
        if (!blockingEnabled || url.isNullOrBlank()) return false
        val host = try {
            URI(url).host?.lowercase(Locale.ROOT) ?: return false
        } catch (_: Exception) {
            return false
        }
        val matched = blockedHosts.any { tracker ->
            host == tracker || host.endsWith(".$tracker")
        }
        if (matched) {
            _blockedRequestsCount.value = _blockedRequestsCount.value + 1
            logDiagnostic("Blocked tracker: $host")
        }
        return matched
    }

    fun isSafeWebScheme(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun isSecureUrl(url: String): Boolean =
        url.trim().lowercase(Locale.ROOT).startsWith("https://")

    fun extractHost(url: String): String {
        return try {
            URI(url).host?.ifBlank { url } ?: url
        } catch (_: Exception) {
            url
        }
    }

    fun extractOrigin(url: String): String {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme ?: "https"
            val host = uri.host ?: return url
            val port = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$port"
        } catch (_: Exception) {
            url
        }
    }

    fun clearAllCookiesAndWebStorage() {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
            WebStorage.getInstance().deleteAllData()
            logDiagnostic("Cleared cookies and WebStorage")
        } catch (e: Exception) {
            logDiagnostic("Failed clearing cookies: ${e.message}")
        }
    }

    fun resetBlockedCounter() {
        _blockedRequestsCount.value = 0
    }

    fun logDiagnostic(event: String) {
        val entry = "${java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date())} · $event"
        _diagnosticsLog.value = (listOf(entry) + _diagnosticsLog.value).take(80)
    }
}
