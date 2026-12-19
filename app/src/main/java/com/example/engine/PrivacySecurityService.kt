package com.example.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class PrivacySecurityService {

    private val blockedCounter = AtomicInteger(0)
    private val _blockedRequestsCount = MutableStateFlow(0)
    val blockedRequestsCount: StateFlow<Int> = _blockedRequestsCount.asStateFlow()

    private val logLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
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

    private val allowedExternalSchemes = setOf("mailto", "tel", "sms", "geo")

    fun shouldBlockRequest(
        url: String?,
        blockingEnabled: Boolean,
        isPrivate: Boolean = false,
    ): Boolean {
        if (!blockingEnabled || url.isNullOrBlank()) return false
        val host = extractNormalizedHost(url) ?: return false
        val matched = blockedHosts.any { tracker ->
            host == tracker || host.endsWith(".$tracker")
        }
        if (matched) {
            _blockedRequestsCount.value = blockedCounter.incrementAndGet()
            if (!isPrivate) {
                logDiagnostic("Blocked tracker: $host")
            }
        }
        return matched
    }

    fun shouldUpgradeToHttps(
        url: String,
        httpsFirst: Boolean,
        isLocalAddress: Boolean,
        alreadyAttempted: Boolean,
    ): String? {
        if (!httpsFirst || isLocalAddress || alreadyAttempted) return null
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(7)
        } else {
            null
        }
    }

    fun isSafeWebScheme(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    fun isAllowedExternalUri(scheme: String?, rawUri: String?): Boolean {
        if (scheme.isNullOrBlank() || rawUri.isNullOrBlank()) return false
        if (rawUri.length > MAX_EXTERNAL_URI_LENGTH) return false
        return scheme.lowercase(Locale.ROOT) in allowedExternalSchemes
    }

    fun isSecureUrl(url: String): Boolean =
        url.trim().lowercase(Locale.ROOT).startsWith("https://")

    private fun extractNormalizedHost(url: String): String? {
        return try {
            URI(url.trim()).host
                ?.lowercase(Locale.ROOT)
                ?.trimEnd('.')
                ?.ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    fun extractHost(url: String): String {
        return extractNormalizedHost(url) ?: url
    }

    fun extractOrigin(url: String): String {
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: "https"
            val host = uri.host?.trimEnd('.') ?: return url
            val port = if (uri.port != -1) ":${uri.port}" else ""
            "$scheme://$host$port"
        } catch (_: Exception) {
            url
        }
    }

    /**
     * Strips path, query parameters, fragments, and userinfo before writing to diagnostics logs.
     */
    fun redactUrlForLog(url: String): String {
        return try {
            val uri = URI(url.trim())
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: "unknown"
            val host = uri.host?.trimEnd('.') ?: return "$scheme://[redacted]"
            "$scheme://$host"
        } catch (_: Exception) {
            "[redacted-url]"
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

    /**
     * Best-effort cleanup invoked when the last private tab is closed.
     * Note: Android WebView shares a single process-wide CookieManager/WebStorage jar on devices
     * without multi-profile ProfileStore support, so callers should inform users clearly.
     */
    fun clearPrivateSessionData() {
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeSessionCookies(null)
            cookieManager.flush()
            logDiagnostic("Private session ended: session cookies flushed")
        } catch (e: Exception) {
            logDiagnostic("Private session cleanup error: ${e.javaClass.simpleName}")
        }
    }

    fun resetBlockedCounter() {
        blockedCounter.set(0)
        _blockedRequestsCount.value = 0
    }

    fun logDiagnostic(event: String) {
        synchronized(logLock) {
            val timestamp = timeFormat.format(Date())
            val entry = "$timestamp · $event"
            _diagnosticsLog.value = (listOf(entry) + _diagnosticsLog.value).take(80)
        }
    }

    companion object {
        const val MAX_EXTERNAL_URI_LENGTH = 2048
    }
}
