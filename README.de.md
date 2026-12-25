# Home Assistant Panel

[English](README.md) | **Deutsch**

Macht aus dem digitalen Bilderrahmen **Frameo GBZK-Y1000** (10 Zoll, Android 8.1) ein Wandpanel für Home Assistant. Im Ruhezustand läuft eine Diashow mit deinen Fotos, beim Antippen erscheint dein Dashboard.

![Dashboard auf dem Rahmen](docs/bilder/dashboard-de.png)

| Diashow | Einstellungen am Rahmen |
|---|---|
| ![Diashow mit Uhr und Wetter](docs/bilder/diashow-de.jpg) | ![Einstellungen](docs/bilder/einstellungen-de.png) |
| **Verwaltung in Home Assistant** | **Installation per Speicherkarte** |
| ![Seite „Wandpanel“ in Home Assistant](docs/bilder/ha-rahmen-de.png) | ![Installation](docs/bilder/installation.png) |
| **Mehrere Panels je Rahmen** | **Fotos per Handy** |
| ![Panels auf Rahmen verteilen](docs/bilder/ha-panels-de.png) | ![QR-Code für Gäste am Rahmen](docs/bilder/gast-qr-de.png) |

## Was es kann

- **Dashboard ohne Ablenkung:** ohne Seitenleiste, Suche und Zugang zu anderen Bereichen, hell oder dunkel, je Rahmen einstellbar
- **Keine Zugangsdaten am Rahmen:** einmal mit einem Code koppeln, danach meldet er sich selbst an
- **Diashow:** Fotos und Videos aus Home Assistant, vom USB-Speicher oder vom Computer, mit Alben, Collagen, Uhr und Wetter
- **Fotos per Handy:** Familie und Freunde schicken Fotos über einen Link oder QR-Code auf den Rahmen, ohne App und ohne Konto
- **Schlafmodus:** Display nach Zeitplan aus, durch Berühren aufweckbar
- **Alles in Home Assistant steuerbar:** Einstellungen je Rahmen, Entitäten für Automationen, Messwerte wie CPU, RAM, Temperatur und WLAN-Signal
- **Alarmmeldungen:** bildschirmfüllend aus jeder Automation, weckt den Rahmen, mit Knopf zum Quittieren
- **Updates über WLAN:** Home Assistant bietet neue Launcher-Versionen als Update an
- **Mehrere Rahmen**, jeder mit eigenem Album und einem oder mehreren Panels, Wechsel durch Wischen
- **Installation per Speicherkarte:** Karte einstecken, einschalten, fertig

## Was sich am Rahmen ändert

> [!IMPORTANT]
> Nach der Installation verwaltest du den Rahmen **nur noch über Home Assistant oder direkt am Gerät**. Die Original-App auf dem Handy, das Senden von Fotos darüber, die Cloud und die Updates des Herstellers funktionieren mit diesem Rahmen nicht mehr.

- **Telemetrie zum Hersteller ist vollständig entfernt:** Die Frameo-App, der Updatedienst Adups FOTA und der Updatedienst von Rockchip sind samt ihren Rechten und Einträgen nicht mehr in der Firmware.
- **Bloatware ist entfernt:** Auch die Test-Apps aus dem Werk sind nicht mehr enthalten.
- **Kein Konto, keine Cloud:** Fotos und Einstellungen bleiben zwischen Rahmen und deinem Home Assistant.

## Getestetes Gerät und Haftungsausschluss

> [!CAUTION]
> Dieses Projekt wurde **ausschließlich mit dem Bilderrahmen Frameo GBZK-Y1000** (10 Zoll, Rockchip RK3326, Werksfirmware `RAM_S101_20251229`) entwickelt und getestet. Andere Modelle, auch andere Rahmen mit Frameo, werden nicht unterstützt.

