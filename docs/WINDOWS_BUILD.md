# Yakuza B — Windows Desktop Build Guide

## Engine
- **Microsoft Edge WebView2 Runtime** via companion native host `desktopApp/windows-webview2-host/` (`Microsoft.Web.WebView2` `1.0.3124.44`, `.NET 8`).
- Communicates with the Compose Desktop UI over stdio JSON-lines IPC.
- Private tabs launch an isolated `CoreWebView2Environment` with `IsInPrivateModeEnabled = true` and a temporary user-data directory deleted when the last private tab closes.
- Invalid TLS certificates are canceled via `CoreWebView2ServerCertificateErrorAction.Cancel`.
- If the WebView2 Runtime or host executable is missing, Yakuza B reports it explicitly instead of simulating a browser.

## Prerequisites (Windows x64)
- JDK 21
- .NET 8 SDK
- Microsoft Edge WebView2 Evergreen Runtime (preinstalled on Windows 11; downloadable from Microsoft for older Windows 10 systems)
- WiX Toolset (required by `jpackage` for `.exe` installer generation)

## Build & Package (PowerShell)
```powershell
.\scripts\package-windows.ps1 -Version 1.0.0
```
Outputs in `release-assets/`:
- `YakuzaB-1.0.0-Windows-x64-Portable.zip`
- `YakuzaB-1.0.0-Windows-x64-Setup.exe`
- `SHA256SUMS-windows.txt`

## Local Verification Status
Building and running `.exe` / WebView2 requires a Windows host or GitHub Actions `windows-latest` runner (`IMPLEMENTED, NOT VERIFIED` in Linux container).
