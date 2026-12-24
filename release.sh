#!/bin/bash
# Baut alle Dateien fuer ein GitHub-Release nach out/. Aufruf: ./release.sh [--ohne-firmware]
# Braucht macOS mit Command Line Tools, JDK 21, Android SDK, .NET SDK, e2fsprogs und Python mit Pillow (PYTHON=...).
# Die Firmware entsteht aus der eigenen Sicherung unter backup/ (firmware/sichern.sh).
set -euo pipefail
cd "$(dirname "$0")"
V=$(cat VERSION); PY=${PYTHON:-python3}; OUT=out; rm -rf "$OUT"; mkdir -p "$OUT"
grep -q "\"version\": \"$V\"" custom_components/wandpanel/manifest.json || { echo "manifest.json hat nicht die Version $V"; exit 1; }
grep -q "VERSION = \"$V\"" custom_components/wandpanel/const.py || { echo "const.py hat nicht die Version $V"; exit 1; }
if grep -rq "GITHUB_""OWNER" builder custom_components docs README*.md --include='*.swift' --include='*.cs' --include='*.js' --include='*.json' --include='*.md'; then
  echo "Achtung: Der Name des GitHub-Kontos ist noch nicht eingesetzt."; [ -n "${PROBE:-}" ] || exit 1
fi

./gradlew testDebugUnitTest assembleRelease --console=plain -q
cp app/build/outputs/apk/release/app-release.apk "$OUT/Panel-Launcher.apk"
# Mit einem anderen Schluessel koennten sich installierte Rahmen nicht mehr aktualisieren
SIGNER=$(ls -d "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/apksigner | tail -1)
"$SIGNER" verify --print-certs "$OUT/Panel-Launcher.apk" | grep -q 69d96780484b7ae5d0979f0c37d90489a369e7a642de0d7a9b5ee2bac8bc614f ||
  { echo "Launcher ist nicht mit dem Schluessel fuer Veroeffentlichungen signiert (~/.wandpanel)"; [ -n "${PROBE:-}" ] || exit 1; }

builder/macos/bauen.sh
ditto -c -k --norsrc --keepParent "builder/macos/Panel Karte.app" "$OUT/Panel-Karte-macOS.zip"

dotnet build builder/windows/PanelKarte.csproj -c Release --nologo -v q
cp builder/windows/bin/Release/net48/Panel-Karte-Windows.exe "$OUT/"

if [ "${1:-}" != --ohne-firmware ]; then
  "$PY" firmware/bauen.py
  "$PY" firmware/karte.py installieren
  "$PY" - "$OUT" <<'P'
import gzip, json, pathlib, shutil, sys
quelle, out = pathlib.Path("firmware/out/panel-firmware.img"), pathlib.Path(sys.argv[1])
gz = out / "panel-firmware.img.gz"
with open(quelle, "rb") as a, open(gz, "wb") as roh, gzip.GzipFile("", "wb", 6, roh, 0) as b:
    shutil.copyfileobj(a, b, 4 << 20)
angaben = json.loads(quelle.with_suffix(".json").read_text()) | {"gzBytes": gz.stat().st_size}
assert angaben["gzBytes"] < 2 << 30, "GitHub nimmt nur Dateien unter 2 GB an"
(out / "panel-firmware.json").write_text(json.dumps(angaben) + "\n")
P
fi
(cd "$OUT" && shasum -a 256 * > SHA256SUMS)
echo "Version $V fertig in $OUT:"; ls -l "$OUT" | awk 'NR>1 {print $5, $9}'
