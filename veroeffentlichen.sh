#!/bin/bash
# Baut eine Version und veroeffentlicht sie als GitHub-Release.
#
#   ./veroeffentlichen.sh            Version aus der Datei VERSION veroeffentlichen
#   ./veroeffentlichen.sh 4.3.0      vorher Version ueberall auf 4.3.0 setzen und einchecken
#   --probe                          nur pruefen und bauen, nichts hochladen und nichts einchecken
#   --ja                             nicht nachfragen
#
# Vorher in CHANGELOG.md den Abschnitt "## <Version>" schreiben, Punkte als "- Deutsch / English".
# Braucht dasselbe wie release.sh, dazu gh (angemeldet) und den Signaturschluessel in ~/.wandpanel.
set -euo pipefail
cd "$(dirname "$0")"
export PATH="/opt/homebrew/bin:$PATH"
REPO=PfisterDaniel/home-assistant-panel
VERSIONEN=(VERSION custom_components/wandpanel/manifest.json custom_components/wandpanel/const.py)

schritt() { printf '\n\033[1m== %s\033[0m\n' "$*"; }
ende() { printf '\nAbgebrochen: %s\n' "$*" >&2; exit 1; }
push() { git -c credential.helper= -c credential.helper='!gh auth git-credential' "$@"; }

NEU=""; PROBE_LAUF=""; JA=""
for a in "$@"; do
  case "$a" in
    --probe) PROBE_LAUF=1 ;;
    --ja) JA=1 ;;
    [0-9]*.[0-9]*.[0-9]*) NEU=$a ;;
    *) sed -n '2,11p' "$0"; exit 1 ;;
  esac
done
ALT=$(cat VERSION); V=${NEU:-$ALT}; TAG="v$V"
[[ $V =~ ^[0-9]+\.[0-9]{1,2}\.[0-9]{1,2}$ ]] || ende "$V ist keine gueltige Version"

schritt "Voraussetzungen fuer $V"
command -v gh >/dev/null || ende "gh fehlt (brew install gh)"
gh auth status >/dev/null 2>&1 || ende "gh ist nicht angemeldet (gh auth login)"
[ -f "$HOME/.wandpanel/signatur.properties" ] || ende "Signaturschluessel fehlt in ~/.wandpanel"
[ "$(git branch --show-current)" = main ] || ende "Bitte auf dem Zweig main arbeiten"
push fetch -q origin main
[ -z "$(git log --oneline HEAD..origin/main)" ] || ende "Auf GitHub gibt es neuere Aenderungen, bitte zuerst git pull"
OFFEN=$(git status --porcelain | grep -vE '^.. CHANGELOG\.md$' || true)
[ -z "$OFFEN" ] || ende "Es gibt nicht eingecheckte Aenderungen:
$OFFEN"
[ -n "$NEU" ] || git diff --quiet HEAD -- CHANGELOG.md || ende "CHANGELOG.md ist nicht eingecheckt"
STAND=$(gh release view "$TAG" --repo "$REPO" --json isDraft --jq .isDraft 2>/dev/null || true)
[ "$STAND" != false ] || ende "$TAG ist schon veroeffentlicht"
[ -z "$(push ls-remote --tags origin "refs/tags/$TAG")" ] || ende "Den Tag $TAG gibt es auf GitHub schon"
if [ -z "${JAVA_HOME:-}" ]; then JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null) || ende "JDK 21 fehlt"; fi
export JAVA_HOME
if [ -z "${PYTHON:-}" ]; then
  PYTHON="$PWD/.venv/bin/python"
  "$PYTHON" -c 'import PIL' 2>/dev/null || { python3 -m venv .venv && .venv/bin/pip install -q pillow; }
fi
export PYTHON
NOTIZ=$(mktemp); trap 'rm -f "$NOTIZ"' EXIT
"$PYTHON" - "$V" > "$NOTIZ" <<'P' || ende "CHANGELOG.md hat keinen Abschnitt ## $V mit Inhalt"
import re, sys
v = sys.argv[1]
m = re.search(rf"^## {re.escape(v)}\n(.*?)(?=^## |\Z)", open("CHANGELOG.md", encoding="utf-8").read(), re.S | re.M)
zeilen = [z for z in m[1].splitlines() if z.strip()] if m else []
if not zeilen:
    sys.exit(1)
hinweise = [z for z in zeilen if not z.startswith("- ")]  # abwechselnd Deutsch und Englisch
de, en = hinweise[::2], hinweise[1::2]
punkte = {"de": [], "en": []}
for z in zeilen:
    if z.startswith("- "):
        a, _, b = z[2:].partition(" / ")
        punkte["de"].append(f"- {a}")
        punkte["en"].append(f"- {b[:1].upper()}{b[1:]}" if b else f"- {a}")
