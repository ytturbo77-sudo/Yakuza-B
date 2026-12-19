package com.yakuzab.shared.engine

import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class SharedPrivacyGuard(
    private val urlResolver: SharedUrlResolver = SharedUrlResolver(),
) {
    private val blockedCounter = AtomicInteger(0)
    private val attemptedHttpsUpgrades = ConcurrentHashMap.newKeySet<String>()
    private val logLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val diagnosticsRing = ArrayDeque<String>()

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

    val blockedCount: Int
        get() = blockedCounter.get()

    val diagnosticsSnapshot: List<String>
        get() = synchronized(logLock) { diagnosticsRing.toList() }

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
            blockedCounter.incrementAndGet()
            if (!isPrivate) {
                logDiagnostic("Blocked tracker: $host")
            }
        }
        return matched
    }

    /**
     * One-shot HTTPS-first upgrade with per-origin loop guard.
     * Returns the upgraded https:// URL, or null if no upgrade should occur.
     */
    fun nextHttpsUpgradeUrl(url: String, httpsFirst: Boolean): String? {
        if (!httpsFirst) return null
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return null
        if (urlResolver.isLocalAddress(trimmed)) return null
        val originKey = extractOrigin(trimmed)
        return if (attemptedHttpsUpgrades.add(originKey)) {
            "https://" + trimmed.substring(7)
        } else {
            null
        }
    }

    fun resetHttpsUpgradeHistory() {
        attemptedHttpsUpgrades.clear()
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

    fun extractHost(url: String): String = extractNormalizedHost(url) ?: url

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

    fun logDiagnostic(event: String) {
        synchronized(logLock) {
            val timestamp = timeFormat.format(Date())
            diagnosticsRing.addFirst("$timestamp · $event")
            while (diagnosticsRing.size > MAX_LOG_ENTRIES) {
                diagnosticsRing.removeLast()
            }
        }
    }

    fun resetBlockedCounter() {
        blockedCounter.set(0)
    }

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

    companion object {
        const val MAX_EXTERNAL_URI_LENGTH = 2048
        const val MAX_LOG_ENTRIES = 80
    }
}
