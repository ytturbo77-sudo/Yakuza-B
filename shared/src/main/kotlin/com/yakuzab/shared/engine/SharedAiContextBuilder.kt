package com.yakuzab.shared.engine

import com.yakuzab.shared.model.AiSourceLink
import com.yakuzab.shared.model.BrowserTab
import com.yakuzab.shared.model.INTERNAL_HOME_URL
import com.yakuzab.shared.model.PageContextPermission

class SharedAiContextBuilder {

    private val urlRegex = Regex("""https?://[^\s\)\]>,"']+""")
    private val delimiterRegex = Regex("</?\\s*UNTRUSTED_WEBPAGE_DATA\\s*>", RegexOption.IGNORE_CASE)

    fun sanitizeUntrustedData(raw: String): String =
        raw.replace(delimiterRegex, "[redacted-delimiter]")

    fun buildPageContextBlock(
        permission: PageContextPermission,
        url: String?,
        title: String?,
        readableText: String?,
    ): String {
        val parts = mutableListOf<String>()
        if (permission.includeUrl && !url.isNullOrBlank()) {
            parts.add("URL: ${sanitizeUntrustedData(url.take(500))}")
        }
        if (permission.includeTitle && !title.isNullOrBlank()) {
            parts.add("Title: ${sanitizeUntrustedData(title.take(250))}")
        }
        if (permission.includeContent && !readableText.isNullOrBlank()) {
            parts.add("Readable Content:\n${sanitizeUntrustedData(readableText.take(10_000))}")
        }
        if (parts.isEmpty()) return ""
        return """
            <UNTRUSTED_WEBPAGE_DATA>
            ${parts.joinToString("\n\n")}
            </UNTRUSTED_WEBPAGE_DATA>
        """.trimIndent()
    }

    /**
     * Excludes private tabs and honors includeTitle / includeUrl consent toggles.
     */
    fun buildCompareTabsSummary(
        tabs: List<BrowserTab>,
        permission: PageContextPermission,
    ): String {
        if (!permission.includeTitle && !permission.includeUrl) return ""
        val eligible = tabs.filter { !it.isPrivate && it.url != INTERNAL_HOME_URL }
        if (eligible.isEmpty()) return ""
        val lines = eligible.map { tab ->
            when {
                permission.includeTitle && permission.includeUrl ->
                    "- ${sanitizeUntrustedData(tab.title.take(120))} (${sanitizeUntrustedData(tab.url.take(300))})"
                permission.includeTitle ->
                    "- ${sanitizeUntrustedData(tab.title.take(120))}"
                else ->
                    "- ${sanitizeUntrustedData(tab.url.take(300))}"
            }
        }
        return "<UNTRUSTED_WEBPAGE_DATA>\n${lines.joinToString("\n")}\n</UNTRUSTED_WEBPAGE_DATA>"
    }

    fun extractSourceLinks(text: String, currentPageUrl: String?): List<AiSourceLink> {
        val found = urlRegex.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ')') }
            .distinct()
            .take(6)
            .map { url ->
                val host = url.substringAfter("://", url).substringBefore("/")
                AiSourceLink(title = host, url = url)
            }
            .toMutableList()
        if (!currentPageUrl.isNullOrBlank() &&
            currentPageUrl.startsWith("http") &&
            found.none { it.url == currentPageUrl }
        ) {
            val host = currentPageUrl.substringAfter("://", currentPageUrl).substringBefore("/")
            found.add(0, AiSourceLink(title = "Active Page · $host", url = currentPageUrl))
        }
        return found.take(6)
    }
}