hand = "https://github.com/PfisterDaniel/home-assistant-panel/blob/main/docs"
absatz = lambda x: "".join(f"{z}\n\n" for z in x)
liste = lambda x: "\n".join(x)
print(f"""Firmware für den Frameo GBZK-Y1000. / Firmware for the Frameo GBZK-Y1000.

## Deutsch

{absatz(de)}**Neu in {v}**
{liste(punkte["de"])}

**Installieren:** „Panel Karte“ für macOS oder Windows laden, eine Speicherkarte beschreiben und den Rahmen damit starten. Die App lädt die Firmware selbst. Alle Schritte stehen im [Handbuch]({hand}/de/handbuch.md).

## English

{absatz(en)}**New in {v}**
{liste(punkte["en"])}

**Install:** download "Panel Karte" for macOS or Windows, write a memory card and start the frame with it. The app downloads the firmware by itself. All steps are in the [manual]({hand}/en/manual.md).

| Datei / File | |
|---|---|
| `Panel-Karte-macOS.zip`, `Panel-Karte-Windows.exe` | Installationskarte erstellen / create the installation card |
| `Panel-Launcher.apk` | Launcher allein aktualisieren / update only the launcher |
| `panel-firmware.img.gz`, `panel-firmware.json` | Firmware, wird von „Panel Karte“ geladen / firmware, downloaded by "Panel Karte" |
| `SHA256SUMS` | Prüfsummen / checksums |""")
P
echo "in Ordnung"

if [ "$V" != "$ALT" ]; then
  schritt "Version $ALT auf $V setzen"
  # Im Probelauf und bei einem Fehler beim Bauen kommt der alte Stand zurueck
  trap 'git checkout -q -- "${VERSIONEN[@]}"; rm -f "$NOTIZ"' EXIT
  sed -i '' "s/$(printf %s "$ALT" | sed 's/\./\\./g')/$V/" "${VERSIONEN[@]}"
  git diff --stat -- "${VERSIONEN[@]}"
fi

schritt "Bauen und testen"
./release.sh
(cd out && shasum -a 256 -c --quiet SHA256SUMS)

schritt "Text zum Release"
cat "$NOTIZ"
if [ -n "$PROBE_LAUF" ]; then schritt "Probelauf fertig, nichts veroeffentlicht"; exit 0; fi
if [ -z "$JA" ]; then
  printf '\n%s auf GitHub veroeffentlichen? [j/N] ' "$TAG"; read -r x
  case "$x" in j|J|ja|Ja) ;; *) ende "nicht veroeffentlicht" ;; esac
fi

schritt "Quelltext hochladen"
if [ "$V" != "$ALT" ]; then
  git add CHANGELOG.md "${VERSIONEN[@]}"
  git commit -qm "Version $V"
  trap 'rm -f "$NOTIZ"' EXIT
fi
SHA=$(git rev-parse HEAD)
push push -q origin main

schritt "Pruefungen auf GitHub abwarten"
LAEUFE=""
for _ in 1 2 3 4 5 6 7 8 9 10; do
  LAEUFE=$(gh run list --repo "$REPO" --commit "$SHA" --json databaseId --jq '.[].databaseId')
  [ -n "$LAEUFE" ] && break; sleep 3
done
[ -n "$LAEUFE" ] || ende "Zu diesem Stand gibt es keine Pruefung auf GitHub"
for l in $LAEUFE; do
  gh run watch "$l" --repo "$REPO" --exit-status --interval 10 >/dev/null || ende "Pruefung fehlgeschlagen: https://github.com/$REPO/actions/runs/$l"
done
echo "gruen"

schritt "Release $TAG hochladen"
# Erst als Entwurf: Oeffentlich wird es nur mit allen Dateien
[ "$STAND" != true ] || gh release delete "$TAG" --repo "$REPO" --yes
gh release create "$TAG" out/* --repo "$REPO" --target "$SHA" --title "$V" --notes-file "$NOTIZ" --draft >/dev/null
gh release view "$TAG" --repo "$REPO" --json assets --jq '.assets[]|(.digest|ltrimstr("sha256:"))+"  "+.name' | grep -v ' SHA256SUMS$' | sort -k2 > "$NOTIZ.oben"
sort -k2 out/SHA256SUMS | diff - "$NOTIZ.oben" || { rm -f "$NOTIZ.oben"; ende "Hochgeladene Dateien stimmen nicht, das Release bleibt ein Entwurf"; }
rm -f "$NOTIZ.oben"
gh release edit "$TAG" --repo "$REPO" --draft=false --latest >/dev/null

schritt "Oeffentlichen Download pruefen"
[ "$(curl -fsSL --retry 5 --retry-delay 3 "https://github.com/$REPO/releases/latest/download/panel-firmware.json" | "$PYTHON" -c 'import json,sys; print(json.load(sys.stdin)["version"])')" = "$V" ] || ende "Der oeffentliche Download zeigt noch nicht $V, bitte pruefen"
printf '\nFertig: https://github.com/%s/releases/tag/%s\n' "$REPO" "$TAG"