- **Nutzung auf eigene Gefahr.** Für Schäden am Gerät, Datenverlust, Ausfälle oder Folgeschäden wird keine Haftung übernommen, soweit gesetzlich zulässig.
- **Keine Gewähr.** Software und Anleitungen werden ohne Zusage von Funktion, Fehlerfreiheit oder Eignung für einen bestimmten Zweck bereitgestellt. Es besteht kein Anspruch auf Support oder Updates.
- **Eingriff in das Gerät.** Die Installation ersetzt die Software des Herstellers. Dabei kann der Rahmen unbrauchbar werden, und Garantieansprüche gegenüber dem Hersteller können entfallen.
- **Vorher sichern.** Fotos und Einstellungen gehen verloren. Zurück zur Originalsoftware geht es nur mit einer eigenen [Sicherung](docs/de/entwicklung.md#sicherung-des-originals).
- **Kein offizielles Produkt.** Das Projekt steht in keiner Verbindung zu Frameo, dem Hersteller des Rahmens oder Home Assistant. Genannte Marken gehören ihren Inhabern.

## Schnellstart

1. **Integration installieren.** Unter „Einstellungen > Marketplace“ oben rechts „Aus Link hinzufügen“ (Add from link) wählen, `https://github.com/PfisterDaniel/home-assistant-panel` eintragen, „Home Assistant Panel“ installieren und Home Assistant neu starten. Vor Home Assistant 2026.11 geht das über HACS. Danach unter „Einstellungen > Geräte & Dienste“ die Integration „Home Assistant Panel“ hinzufügen.
2. **„Wandpanel“ in der Seitenleiste öffnen.** Nach der Installation steht dort der neue Eintrag „Wandpanel“. Auf dieser Seite koppelst du Rahmen, legst Panels an, lädst Bilder hoch und änderst die Einstellungen. Unter „Geräte & Dienste“ gibt es dafür keinen Knopf. Fehlt der Eintrag, die Seite im Browser neu laden.

   ![Seite „Wandpanel“ mit Kopplungscode](docs/bilder/ha-koppeln-de.png)

3. **Installationskarte erstellen.** Auf der Seite „Wandpanel“ das Programm „Panel Karte“ laden, oder direkt hier: [macOS](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest/download/Panel-Karte-macOS.zip), [Windows x64 und ARM](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest/download/Panel-Karte-Windows.exe). Das Programm lädt die neueste Firmware und beschreibt die Karte (ab 4 GB).
4. **Rahmen bespielen.** Karte in den ausgeschalteten Rahmen stecken und einschalten. Nach „Fertig“ die Karte entfernen.
5. **Koppeln.** In der Seitenleiste auf „Wandpanel“ klicken, oben rechts „Rahmen koppeln“ drücken und den Code im Einrichtungsassistenten des Rahmens eingeben.

> [!WARNING]
> Die Installation ersetzt die Software des Rahmens und löscht alle Daten darauf. Ein Zurück zur Originalsoftware gibt es nur mit einer vorher erstellten [Sicherung](docs/de/entwicklung.md#sicherung-des-originals).

## Dokumentation

- [Benutzerhandbuch](docs/de/handbuch.md): Installation, Bedienung, alle Einstellungen, Hilfe bei Problemen
- [Für Entwickler](docs/de/entwicklung.md): Aufbau, Bauen, Firmware, Releases
- [Änderungen](CHANGELOG.md)

## Unterstützte Geräte

| Gerät | Werksfirmware | Stand |
|---|---|---|
| Frameo GBZK-Y1000 (Rockchip RK3326, 1280 x 800, Modell `RAM`) | `RAM_S101_20251229`, Android 8.1 | läuft |

Die Karte prüft vor dem Schreiben, ob Hardware und Werksfirmware passen. Bei anderen Geräten zeigt sie „Anderes Gerät“ und schreibt nichts. Mit „Nur testen“ lässt sich das vorab gefahrlos prüfen.

## Aufbau des Repositorys

| Ordner | Inhalt |
|---|---|
| `custom_components/wandpanel` | Integration für Home Assistant |
| `app` | Launcher für den Rahmen (Kotlin) |
| `firmware` | Skripte für Sicherung, Firmware und Kartenabbild |
| `builder/macos`, `builder/windows` | Programm „Panel Karte“ |
| `docs` | Handbücher auf Deutsch und Englisch |

Rahmen, Integration und „Panel Karte“ gibt es auf Deutsch und Englisch.

Dieses Projekt gehört weder zu Home Assistant noch zu Frameo. Verwendete Fremdteile stehen in [THIRD_PARTY.md](THIRD_PARTY.md).

Lizenz: [MIT](LICENSE), © 2026 Daniel Lippert. Sie gilt für den Code in diesem Repository, nicht für die im Firmware-Abbild enthaltenen Teile von Android und des Herstellers.
