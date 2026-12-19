# Yakuza B — Full Project Audit

**Audit Date:** 2026-12-19  
**Repository Target:** `https://github.com/ytturbo77-sudo/Yakuza-B`  
**Workspace Git Status:** No `.git` directory present in workspace (cannot create branch, inspect commit history, push, or trigger remote GitHub Actions directly — marked `BLOCKED`).

## 1. Actual Technology Stack (Verified from Workspace Files)

| Layer | Technology | Version / Notes |
| --- | --- | --- |
| Language | Kotlin | `2.4.21` |
| Build System | Gradle (Kotlin DSL) | `9.3.1` |
| Android Gradle Plugin | AGP | `9.1.1` |
| SDK Targets | `compileSdk` / `targetSdk` / `minSdk` | `37` / `37` / `24` |
| Application Identity | `namespace` / `applicationId` | `com.example` / `com.aistudio.yakuzab.kvrxqm` |
| UI Framework | Jetpack Compose + Material 3 | Compose BOM `2026.06.01` |
| Browser Engine (Android) | Android System `WebView` | `android.webkit.WebView` |
| Local Persistence | Room (`yakuza_b_local.db`) + DataStore Preferences | Room `2.7.0`, DataStore `1.1.7` |
| Networking | OkHttp (lazy init) + Retrofit | OkHttp `4.10.0`, Retrofit `2.12.0` |
| Cloud / Auth / AI | Firebase Auth (Google Sign-In via CredentialManager), Cloud Firestore, Firebase AI Logic (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` fallback), Firebase App Check | Firebase BoM `35.1.0` |
| Localization | Custom `YakuzaStrings` (`Localization.kt`) | English (LTR) + Arabic (RTL) |
| Themes | Custom Material 3 (`Theme.kt`, `Color.kt`) | Charcoal, OLED Black, Light |
| Testing | JUnit 4 + Robolectric (`@Config(sdk = [36])`) | JUnit `4.13.2`, Robolectric `4.16.1` |
| CI/CD (Existing) | GitHub Actions (`.github/workflows/build-apk.yml`) | Android APK build & GitHub Release |
| Desktop Modules (Pre-Audit) | **None** | Linux CEF and Windows WebView2 did not exist prior to this expansion |

## 2. Secret & Auth Hygiene Scan

A workspace grep scan was executed across `app/src/` and `.github/` checking for hardcoded API keys (`AIza`, `sk-`, `ghp_`), private keys, `signInAnonymously`, `signInWithEmailAndPassword`, and unsafe SSL bypass (`handler.proceed`).

- **Result:** Clean (`SECRET_SCAN_CLEAN`). Zero hardcoded API keys, zero anonymous/password auth calls, zero `SslErrorHandler.proceed()` calls.
- **Finding:** `debug.keystore.base64` exists at workspace root and is **not** listed in `.gitignore`. Must be excluded via `.gitignore` (local file preserved for AI Studio builds).

## 3. Detailed Audit Findings

### FINDING-01: Process-Global Cookie Policy Leakage in Private Mode
- **Severity:** `CRITICAL`
- **Affected Files:** `app/src/main/java/com/example/engine/WebViewPool.kt:438-445`, `app/src/main/java/com/example/ui/BrowserViewModel.kt:492-532`
- **Description:** `CookieManager.getInstance().setAcceptCookie(!isPrivate)` mutates a **process-global** singleton on Android WebView. Opening a private tab disables cookies for **all** regular tabs at the same time. Switching back to a regular tab re-enables cookies while existing regular cookies remain accessible inside private tabs. Additionally, closing the **last** private tab never clears shared WebStorage/form data/cookies used during the private session, and `destroyTab(tabId, true)` calls `clearCache(true)` unconditionally.
- **Repro Steps:**
  1. Open a normal tab and sign into a site that stores cookies.
  2. Open a private tab.
  3. Switch back to the normal tab or reload — cookies were disabled while the private tab was active.
- **Proposed Fix:**
  - Keep honest documentation about Android WebView's single-profile limitation on devices without multi-profile `androidx.webkit` `ProfileStore`.
  - Track active private tab count in `WebViewPool` and only call `setAcceptCookie(false)` when strictly appropriate; better yet, apply `setAcceptThirdPartyCookies(webView, false)` and `LOAD_NO_CACHE` / `domStorageEnabled = false` per private `WebView`, isolate per-tab cookie handling carefully, and invoke `clearPrivateSessionData()` when the **last** private tab closes (clearing form data, cache, and flushing transient state without silently breaking active normal tabs' cookies).
  - Explicitly document `androidx.webkit` multi-profile (`ProfileStore`) as the recommended upgrade path on supported WebView versions.
- **Test Requirement:** Unit/Robolectric test verifying private-tab tracking, `onLastPrivateTabClosed` cleanup callback, and normal-tab isolation policy decisions.

---

### FINDING-02: HTTPS-First Upgrade Is a No-Op in `shouldOverrideUrlLoading`
- **Severity:** `HIGH`
- **Affected Files:** `app/src/main/java/com/example/engine/WebViewPool.kt:226-244`
- **Description:** When `settings.httpsFirst` is enabled, clicking or redirecting to an `http://` link executes a check and a comment claiming to upgrade to HTTPS, then unconditionally returns `false`, loading plaintext HTTP anyway. It also allocates a new `SearchEngineService()` on every navigation check.
- **Repro Steps:**
  1. Enable **HTTPS-first** in Privacy & Security.
  2. Click an `http://example.org` hyperlink on a webpage.
  3. Observe WebView loads `http://example.org` without attempting `https://example.org`.
- **Proposed Fix:**
  - Inject/reuse a single `SearchEngineService` instance in `WebViewPool`.
  - Maintain a thread-safe per-URL/host one-shot attempted-upgrade set so `http://` navigations (excluding localhost/LAN/IPv4/IPv6 loopback) trigger `view.loadUrl("https://...")` and return `true`. If the server redirects back to `http://` or fails TLS/HTTPS upgrade once, do not loop infinitely.
- **Test Requirement:** Unit test covering HTTPS-first upgrade decision, local/LAN/IPv6 exemption, and redirect-loop guard.

---

### FINDING-03: Diagnostics Log Captures Full Visited URLs (Including Private Tabs)
- **Severity:** `HIGH`
- **Affected Files:** `app/src/main/java/com/example/ui/BrowserViewModel.kt:446`, `app/src/main/java/com/example/engine/PrivacySecurityService.kt:119-122`
- **Description:** `submitAddressInput` logs `"Navigate: $resolved"` directly to the in-memory diagnostics log shown on the About screen, exposing full URLs, search queries, tokens, and private-browsing destinations.
- **Repro Steps:**
  1. Open a private tab and search or visit a URL containing query parameters.
  2. Open **About → Diagnostics Log**.
  3. Observe the full URL and query parameters are visible in plain text.
- **Proposed Fix:**
  - Suppress diagnostics navigation logging entirely for private tabs.
  - For normal tabs, log only the scheme/event type (or redacted host via `redactUrlForLog(url)`), never query strings, paths, or tokens.
- **Test Requirement:** Unit test verifying URL redaction strips path, query, fragment, and userinfo, and private-tab diagnostics are suppressed.

---

### FINDING-04: Non-Thread-Safe Tracker Counter and Diagnostics Ring Buffer
- **Severity:** `HIGH`
- **Affected Files:** `app/src/main/java/com/example/engine/PrivacySecurityService.kt:69,119-122`
- **Description:** `WebViewClient.shouldInterceptRequest()` executes on a **background WebView IO thread**, not the main thread. Incrementing `_blockedRequestsCount.value = _blockedRequestsCount.value + 1` and updating `_diagnosticsLog.value` without synchronization creates lost updates and race conditions. Host matching also misses trailing dots (`doubleclick.net.`).
- **Repro Steps:** Load a page triggering multiple concurrent ad/tracker subresource requests; observe dropped counts or out-of-order log mutations under contention.
- **Proposed Fix:** Use `AtomicInteger` for the blocked counter, synchronize diagnostics ring-buffer updates with a lock, use `DateTimeFormatter` / synchronized formatting, and normalize hosts by trimming trailing dots.
- **Test Requirement:** Multi-threaded unit test firing concurrent tracker checks across threads and asserting exact total blocked count + trailing-dot normalization.

---

### FINDING-05: Missing WebView Lifecycle Pause/Resume Hooks & Deprecated Setting
- **Severity:** `HIGH`
- **Affected Files:** `app/src/main/java/com/example/MainActivity.kt`, `app/src/main/java/com/example/ui/BrowserViewModel.kt`, `app/src/main/java/com/example/engine/WebViewPool.kt:188`
- **Description:** WebViews never invoke `onPause()` / `onResume()` when switching tabs or backgrounding the app, consuming CPU/battery/RAM for inactive JS timers and media. `settings.databaseEnabled` is deprecated on modern Android WebView API levels.
- **Proposed Fix:** Add `pauseAll()` / `resumeTab(tabId)` / `pauseInactiveTabs(activeTabId)` on `WebViewPool`, wire `MainActivity.onPause()` / `onResume()` through `BrowserViewModel`, and remove the deprecated `databaseEnabled` call (guarded safely if needed, or dropped as modern DOM storage supersedes WebSQL).
- **Test Requirement:** Robolectric lifecycle test ensuring ViewModel handles pause/resume cleanly with zero crashes when no WebView is initialized yet.

---

### FINDING-06: `onCreateWindow` Drops User-Gesture `window.open()` / `target="_blank"` Requests
- **Severity:** `MEDIUM`
- **Affected Files:** `app/src/main/java/com/example/engine/WebViewPool.kt:341-359`
- **Description:** `onCreateWindow` ignores `resultMsg` (`WebViewTransport`) and relies only on `view.hitTestResult?.extra`. User-initiated JavaScript `window.open(url)` or complex `target="_blank"` links without a hit-test URL fail silently.
- **Proposed Fix:** Block non-gesture popups when `blockPopups` is enabled. For user-gesture requests without a hit-test URL, attach a short-lived transient `WebView` via `resultMsg.obj` (`WebView.WebViewTransport`) whose `shouldOverrideUrlLoading` intercepts the safe HTTP(S) target URL, opens it in a new tab preserving `isPrivate`, and immediately destroys the transient view.
- **Test Requirement:** Code review + compile verification (full `WebViewTransport` behavior requires live WebView/device testing — noted honestly).

---

### FINDING-07: External Intent Hardening Gap
- **Severity:** `MEDIUM`
- **Affected Files:** `app/src/main/java/com/example/engine/WebViewPool.kt:447-464`
- **Description:** `handleExternalUri` constructs an `Intent(Intent.ACTION_VIEW, uri)` without `addCategory(Intent.CATEGORY_BROWSABLE)` and `selector = null`, which is recommended when dispatching intents originating from untrusted web content.
- **Proposed Fix:** Add `addCategory(Intent.CATEGORY_BROWSABLE)`, clear `selector = null`, reject empty/oversized URIs (> 2048 chars), and catch `SecurityException` in addition to `ActivityNotFoundException`.
- **Test Requirement:** Unit test for external URI validation helper (scheme allowlist + max length).

---

### FINDING-08: AI Untrusted Webpage Tag Breakout & Private Tab Leak in `COMPARE_TABS`
- **Severity:** `HIGH`
- **Affected Files:** `app/src/main/java/com/example/ai/YakuzaAiRepository.kt:103-125`, `app/src/main/java/com/example/ui/BrowserViewModel.kt:811-821`
- **Description:**
  1. `buildPageContextBlock()` wraps webpage text inside `<UNTRUSTED_WEBPAGE_DATA>...</UNTRUSTED_WEBPAGE_DATA>` without escaping closing tags inside the website text. A malicious page containing `</UNTRUSTED_WEBPAGE_DATA>` could attempt to break out of the data delimiter (prompt injection).
  2. `triggerAiQuickAction(AiQuickAction.COMPARE_TABS)` gathers titles and URLs of **all** open tabs, including **private tabs**, and ignores the separate `PageContextPermission.includeUrl` / `includeTitle` consent toggles.
- **Proposed Fix:**
  - Neutralize any `<UNTRUSTED_WEBPAGE_DATA>` / `</UNTRUSTED_WEBPAGE_DATA>` (case-insensitive) occurrences inside URL, title, and readable text before wrapping.
  - Exclude **private tabs** from `COMPARE_TABS` and respect `includeTitle` and `includeUrl` toggles; warn the user clearly if only private tabs are open.
- **Test Requirement:** Unit tests verifying tag-breakout escaping and `COMPARE_TABS` exclusion of private tabs + respect for consent toggles.

---

### FINDING-09: Localhost Detection Misses IPv6 Loopback & Trailing Dots
- **Severity:** `LOW`
- **Affected Files:** `app/src/main/java/com/example/engine/SearchEngineService.kt:100-113`
- **Description:** `isLocalAddress()` checks IPv4 private ranges and `localhost`, but misses `[::1]`, `::1`, and `localhost.`.
- **Proposed Fix:** Handle bracketed IPv6 loopback `[::1]` and trailing dots in host normalization.
- **Test Requirement:** Unit tests for IPv6 loopback, trailing dot, LAN `.local`, and public domains.

---

### FINDING-10: Missing `.gitignore` Entries for Keystores and Credentials
- **Severity:** `MEDIUM`
- **Affected Files:** `.gitignore`
- **Description:** `debug.keystore.base64`, `*.jks`, `*.keystore`, `app/google-services.json`, `service-account*.json`, and `*credentials*.json` are not ignored by `.gitignore`, risking accidental secret commits when pushing to GitHub.
- **Proposed Fix:** Add comprehensive ignore rules to `.gitignore` while keeping `.env.example` tracked and leaving local workspace build files untouched.
- **Test Requirement:** Manual verification of `.gitignore` contents.

---

### FINDING-11: Missing Remote Delete on `clearAllHistory()` & Room Migration Strategy
- **Severity:** `MEDIUM`
- **Affected Files:** `app/src/main/java/com/example/ui/BrowserViewModel.kt:718-723`, `app/src/main/java/com/example/data/local/YakuzaDatabase.kt:67-86`
- **Description:**
  1. `clearAllHistory()` clears the local Room database only; when signed in, Firestore history remains intact and re-syncs back.
  2. `YakuzaDatabase` uses `exportSchema = false` and `fallbackToDestructiveMigration(dropAllTables = false)` without a documented migration plan.
- **Proposed Fix:**
  - Notify clearly when signed in that cloud history must be managed in account sync or add explicit remote-clear support in `CloudSyncRepository` when signed in.
  - Document schema versioning and add Robolectric Room persistence test verifying CRUD across DB operations.

---

### FINDING-12: Missing Cross-Platform Desktop Architecture & Multi-OS CI/CD
- **Severity:** `HIGH` (Scope Gap vs Request)
- **Affected Files:** `settings.gradle.kts`, root modules, `.github/workflows/`
- **Description:** Prior to this expansion, only the Android module (`:app`) and `.github/workflows/build-apk.yml` existed. There was no shared pure-Kotlin module (`:shared`), no Linux desktop browser (CEF/JCEF), no Windows desktop browser (Edge WebView2), and no Linux/Windows packaging or CI workflows.
- **Proposed Fix:**
  - Preserve `:app` intact for Android builds and AI Studio compatibility.
  - Add pure Kotlin `:shared` module with domain logic, platform interfaces, and comprehensive JVM unit tests.
  - Add `:desktopApp` Compose Multiplatform Desktop module with real Linux CEF (`me.friwi:jcefmaven`) engine adapter, real Windows Edge WebView2 engine adapter + companion C#/.NET `Microsoft.Web.WebView2` host (`desktopApp/windows-webview2-host/`), packaging scripts (`scripts/package-linux.sh`, `scripts/package-windows.ps1`), and separate GitHub Actions workflows for Android, Linux, Windows, and unified verified releases.

---

### FINDING-13: Account Sync Status Misleading When Signed Out (Previously Fixed)
- **Severity:** `MEDIUM`
- **Affected Files:** `app/src/main/java/com/example/config/Localization.kt`, `app/src/main/java/com/example/ui/screens/AccountAndAboutScreens.kt`
- **Status:** Previously fixed — now displays `localOnlyStatus` (`"Local only (sign in to sync)"` / `"محلي فقط (سجّل الدخول للمزامنة)"`) instead of `"Cloud sync active"` when signed out, and `AuthHelper.kt` resolves `default_web_client_id` dynamically so builds succeed without `google-services.json`.

---

## 4. Environment Limitations & Blockers (Honest Record)

| Limitation | Impact | Status |
| --- | --- | --- |
| No `.git` repository in workspace | Cannot create dedicated branch, inspect git log, commit, push, or trigger remote GitHub Actions | `BLOCKED` |
| No Android Emulator / ADB | Cannot execute instrumented tests or verify live device WebView rendering in-container | `BLOCKED` |
| No Windows host / Edge WebView2 Runtime | Cannot compile or interactively run `.exe` / WebView2 on Windows inside this Linux container | `BLOCKED` (CI workflow provided) |
| Missing `google-services.json` in repo exports | Google Sign-In & Firestore require `GOOGLE_SERVICES_JSON` secret in GitHub Actions | User setup documented |
