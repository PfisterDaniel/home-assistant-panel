#!/bin/bash
# Baut "builder/macos/Panel Karte.app" fuer Apple Silicon und Intel. Braucht nur die Xcode Command Line Tools.
set -euo pipefail
cd "$(dirname "$0")"; ROOT="$(cd ../.. && pwd)"; APP="Panel Karte.app"; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
VERSION=$(cat "$ROOT/VERSION"); LOGO="$ROOT/firmware/boot/logo.png"
mkdir -p "$T/$APP/Contents/MacOS" "$T/$APP/Contents/Resources" "$T/i.iconset"
for a in arm64 x86_64; do swiftc -O -swift-version 5 -target $a-apple-macosx14.0 *.swift -o "$T/Karte-$a" & done
for j in $(jobs -p); do wait "$j"; done
lipo -create "$T/Karte-arm64" "$T/Karte-x86_64" -output "$T/$APP/Contents/MacOS/Karte"
for g in 16 32 128 256 512; do
  sips -z $g $g "$LOGO" --out "$T/i.iconset/icon_${g}x$g.png" >/dev/null
  sips -z $((g * 2)) $((g * 2)) "$LOGO" --out "$T/i.iconset/icon_${g}x$g@2x.png" >/dev/null
done
iconutil -c icns "$T/i.iconset" -o "$T/$APP/Contents/Resources/Karte.icns"
P="$T/$APP/Contents/Info.plist"; plutil -create xml1 "$P"
s() { plutil -insert "$1" -string "$2" "$P"; }
s CFBundleIdentifier de.lippert.wandpanel.karte; s CFBundleName "Panel Karte"; s CFBundleExecutable Karte; s CFBundleIconFile Karte
s CFBundlePackageType APPL; s CFBundleShortVersionString "$VERSION"; s CFBundleVersion "$VERSION"; s LSMinimumSystemVersion 14.0; s CFBundleDevelopmentRegion de
s NSRemovableVolumesUsageDescription "Die App beschreibt die ausgewählte Speicherkarte. / The app writes to the selected SD card."
plutil -insert NSHighResolutionCapable -bool true "$P"
codesign --force --sign - "$T/$APP" 2>/dev/null
rm -rf "$APP"; ditto "$T/$APP" "$APP"
echo "$PWD/$APP fertig"
