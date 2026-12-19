# Yakuza B — Releases & Checksums

## Automated Workflows (`.github/workflows/`)
- **`build-apk.yml`**: Runs `:shared:test :app:testDebugUnitTest`, builds Debug APK (`YakuzaB-${VERSION}-android.apk`), generates `SHA256SUMS.txt`, uploads artifact, publishes release (optional `GOOGLE_SERVICES_JSON` secret).
- **`build-linux.yml`**: Runs `:shared:test :desktopApp:compileKotlin`, packages `YakuzaB-${VERSION}-Linux-x64.deb` & `YakuzaB-${VERSION}-Linux-x64.AppImage`, generates `SHA256SUMS-linux.txt`, uploads artifacts.
- **`build-windows.yml`**: Runs `:shared:test :desktopApp:compileKotlin`, publishes `YakuzaB.WebView2Host`, packages `YakuzaB-${VERSION}-Windows-x64-Portable.zip` & `YakuzaB-${VERSION}-Windows-x64-Setup.exe`, generates `SHA256SUMS-windows.txt`, uploads artifacts.
- **`release.yml`**: Triggered on `v*` tags or manual dispatch; orchestrates Android, Linux, and Windows workflows and publishes consolidated `SHA256SUMS.txt`.

## Verify Downloads
```bash
# Linux / macOS
sha256sum -c SHA256SUMS.txt

# Windows (PowerShell)
Get-FileHash .\YakuzaB-1.0.0-Windows-x64-Setup.exe -Algorithm SHA256
```

## Required GitHub Repository Secrets
| Secret | Purpose | Required? |
| --- | --- | --- |
| `GOOGLE_SERVICES_JSON` | Enables Google Sign-In, Firestore cloud sync, and Firebase AI Logic in Android CI APK builds | Optional (APK builds cleanly in local-only mode without it) |

## Remote Status
Because this workspace has no `.git` directory, these workflows have **not** yet been pushed or executed on GitHub Actions (`BLOCKED` locally).
