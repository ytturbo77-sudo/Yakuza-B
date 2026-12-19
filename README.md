# Yakuza B — Android Web Browser

**Yakuza B** is a native Android web browser built with **Kotlin**, **Jetpack Compose**, **Android WebView**, **OkHttp**, **Room**, **DataStore**, **Firebase Auth (Google Sign-In via Credential Manager)**, **Cloud Firestore**, and **Firebase AI Logic**.

## Implemented Features

1. **Brand Identity & Bilingual UI (EN / AR)**
   - Dark Charcoal, OLED Black, and Light themes with Crimson Red accents and a custom Silver Metallic **Y** emblem & adaptive launcher icon.
   - Live English (**LTR**) and Arabic (**RTL**) layout switching with bundled local fonts (`Space Grotesk`, `Inter`, `JetBrains Mono`, `IBM Plex Sans Arabic`).

2. **Real Android WebView Engine (`WebViewPool`)**
   - Full HTML, CSS, JavaScript, HTTP/HTTPS, localhost, and LAN navigation.
   - Independent WebView instances per tab preserving back/forward history and navigation state.
   - Reload/stop, Find-in-page, Desktop-site User-Agent toggle, fullscreen video support, copy URL, share, and safe external URI handling (`mailto:`, `tel:`, `sms:`, `geo:`).

3. **Search Engine & Address Resolution (`SearchEngineService`)**
   - Supports **Google**, **DuckDuckGo**, **Bing**, and **Brave Search** with live search suggestions.
   - Classifies full URLs, domains, IPv4 addresses, `localhost` / `.local` LAN hosts, and search queries. Neutralizes dangerous `javascript:` / `file:` / `vbscript:` omnibox inputs.

4. **Tabs, Bookmarks, History & Downloads**
   - Normal and Private tab spaces with live counter, Close All, and recently closed tab restoration.
   - Bookmarks with search, folders, add/edit/delete, and homepage shortcut promotion.
   - History with search, individual delete, clear all, and optional private browsing exclusion.
   - Real **OkHttp** streaming `DownloadManagerService` with live byte progress, cancel, retry, and `FileProvider` open/share (no broad storage permissions required).

5. **Privacy & Security (`PrivacySecurityService`)**
   - Third-party cookies disabled by default, popup blocking, built-in ad/tracker host blocker with live counter, HTTPS-first mode.
   - Strict SSL certificate validation: always cancels invalid certificates and presents a warning dialog (never auto-bypasses).
   - Runtime Camera, Microphone, and Location permission prompts with saved per-site decisions.
   - Honest private browsing limitations notice (does not claim anonymity).

6. **Yakuza AI (`YakuzaAiRepository` & `YakuzaAiSheet`)**
   - Built-in assistant using **Firebase AI Logic** (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and automatic failover to `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`) protected by **Firebase App Check**.
   - Quick actions: Summarize, Explain, Translate, Extract Key Info, Compare Tabs, and Web Search.
   - Separate user-controlled context toggles for **URL**, **Title**, and **Readable Page Text**. Webpage text is wrapped in `<UNTRUSTED_WEBPAGE_DATA>` tags and treated strictly as passive data.
   - Clickable extracted source links.

7. **Accounts & Cloud Sync (`CloudSyncRepository` & `AuthHelper`)**
   - Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` interactive + `GetGoogleIdOption` silent).
   - Real-time Cloud Firestore synchronization for **Bookmarks**, **History**, **Shortcuts**, and **Browser Settings** under `/users/{userId}/...` with zero-trust rules tested in `firestore.test.js`.
   - Email/Password and Microsoft providers are honestly marked as requiring manual configuration in the Firebase Console.

## Known Limitations
- **Email/Password & Microsoft Sign-In** are not provisioned automatically in this environment; only Google Sign-In is active out of the box.
- **Private Browsing** isolates session history, cookies, and cache locally on device but does not mask IP addresses or ISP traffic (no built-in VPN/Tor).
- **WebView** renders sites using the system Android System WebView engine; some advanced Chromium extensions are not supported.
- **Release Builds** require a configured `recaptcha_site_key` (already generated in `firebase_applet_config.xml`) for App Check.

## Project Verification Commands
```bash
# Run JVM unit tests
./gradlew :app:testDebugUnitTest

# Compile debug Kotlin & APK
./gradlew :app:compileDebugKotlin
./gradlew :app:assembleDebug

# Run Firestore security rules tests against local emulator
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## Direct Download (Android APK via GitHub Releases)
After pushing this repository to GitHub, `.github/workflows/build-apk.yml` automatically builds **Yakuza B**, generates `SHA256SUMS.txt`, and publishes a **GitHub Release** with a direct download table:
1. Open your repository on GitHub (app or web).
2. Tap **Releases** → **Latest** (e.g., `Yakuza B 1.0`).
3. Tap `YakuzaB-1.0-android.apk` in the download table to download and install directly on Android.
4. *(Optional)* Verify file integrity with `SHA256SUMS.txt`.

> Note: Pushing to `main`/`master` updates the `latest` release automatically; pushing a `v*` tag (such as `v1.0.1`) creates a versioned release. You can also trigger it manually from **Actions** → **Build & Release Yakuza B APK** → **Run workflow**.
