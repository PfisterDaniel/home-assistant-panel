# Für Entwickler

[English](../en/development.md) | **Deutsch**

## Aufbau

- **`app`**: Launcher in Kotlin ohne weitere Bibliotheken, `minSdk` und `targetSdk` 27. Zeigt Diashow und Dashboard (WebView) und gleicht sich mit der Integration ab.
- **`custom_components/wandpanel`**: Integration mit eigener Seite (`frontend/panel.js`, ohne Build-Schritt), HTTP-Schnittstelle, Kopplung und Entitäten. Domäne und Paketname heißen aus Gründen der Verträglichkeit weiter `wandpanel`.
- **`firmware`**: `sichern.sh` liest den Rahmen aus, `bauen.py` erzeugt `system.img` und `vendor.img`, `karte.py` daraus das startfähige Kartenabbild. Der Ablauf auf der Karte steht in `karte/init`.
- **`builder`**: „Panel Karte“ für macOS (SwiftUI) und Windows (WinForms, .NET Framework 4.8).

Alle Teile tragen die Version aus der Datei `VERSION`. In `manifest.json` und `const.py` muss dieselbe stehen, `release.sh` prüft das.

## Bauen

| Teil | Befehl | Braucht |
|---|---|---|
| Launcher | `./gradlew testDebugUnitTest assembleRelease` | JDK 21, Android SDK 36 |
| Panel Karte, macOS | `builder/macos/bauen.sh` | Xcode Command Line Tools |
| Panel Karte, Windows | `dotnet build builder/windows/PanelKarte.csproj -c Release` | .NET SDK 10, auch auf macOS und Linux |
| Test der Lade- und Schreiblogik | `PANEL_QUELLE=http://127.0.0.1:18998 dotnet run --project builder/windows/tests` | .NET SDK 10 |

Releases sind mit einem eigenen Schlüssel signiert, den nur der Herausgeber hat (`~/.wandpanel/signatur.properties` mit `datei`, `name` und `passwort`). Fehlt er, signiert Gradle mit dem Debug-Schlüssel des Rechners. Ein selbst gebauter Launcher lässt sich deshalb nicht über einen aus dem Release installieren.

## Sicherung des Originals

Vor der ersten Installation lohnt sich eine Sicherung aller Partitionen. Dafür am Rahmen USB-Debugging einschalten, ihn verbinden und ausführen:

```bash
firmware/sichern.sh
```

Das Ergebnis liegt unter `backup/<Datum>`, jede Partition ist doppelt gelesen und mit Prüfsumme versehen. Die Sicherung enthält auch persönliche Daten vom Rahmen, gib sie nicht weiter.

## Firmware bauen

Die Firmware entsteht aus der eigenen Sicherung. Entfernt werden die vorinstallierte Bilderrahmen-App und der Update-Dienst des Herstellers, dazu kommen der Launcher als Systemapp und das Startbild. Kernel, Treiber und Bootloader bleiben unverändert.

```bash
brew install e2fsprogs
python3 -m pip install pillow
./gradlew assembleRelease
firmware/bauen.py
firmware/karte.py installieren
```

Verwendet wird die neueste Sicherung unter `backup/` oder der Ordner in `PANEL_BACKUP`. Das Abbild `firmware/out/panel-firmware.img` lässt sich in „Panel Karte“ als eigene Datei wählen.

## Kartenabbild

Der Bootloader des RK3326 startet von der Karte, wenn in Sektor 64 seine Kennung steht. Danach läuft `karte/init` mit BusyBox:

1. Hardware, Partitionsgrößen und Prüfsummen von Kernel, Boot-Image und Gerätebaum vergleichen, sonst „Anderes Gerät“
2. Prüfsummen der Dateien auf der Karte vergleichen
3. Im Modus `installieren` System, Vendor und Startbild schreiben, Nutzerdaten löschen und alles zurücklesen
4. Ergebnis anzeigen und `protokoll.txt` auf die Karte schreiben

`panel-firmware.json` beschreibt das Abbild: `version`, `bytes`, `sha256`, `modusOffset` (Stelle, an der „Panel Karte“ den Modus einträgt) und `gzBytes`.

## Release erstellen

1. Version in `VERSION`, `manifest.json` und `const.py` erhöhen, `CHANGELOG.md` ergänzen.
2. `./release.sh` ausführen, die Dateien liegen danach in `out/`.
3. Auf GitHub ein Release mit dem Tag `v<Version>` anlegen und **alle** Dateien aus `out/` anhängen.

„Panel Karte“ und die Download-Knöpfe verwenden immer das neueste Release. Fehlt dort eine Datei, schlägt der Download fehl.
