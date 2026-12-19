# Yakuza B — Cross-Platform Architecture

```text
Yakuza B/
├── app/                              # Android app (Jetpack Compose, Room, DataStore, Firebase, System WebView)
├── shared/                           # Pure Kotlin/JVM domain logic & platform contracts (zero Android deps)
│   └── src/main/kotlin/com/yakuzab/shared/
│       ├── model/                    # SharedBrowserModels.kt
│       ├── engine/                   # SharedUrlResolver, SharedPrivacyGuard, SharedTabManager, SharedAiContextBuilder
│       ├── platform/                 # BrowserEngineAdapter, SessionIsolationController, BrowserStorageAdapter, etc.
│       └── storage/                  # DesktopFileStorageAdapter (thread-safe TSV with canonical path confinement)
├── desktopApp/                       # Compose Multiplatform Desktop UI (Linux x64 & Windows x64)
│   ├── src/main/kotlin/com/yakuzab/desktop/
│   │   ├── Main.kt
│   │   ├── DesktopTheme.kt           # Charcoal, OLED, Light + EN LTR / AR RTL
│   │   ├── DesktopStrings.kt         # Bilingual EN/AR strings
│   │   ├── DesktopBrowserController.kt
│   │   ├── DesktopBrowserWindow.kt
│   │   ├── LinuxCefBrowserEngine.kt  # Real Chromium/CEF engine via me.friwi:jcefmaven:152.0.6
│   │   └── WindowsWebView2BrowserEngine.kt # Real Edge WebView2 IPC adapter + runtime detector
│   └── windows-webview2-host/        # Companion C#/.NET Microsoft.Web.WebView2 WinForms host
├── scripts/
│   ├── package-linux.sh              # .deb + AppImage + SHA-256
│   └── package-windows.ps1           # WebView2 host + Portable ZIP + Setup.exe + SHA-256
└── .github/workflows/
    ├── build-apk.yml                 # Android test + APK + release
    ├── build-linux.yml               # Linux test + compile + .deb + AppImage
    ├── build-windows.yml             # Windows test + compile + WebView2 host + ZIP + Setup.exe
    └── release.yml                   # Unified verified multi-platform release
```

## Design Decision: Preserving `:app`
`:app` stays intact at the repository root (not renamed to `androidApp/`) so existing Android builds, AI Studio preview builds, signing configs, and `applicationId` (`com.aistudio.yakuzab.kvrxqm`) continue to work without regressions. `:shared` extracts reusable pure-Kotlin business logic and platform interfaces cleanly for desktop and future shared adoption.
