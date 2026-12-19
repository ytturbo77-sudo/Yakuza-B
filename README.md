# Yakuza B — Cross-Platform Privacy Browser

Yakuza B is a privacy-focused browser built in Kotlin with Jetpack Compose / Compose Multiplatform, supporting **English (LTR)** and **Arabic (RTL)** with Charcoal, OLED Black, and Light themes.

## Platforms & Engines

| Platform | Module | Browser Engine | Packaging |
| --- | --- | --- | --- |
| **Android** | `:app` | Android System `WebView` | APK (`.apk`) |
| **Linux x64** | `:desktopApp` | Chromium Embedded Framework (`me.friwi:jcefmaven:152.0.6`) | `.deb`, `AppImage` |
| **Windows x64** | `:desktopApp` + `desktopApp/windows-webview2-host` | Microsoft Edge WebView2 Runtime | `Setup.exe`, Portable `.zip` |
| **Shared Logic** | `:shared` | Pure Kotlin/JVM (zero Android deps) | Library module |

## Key Features
- Multi-tab browsing with private tab session isolation and closed-tab recovery (excluding private tabs)
- HTTPS-first navigation with per-origin redirect-loop guard and IPv6/LAN exemptions
- On-device ad/tracker host blocker with thread-safe counting and private-tab diagnostics suppression
- Strict TLS/SSL certificate blocking (invalid certificates are never automatically bypassed)
- Popup blocking with user-gesture `target="_blank"` handling on Android
- Bookmarks, history, downloads (canonical path confinement + filename sanitization), and site permissions
- Built-in Yakuza AI assistant on Android with separate consent toggles, prompt-injection delimiter escaping, and private-tab exclusion
- Optional Google Sign-In + Firestore cloud sync on Android (gracefully local-only when `google-services.json` is absent)

## Documentation
- [Project Audit](docs/PROJECT_AUDIT.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Security](docs/SECURITY.md)
- [Testing](docs/TESTING.md)
- [Android Build](docs/ANDROID_BUILD.md)
- [Linux Build](docs/LINUX_BUILD.md)
- [Windows Build](docs/WINDOWS_BUILD.md)
- [Releases & Checksums](docs/RELEASES.md)
- [Implementation Report](docs/IMPLEMENTATION_REPORT.md)

## Quick Build & Test
```bash
# Shared pure-Kotlin tests
./gradlew :shared:test --no-daemon

# Android unit + Robolectric tests + APK
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon

# Desktop compilation (Linux/Windows host)
./gradlew :desktopApp:compileKotlin --no-daemon
```
