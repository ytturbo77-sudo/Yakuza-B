# Yakuza B — Linux Desktop Build Guide

## Engine
- **Chromium Embedded Framework (CEF / JCEF)** via `me.friwi:jcefmaven:152.0.6`.
- Normal browsing persists cache under `~/.local/share/yakuza-b/cef-cache`.
- Private tabs use a dedicated in-memory `CefRequestContext` (no disk cache path), disposed when the last private tab closes.
- Invalid TLS certificates are strictly blocked (`onCertificateError` cancels and returns `false`).

## Prerequisites (Debian / Ubuntu x64)
- JDK 21
- Gradle `9.3.1`
- System libraries & packaging tools:
```bash
sudo apt-get update
sudo apt-get install -y fakeroot binutils libgtk-3-0 libx11-xcb1 libnss3 libasound2t64
```

## Compile & Package
```bash
./gradlew :shared:test :desktopApp:compileKotlin --no-daemon
./scripts/package-linux.sh 1.0.0
```
Outputs in `release-assets/`:
- `YakuzaB-1.0.0-Linux-x64.deb`
- `YakuzaB-1.0.0-Linux-x64.AppImage`
- `SHA256SUMS-linux.txt`

## Install
```bash
# Debian/Ubuntu
sudo dpkg -i release-assets/YakuzaB-1.0.0-Linux-x64.deb

# AppImage
chmod +x release-assets/YakuzaB-1.0.0-Linux-x64.AppImage
./release-assets/YakuzaB-1.0.0-Linux-x64.AppImage
```
