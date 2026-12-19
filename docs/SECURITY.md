# Yakuza B — Security & Privacy Summary

## Controls Implemented & Hardened

| Control | Android (`:app`) | Linux (`:desktopApp` CEF) | Windows (`windows-webview2-host`) |
| --- | --- | --- | --- |
| **TLS/SSL Error Handling** | Strictly `handler.cancel()` — never bypassed | `onCertificateError` cancels & returns `false` | `ServerCertificateErrorDetected` cancels |
| **HTTPS-First Navigation** | One-shot upgrade with per-origin loop guard & IPv6/LAN exemption | `SharedPrivacyGuard.nextHttpsUpgradeUrl()` in `onBeforeResourceLoad` | Enforced by `SharedUrlResolver` |
| **Ad & Tracker Blocker** | Thread-safe `AtomicInteger` counter, trailing-dot normalization | `SharedPrivacyGuard.shouldBlockRequest()` | `WebResourceRequested` filter returning `204` |
| **Private Browsing Isolation** | Third-party cookies disabled, `domStorageEnabled=false`, `LOAD_NO_CACHE`, session cookie flush on last private close (see note below) | Dedicated in-memory `CefRequestContext` disposed on last private close | Separate temp user-data folder + `IsInPrivateModeEnabled = true` deleted on cleanup |
| **Diagnostics Log Redaction** | URLs stripped to `scheme://host`; private-tab events suppressed | URLs stripped to `scheme://host`; private-tab events suppressed | N/A |
| **Dangerous URI Schemes** | `javascript:`, `vbscript:`, `file:` converted to search queries; external intents require allowlist + length ≤ 2048 + `CATEGORY_BROWSABLE` + `selector = null` | `isSafeWebScheme()` guard | `http://`/`https://` allowlist |
| **AI Prompt-Injection Defense** | `<UNTRUSTED_WEBPAGE_DATA>` / `</UNTRUSTED_WEBPAGE_DATA>` tags escaped; separate URL/title/content toggles; **private tabs excluded** from `COMPARE_TABS` | Shared `SharedAiContextBuilder` available | Shared `SharedAiContextBuilder` available |
| **Downloads** | Canonical path confinement (`base + File.separator`) + filename sanitization | `DesktopFileStorageAdapter.sanitizeDownloadFileName()` | `DesktopFileStorageAdapter.sanitizeDownloadFileName()` |
| **Authentication** | Google Sign-In via Jetpack `CredentialManager` only (no anonymous or password auth) | Local-only on desktop | Local-only on desktop |
| **Secret Hygiene** | `.gitignore` excludes `debug.keystore`, `debug.keystore.base64`, `*.jks`, `*.keystore`, `app/google-services.json`, `service-account*.json`, `.env.*` (keeps `.env.example`) | Same | Same |

## Honest Platform Limitation Note (Android WebView)
Standard Android `WebView` shares a single process-wide `CookieManager` / `WebStorage` profile on devices without `androidx.webkit` multi-profile `ProfileStore`. Opening a private tab in parallel with regular tabs therefore disables third-party cookies, DOM storage, and disk caching on the private tab and flushes session cookies when the last private tab closes, rather than flipping global `setAcceptCookie(false)` while normal tabs remain open. Full multi-profile isolation requires migrating to `androidx.webkit` `ProfileStore` on supported WebView versions.

## Honest History Clear Note (Android)
When signed in with Google, `clearAllHistory()` clears the local Room database only and notifies the user that cloud-synced copies remain in their account.
