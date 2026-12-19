package com.yakuzab.shared.engine

import com.yakuzab.shared.model.INTERNAL_HOME_URL
import com.yakuzab.shared.model.SearchEngine
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class InputClassification {
    INTERNAL_HOME,
    FULL_URL,
    LOCALHOST_OR_LAN,
    IPV4_ADDRESS,
    DOMAIN,
    SEARCH_QUERY,
}

class SharedUrlResolver {

    private val ipv4Regex =
        Regex("^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)(:\\d{1,5})?(/.*)?$")
    private val localhostRegex = Regex("^localhost(:\\d{1,5})?(/.*)?$", RegexOption.IGNORE_CASE)
    private val lanHostRegex = Regex("^[a-zA-Z0-9-]+\\.local(:\\d{1,5})?(/.*)?$", RegexOption.IGNORE_CASE)
    private val ipv6LoopbackRegex = Regex("^\\[::1](:\\d{1,5})?(/.*)?$")
    private val domainRegex = Regex("^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:\\d{1,5})?(/.*)?$")
    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.+")

    fun classifyInput(rawInput: String): InputClassification {
        val input = rawInput.trim()
        if (input.isEmpty() || input.equals(INTERNAL_HOME_URL, ignoreCase = true)) {
            return InputClassification.INTERNAL_HOME
        }
        val lower = input.lowercase()
        if (lower.startsWith("javascript:") ||
            lower.startsWith("vbscript:") ||
            lower.startsWith("file:") ||
            lower.startsWith("data:")
        ) {
            return InputClassification.SEARCH_QUERY
        }
        if (schemeRegex.matches(input)) {
            return if (lower.startsWith("http://") || lower.startsWith("https://")) {
                InputClassification.FULL_URL
            } else {
                InputClassification.SEARCH_QUERY
            }
        }
        if (input.contains(" ")) {
            return InputClassification.SEARCH_QUERY
        }
        if (localhostRegex.matches(input) || lanHostRegex.matches(input) || ipv6LoopbackRegex.matches(input)) {
            return InputClassification.LOCALHOST_OR_LAN
        }
        if (ipv4Regex.matches(input)) {
            return InputClassification.IPV4_ADDRESS
        }
        if (domainRegex.matches(input)) {
            return InputClassification.DOMAIN
        }
        return InputClassification.SEARCH_QUERY
    }

    fun resolveToUrl(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsFirst: Boolean,
    ): String {
        val trimmed = rawInput.trim()
        return when (classifyInput(trimmed)) {
            InputClassification.INTERNAL_HOME -> INTERNAL_HOME_URL
            InputClassification.FULL_URL -> {
                if (httpsFirst && trimmed.startsWith("http://", ignoreCase = true) && !isLocalAddress(trimmed)) {
                    "https://" + trimmed.substring(7)
                } else {
                    trimmed
                }
            }
            InputClassification.LOCALHOST_OR_LAN -> "http://$trimmed"
            InputClassification.IPV4_ADDRESS -> "http://$trimmed"
            InputClassification.DOMAIN -> {
                val scheme = if (httpsFirst) "https" else "http"
                "$scheme://$trimmed"
            }
            InputClassification.SEARCH_QUERY -> {
                val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
                searchEngine.searchUrlTemplate.format(encoded)
            }
        }
    }

    fun isLocalAddress(url: String): Boolean {
        val authority = url.substringAfter("://", url)
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringAfterLast("@")
            .lowercase()
        val hostPart = if (authority.startsWith("[")) {
            authority.substringAfter("[").substringBefore("]")
        } else {
            authority.substringBefore(":")
        }.trimEnd('.')
        return hostPart == "localhost" ||
            hostPart == "127.0.0.1" ||
            hostPart == "0.0.0.0" ||
            hostPart == "::1" ||
            hostPart == "10.0.2.2" ||
            hostPart.endsWith(".local") ||
            hostPart.startsWith("192.168.") ||
            hostPart.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(hostPart)
    }
}
