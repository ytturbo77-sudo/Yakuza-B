package com.yakuzab.desktop

import com.yakuzab.shared.engine.SharedPrivacyGuard
import com.yakuzab.shared.model.SslFailureEvent
import com.yakuzab.shared.platform.BrowserEngineAdapter
import com.yakuzab.shared.platform.EngineEventListener
import com.yakuzab.shared.platform.SessionIsolationController
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Windows desktop browser engine bridge targeting Microsoft Edge WebView2 Runtime.
 *
 * Launches the companion native host (`desktopApp/windows-webview2-host/`) over stdio
 * JSON-lines IPC. Never simulates rendering if WebView2 Runtime or the host executable is absent;
 * instead reports `isRuntimeAvailable = false` with explicit Microsoft Evergreen installation guidance.
 */
class WindowsWebView2BrowserEngine(
    private val hostExecutable: File,
    private val privacyGuard: SharedPrivacyGuard,
    private val listener: EngineEventListener,
) : BrowserEngineAdapter, SessionIsolationController {

    override val engineName: String = "Microsoft Edge WebView2 Runtime"
    override val supportsTrueProfileIsolation: Boolean = true
    override val isRuntimeAvailable: Boolean
        get() = isWindows() && detectWebView2Runtime() && hostExecutable.exists()

    private var process: Process? = null
    private var writer: BufferedWriter? = null
    private var readerThread: Thread? = null
    private val tabModes = ConcurrentHashMap<String, Boolean>()

    override fun initialize() {
        if (!isRuntimeAvailable) {
            privacyGuard.logDiagnostic("WebView2 runtime or host executable not available")
            return
        }
        val proc = ProcessBuilder(hostExecutable.absolutePath)
            .redirectErrorStream(false)
            .start()
        process = proc
        writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
        readerThread = Thread({
            BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    handleHostEvent(line.orEmpty())
                }
            }
        }, "yakuza-webview2-ipc").apply {
            isDaemon = true
            start()
        }
    }

    override fun loadUrl(tabId: String, url: String, isPrivate: Boolean) {
        if (!privacyGuard.isSafeWebScheme(url)) return
        tabModes[tabId] = isPrivate
        sendCommand("""{"cmd":"load","tabId":"${esc(tabId)}","url":"${esc(url)}","private":$isPrivate}""")
    }

    override fun reload(tabId: String) =
        sendCommand("""{"cmd":"reload","tabId":"${esc(tabId)}"}""")

    override fun stop(tabId: String) =
        sendCommand("""{"cmd":"stop","tabId":"${esc(tabId)}"}""")

    override fun goBack(tabId: String): Boolean {
        sendCommand("""{"cmd":"back","tabId":"${esc(tabId)}"}""")
        return true
    }

    override fun goForward(tabId: String): Boolean {
        sendCommand("""{"cmd":"forward","tabId":"${esc(tabId)}"}""")
        return true
    }

    override fun setUserAgentMode(tabId: String, desktopMode: Boolean) =
        sendCommand("""{"cmd":"ua","tabId":"${esc(tabId)}","desktop":$desktopMode}""")

    override fun findInPage(tabId: String, query: String, forward: Boolean) =
        sendCommand("""{"cmd":"find","tabId":"${esc(tabId)}","query":"${esc(query)}","forward":$forward}""")

    override fun destroyTab(tabId: String, wasPrivate: Boolean) {
        tabModes.remove(tabId)
        sendCommand("""{"cmd":"close","tabId":"${esc(tabId)}","private":$wasPrivate}""")
    }

    override fun clearPrivateSessionData() =
        sendCommand("""{"cmd":"clear_private"}""")

    override fun clearAllBrowsingData() {
        sendCommand("""{"cmd":"clear_all"}""")
        privacyGuard.resetBlockedCounter()
    }

    override fun setThirdPartyCookiesBlocked(blocked: Boolean) =
        sendCommand("""{"cmd":"cookie_policy","blockThirdParty":$blocked}""")

    override fun shutdown() {
        try {
            sendCommand("""{"cmd":"shutdown"}""")
            writer?.close()
            process?.destroy()
        } catch (_: Exception) {
        } finally {
            writer = null
            process = null
            tabModes.clear()
        }
    }

    private fun sendCommand(jsonLine: String) {
        val w = writer ?: return
        try {
            synchronized(this) {
                w.write(jsonLine)
                w.newLine()
                w.flush()
            }
        } catch (_: Exception) {
        }
    }

    private fun handleHostEvent(line: String) {
        when {
            line.contains("\"event\":\"ssl_blocked\"") -> {
                val url = extractJsonField(line, "url")
                listener.onSslErrorBlocked(
                    SslFailureEvent(
                        url = url,
                        host = privacyGuard.extractHost(url),
                        reason = extractJsonField(line, "reason").ifBlank { "Invalid TLS certificate" },
                        certificateSubject = "Unverified",
                    )
                )
            }
            line.contains("\"event\":\"nav\"") -> {
                listener.onNavigationChanged(
                    tabId = extractJsonField(line, "tabId"),
                    url = extractJsonField(line, "url"),
                    title = extractJsonField(line, "title"),
                    canGoBack = line.contains("\"canGoBack\":true"),
                    canGoForward = line.contains("\"canGoForward\":true"),
                )
            }
            line.contains("\"event\":\"popup_blocked\"") -> {
                listener.onPopupBlocked(extractJsonField(line, "host").ifBlank { "popup" })
            }
        }
    }

    private fun extractJsonField(json: String, key: String): String {
        val regex = Regex(""""$key":"((?:\\.|[^"\\])*)"""")
        return regex.find(json)?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")
            ?.replace("\\\\", "\\")
            .orEmpty()
    }

    private fun esc(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "").replace("\r", "")

    companion object {
        const val EVERGREEN_BOOTSTRAPPER_URL =
            "https://developer.microsoft.com/en-us/microsoft-edge/webview2/"

        fun isWindows(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().contains("win")

        /**
         * Detects installed Microsoft Edge WebView2 Evergreen Runtime via Windows registry keys.
         */
        fun detectWebView2Runtime(): Boolean {
            if (!isWindows()) return false
            val keys = listOf(
                "HKLM\\SOFTWARE\\WOW6432Node\\Microsoft\\EdgeUpdate\\Clients\\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}",
                "HKCU\\Software\\Microsoft\\EdgeUpdate\\Clients\\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}",
            )
            return keys.any { key ->
                try {
                    val p = ProcessBuilder("reg", "query", key, "/v", "pv").start()
                    p.waitFor() == 0
                } catch (_: Exception) {
                    false
                }
            }
        }
    }
}
