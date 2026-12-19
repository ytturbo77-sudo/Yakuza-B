#!/usr/bin/env bash
set -euo pipefail

VERSION="${1:-1.0.0}"
OUT_DIR="release-assets"
mkdir -p "$OUT_DIR"

echo "==> Running shared module tests..."
./gradlew :shared:test --no-daemon

echo "==> Building Linux desktop packages (.deb and AppImage)..."
./gradlew :desktopApp:packageDeb :desktopApp:packageAppImage --no-daemon

DEB_SRC=$(find desktopApp/build/compose/binaries -type f -name "*.deb" | head -n 1 || true)
APPIMAGE_SRC=$(find desktopApp/build/compose/binaries -type f -name "*.AppImage" | head -n 1 || true)

if [ -n "$DEB_SRC" ]; then
  cp "$DEB_SRC" "$OUT_DIR/YakuzaB-${VERSION}-Linux-x64.deb"
  echo "Packaged: $OUT_DIR/YakuzaB-${VERSION}-Linux-x64.deb"
else
  echo "WARNING: No .deb produced."
fi

if [ -n "$APPIMAGE_SRC" ]; then
  cp "$APPIMAGE_SRC" "$OUT_DIR/YakuzaB-${VERSION}-Linux-x64.AppImage"
  chmod +x "$OUT_DIR/YakuzaB-${VERSION}-Linux-x64.AppImage"
  echo "Packaged: $OUT_DIR/YakuzaB-${VERSION}-Linux-x64.AppImage"
else
  echo "WARNING: No .AppImage produced."
fi

(cd "$OUT_DIR" && sha256sum YakuzaB-* > SHA256SUMS-linux.txt 2>/dev/null || true)
echo "==> Linux packaging complete."
