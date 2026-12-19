# Yakuza B — Android Build Guide

## Prerequisites
- JDK 21 (Temurin recommended)
- Android SDK `37` (`platforms;android-37.0`) and `build-tools;37.0.0` (or `36.0.0`)
- Gradle `9.3.1`

## Build & Test Commands
```bash
./gradlew :shared:test :app:testDebugUnitTest :app:compileDebugKotlin --no-daemon
./gradlew :app:assembleDebug --no-daemon
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Optional Firebase / Google Sign-In Configuration
- Builds succeed **without** `app/google-services.json` (the app runs cleanly in local-only mode with `"Local only (sign in to sync)"` status).
- To enable Google Sign-In, Firestore cloud sync, and Firebase AI Logic in GitHub Actions, add the raw contents of your `google-services.json` as the repository secret **`GOOGLE_SERVICES_JSON`**.
- Never commit `app/google-services.json`, `debug.keystore`, or `debug.keystore.base64` to git.

## Signing Keys
- Release signing reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables.
- Debug signing uses `debug.keystore` generated locally or decoded in CI.
