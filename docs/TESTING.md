# Yakuza B — Testing Report & Strategy

## Commands Verified Locally in This Container

### 1. Shared Pure-Kotlin Tests (`:shared:test`)
- Status: **`VERIFIED`** (passed in `./gradlew :shared:test :app:testDebugUnitTest :desktopApp:compileKotlin --no-daemon`)
- Covered scenarios (`shared/src/test/kotlin/com/yakuzab/shared/SharedBrowserLogicTest.kt`):
  - URL classification (home, HTTP/HTTPS, domain, localhost, IPv6 loopback `[::1]`, `.local`, IPv4, dangerous schemes `javascript:`, `data:`, `file:`)
  - Search engine template resolution & HTTPS-first behavior
  - HTTPS-first per-origin loop guard & local address exemption
  - URL redaction for diagnostics logs & external URI scheme/length validation
  - Thread-safe concurrent tracker counter (4 threads × 25/40 requests) & private-tab log suppression
  - Tab lifecycle isolation, closed-tab restore excluding private tabs, `closedLastPrivateTab` signal
  - AI prompt-injection delimiter tag escaping & `COMPARE_TABS` exclusion of private tabs + consent toggles
  - File storage adapter persistence across reload (tab/newline escaping) & download filename traversal sanitization
  - EN LTR / AR RTL layout direction mapping

### 2. Android Unit & Robolectric Tests (`:app:testDebugUnitTest`)
- Status: **`VERIFIED`** (`BUILD SUCCESSFUL`)
- Covered scenarios:
  - `YakuzaBrowserLogicTest.kt`: input classification, HTTPS-first resolution, tracker blocking, thread-safe counter (4×25 = 100), URL redaction, private-tab log suppression, external URI allowlist/length guard, IPv6 loopback + trailing dot, AI delimiter escaping, `COMPARE_TABS` private exclusion.
  - `ExampleRobolectricTest.kt` (`@Config(sdk = [36])`): context string resolution + Room in-memory persistence CRUD for `bookmarks`, `history`, `shortcuts`, `downloads`, and `site_permissions`.

### 3. Compilation Checks
- `:app:compileDebugKotlin`: **`VERIFIED`**
- `:desktopApp:compileKotlin` (Compose Multiplatform Desktop `1.13.0` + `me.friwi:jcefmaven:152.0.6`): **`VERIFIED`**

## Not Verified Locally (Blocked by Container Environment)
- Android instrumented tests / live WebView UI rendering / `WebViewTransport` popup test: **`BLOCKED`** (no Android Emulator or ADB in container).
- Linux `.deb` / `AppImage` runtime launch with live Chromium window: **`IMPLEMENTED, NOT VERIFIED`** (headless CI runner / no display server).
- Windows C#/.NET `YakuzaB.WebView2Host.csproj` build, `.exe` packaging, and Edge WebView2 runtime launch: **`BLOCKED`** locally (no Windows host / .NET SDK / WebView2 Runtime; wired in `.github/workflows/build-windows.yml`).
