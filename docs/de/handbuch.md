# Benutzerhandbuch

[English](../en/manual.md) | **Deutsch**

1. [Getestetes Gerät und Haftungsausschluss](#getestetes-gerät-und-haftungsausschluss)
1. [Was sich am Rahmen ändert](#was-sich-am-rahmen-ändert)
1. [Voraussetzungen](#voraussetzungen)
2. [Integration installieren](#integration-installieren)
3. [Installationskarte erstellen](#installationskarte-erstellen)
4. [Rahmen bespielen](#rahmen-bespielen)
5. [Rahmen einrichten und koppeln](#rahmen-einrichten-und-koppeln)
6. [Panels](#panels)
7. [Bilder und Alben](#bilder-und-alben)
8. [Bedienung am Rahmen](#bedienung-am-rahmen)
9. [Alle Einstellungen](#alle-einstellungen)
10. [Entitäten und Automationen](#entitäten-und-automationen)
11. [Aktualisieren](#aktualisieren)
12. [Sichern und Wiederherstellen](#sichern-und-wiederherstellen)
13. [Hilfe bei Problemen](#hilfe-bei-problemen)
14. [Zugriff und Datenhaltung](#zugriff-und-datenhaltung)

Die Sprache des Rahmens wählst du im ersten Schritt des Einrichtungsassistenten, Home Assistant zeigt die Integration in der Sprache des angemeldeten Benutzers. Die Installationskarte zeigt Deutsch und Englisch.

## Getestetes Gerät und Haftungsausschluss

> [!CAUTION]
> Dieses Projekt wurde **ausschließlich mit dem Bilderrahmen Frameo GBZK-Y1000** (10 Zoll, Rockchip RK3326, Werksfirmware `RAM_S101_20251229`) entwickelt und getestet. Andere Modelle, auch andere Rahmen mit Frameo, werden nicht unterstützt.

- **Nutzung auf eigene Gefahr.** Für Schäden am Gerät, Datenverlust, Ausfälle oder Folgeschäden wird keine Haftung übernommen, soweit gesetzlich zulässig.
- **Keine Gewähr.** Software und Anleitungen werden ohne Zusage von Funktion, Fehlerfreiheit oder Eignung für einen bestimmten Zweck bereitgestellt. Es besteht kein Anspruch auf Support oder Updates.
- **Eingriff in das Gerät.** Die Installation ersetzt die Software des Herstellers. Dabei kann der Rahmen unbrauchbar werden, und Garantieansprüche gegenüber dem Hersteller können entfallen.
- **Vorher sichern.** Fotos und Einstellungen gehen verloren. Zurück zur Originalsoftware geht es nur mit einer eigenen [Sicherung](entwicklung.md#sicherung-des-originals).
- **Kein offizielles Produkt.** Das Projekt steht in keiner Verbindung zu Frameo, dem Hersteller des Rahmens oder Home Assistant. Genannte Marken gehören ihren Inhabern.

## Was sich am Rahmen ändert

> [!IMPORTANT]
> Nach der Installation verwaltest du den Rahmen **nur noch über Home Assistant oder direkt am Gerät**. Zurück geht es nur mit einer vorher erstellten [Sicherung des Originals](entwicklung.md#sicherung-des-originals).

| Vorher | Nachher |
|---|---|
| Fotos über die Frameo-App auf dem Handy senden | Fotos in Home Assistant hochladen oder per USB auf den Rahmen kopieren |
| Einstellungen in der App oder am Rahmen | Einstellungen in Home Assistant oder am Rahmen |
| Konto und Cloud des Herstellers | Kein Konto, keine Cloud |
| Updates vom Hersteller | Updates aus diesem Projekt |

**Entfernt sind Telemetrie und Bloatware des Herstellers:** die Frameo-App mit ihrer Cloud-Anbindung, der Updatedienst Adups FOTA, der Updatedienst von Rockchip und die Test-Apps aus dem Werk, samt ihren Rechten und Systemeinträgen. Sie sind nicht nur abgeschaltet, sondern nicht mehr in der Firmware enthalten.

## Voraussetzungen

- Bilderrahmen Frameo GBZK-Y1000 (10 Zoll) mit der Werksfirmware `RAM_S101_20251229`
- Home Assistant ab 2026.3 im selben Netzwerk wie der Rahmen
- microSD-Karte ab 4 GB und ein Kartenleser
- Computer mit macOS ab 14 oder Windows 10/11

## Integration installieren

**Über den Marketplace** (ab Home Assistant 2026.11, ersetzt HACS)

1. Als Administrator „Einstellungen > Marketplace“ öffnen und oben rechts „Aus Link hinzufügen“ (Add from link) wählen.
2. `https://github.com/PfisterDaniel/home-assistant-panel` eintragen und hinzufügen. Ist noch kein GitHub-Konto verbunden, führt Home Assistant durch die Verbindung.
3. „Home Assistant Panel“ öffnen, installieren und Home Assistant neu starten.
4. „Einstellungen > Geräte & Dienste > Integration hinzufügen“ öffnen und „Home Assistant Panel“ wählen.

**Von Hand:** Den Ordner `custom_components/wandpanel` nach `<config>/custom_components/wandpanel` kopieren, neu starten und mit Schritt 4 weitermachen.

**Bis Home Assistant 2026.10:** In HACS oben rechts „Benutzerdefinierte Repositories“ wählen, die Adresse als Typ „Integration“ eintragen und „Home Assistant Panel“ herunterladen. Weiter mit Schritt 4.

Danach in der Seitenleiste auf „Wandpanel“ klicken. Dort koppelst du Rahmen, legst Panels an und lädst Bilder hoch, nicht unter „Geräte & Dienste“. Fehlt der Eintrag, die Seite im Browser neu laden.

## Installationskarte erstellen

1. In Home Assistant „Wandpanel“ öffnen und unter „Neuen Rahmen vorbereiten“ das Programm für deinen Computer laden.
2. Programm starten. Es ist nicht bei Apple oder Microsoft registriert, deshalb kommt beim ersten Start eine Rückfrage:
   - **macOS:** ZIP entpacken und „Panel Karte“ öffnen. Nach der Meldung „Systemeinstellungen > Datenschutz & Sicherheit“ öffnen und unten „Dennoch öffnen“ wählen.
   - **Windows:** Bei „Der Computer wurde durch Windows geschützt“ auf „Weitere Informationen“ und „Trotzdem ausführen“ klicken. Danach die Abfrage nach Administratorrechten bestätigen, ohne sie lässt sich keine Karte beschreiben.
3. Speicherkarte einstecken und in der Liste auswählen. Angeboten werden nur Wechselmedien von 3 bis 256 GB.
4. Verwendung wählen:
   - **Installieren:** Die Karte bespielt jeden passenden Rahmen beim Einschalten **ohne Rückfrage**.
   - **Nur testen:** Die Karte prüft nur, ob der Rahmen passt, und schreibt nichts.
5. „Karte beschreiben“ drücken und das Löschen der Karte bestätigen. macOS fragt danach nach deinem Passwort.

Beim ersten Mal lädt das Programm rund 700 MB, für die nächste Karte ist die Firmware schon da. Nach dem Schreiben wird die Karte vollständig zurückgelesen und ausgeworfen.

![Panel Karte](../bilder/panel-karte.png)

## Rahmen bespielen

> [!WARNING]
> Alle Fotos und Einstellungen auf dem Rahmen gehen dabei verloren. Während der Installation den Strom nicht trennen.

1. Rahmen ausschalten und das Netzteil ziehen. Ein Neustart genügt nicht, der Rahmen startet nur nach echtem Einschalten von der Karte.
2. Karte einstecken, Netzteil anschließen und einschalten.
3. Der Rahmen zeigt nacheinander „Der Rahmen wird geprüft“, „Karte wird geprüft“, „Home Assistant Panel wird installiert“ und „Installation wird geprüft“. Das dauert einige Minuten.
4. Bei „Fertig“ die Karte entfernen, der Rahmen startet dann neu. Der erste Start dauert länger.

| Installation läuft | Installation fertig |
|---|---|
| ![Installation läuft](../bilder/installation.png) | ![Installation fertig](../bilder/installation-fertig.png) |

| Anzeige | Bedeutung |
|---|---|
| Test bestanden | Testkarte: Rahmen und Karte passen, es wurde nichts geschrieben |
| Bereits installiert | Diese Version ist schon auf dem Rahmen |
| Karte nicht lesbar | Karte neu beschreiben, bei Wiederholung eine andere nehmen |
| Anderes Gerät | Hardware oder Werksfirmware passen nicht, es wurde nichts geschrieben |
| Installation fehlgeschlagen | Strom trennen und mit eingesteckter Karte erneut starten |

Bewahre eine Karte zum Installieren beschriftet auf: Sie bespielt jeden passenden Rahmen, in dem sie beim Einschalten steckt. Ein Rahmen mit derselben Version bleibt unverändert.

## Rahmen einrichten und koppeln

Nach der Installation startet der Einrichtungsassistent. Mit „Zurück“ kommst du jederzeit einen Schritt zurück.

**1. Sprache wählen.** „Sprache / Language“ antippen, um zwischen Deutsch und Englisch zu wechseln. Mit angeschlossenem USB-Speicher lässt sich hier auch eine Sicherung einspielen.

![Schritt 1: Willkommen](../bilder/einrichtung-1-de.png)

**2. WLAN verbinden.** WLAN ist schon eingeschaltet. Dein Netzwerk antippen und das Passwort eingeben. Die Eingabe ist verdeckt, mit dem Auge rechts im Feld blendest du sie ein und wieder aus.

![Schritt 2: WLAN](../bilder/einrichtung-2-de.png)

**3. Datum und Zeit prüfen.** Mit „Automatisch einstellen“ kommt die Uhrzeit aus dem Netzwerk. Zeitzone und Wochenbeginn bei Bedarf anpassen.

![Schritt 3: Datum und Zeit](../bilder/einrichtung-3-de.png)

**4. Namen vergeben.** Unter diesem Namen erscheint der Rahmen in Home Assistant.

![Schritt 4: Name und Ort](../bilder/einrichtung-4-de.png)

**5. Code in Home Assistant holen.** Dort in der Seitenleiste „Wandpanel“ öffnen und „Rahmen koppeln“ drücken. Der Code gilt 10 Minuten und für einen Rahmen.

![Kopplungscode in Home Assistant](../bilder/ha-koppeln-de.png)

**6. Koppeln.** Am Rahmen das gefundene Home Assistant antippen. Wird keines gefunden, die Adresse eingeben, zum Beispiel `http://192.168.1.10:8123`. Dann den Code eintragen und „Weiter“ drücken. Zugangsdaten sind nicht nötig.

![Schritt 5: Home Assistant](../bilder/einrichtung-5-de.png)

**7. Fertig.** Die Übersicht zeigt, was eingerichtet ist. „Fertig“ startet die Diashow.

![Schritt 6: Fertig](../bilder/einrichtung-6-de.png)

**8. Panel zuweisen.** Der Rahmen steht jetzt auf der Seite „Wandpanel“ und als Gerät in Home Assistant. Lege ein [Panel](#panels) an und tippe darunter den Rahmen an. Danach öffnet ein Tippen auf die Diashow das Dashboard.

![Rahmen auf der Seite „Wandpanel“](../bilder/ha-rahmen-de.png)

Den Assistenten kannst du später unter „Hilfe“ erneut starten, neu koppeln geht unter „Home Assistant“.

## Panels

![Dashboard auf dem Rahmen](../bilder/dashboard-de.png)

Ein Panel ist ein Dashboard nur für die Rahmen. Es erscheint nicht in der Seitenleiste und lässt sich am Rahmen nicht verlassen.

1. Auf der Seite „Wandpanel“ unter „Panels“ auf „Neues Panel“ drücken, leer oder als Kopie eines vorhandenen Dashboards.
2. Mit „Bearbeiten“ im gewohnten Editor von Home Assistant gestalten.
3. Darunter die Rahmen antippen, die es zeigen sollen. Ein Rahmen kann mehrere Panels haben.

![Panels auf mehrere Rahmen verteilen](../bilder/ha-panels-de.png)

**Mehrere Panels auf einem Rahmen:** Am Rahmen nach links oder rechts wischen, um das Panel zu wechseln. Name und Punkte am unteren Rand zeigen kurz, welches gerade zu sehen ist. Nach dem letzten kommt wieder das erste. Beim Antippen der Diashow erscheint immer das Startpanel, es lässt sich beim Rahmen unter „Panel“ oder über die Entität „Panel“ ändern. Wischen auf Schiebereglern, Karten von Orten, Diagrammen und seitlich rollenden Bereichen bedient diese und wechselt nicht. Voraussetzung ist die Einstellung „Nur das Dashboard zeigen“ am Rahmen, sie ist ab Werk an.

Öffnen lassen sich Panels nur auf den Rahmen und durch Administratoren. Andere Benutzer sehen sie nicht und bekommen ihren Inhalt nicht geliefert.

**Tipps für die Gestaltung:** Das Display hat 1280 x 800 Punkte im Querformat. Mehrere Ansichten erscheinen oben als Reiter. Der Rahmen hat 1 GB Arbeitsspeicher, deshalb sind wenige große Karten flüssiger als viele kleine.

**Schneller Modus:** Der Rahmen lädt nur die Karten seiner Panels und die Entitäten, die darin genannt sind oder zum selben Gerät gehören. Fehlt auf dem Rahmen etwas, das im Browser zu sehen ist, schalte den Modus beim Rahmen unter „Mein Bilderrahmen“ ab.

**Hell oder dunkel:** Vorgabe ist dunkel. Umstellen lässt es sich je Rahmen auf der Seite „Wandpanel“, am Rahmen unter „Home Assistant“ oder über die Entität „Darstellung des Dashboards“.

## Bilder und Alben

![Bilder auf der Seite „Wandpanel“](../bilder/ha-bilder-de.png)

- **Hochladen:** Auf der Seite „Wandpanel“ unter „Fotos“ Bilder in das Feld ziehen oder auswählen. Die Rahmen holen sie sich von selbst.
- **Bilder je Rahmen:** Über den Bildern den Rahmen antippen, dann siehst du nur seine Bilder. „Bilder auswählen“ legt alle auf einmal fest, die anderen Rahmen behalten ihre.
- **Rahmen je Bild:** Ab zwei Rahmen steht unter jedem Bild, wo es läuft. Antippen und einen, mehrere oder alle Rahmen ankreuzen. „Alle Rahmen, auch künftige“ gilt auch für Rahmen, die du später koppelst.
- **Anpassen:** Über das Stiftsymbol am Bild drehen, vergrößern und verschieben. Das Original bleibt unverändert.
- **Beschreibung:** Text zum Bild, auf Wunsch in der Diashow sichtbar.
- **Alben:** Ein Foto darf in mehreren Alben liegen. Welches Album ein Rahmen zeigt, steht in seinen Einstellungen unter „Diashow“. „Alle Fotos“ hebt die Auswahl auf.
### Fotos per Handy schicken

Familie und Freunde schicken Fotos über einen Link, ohne App und ohne Konto. Der Link kann nur Fotos senden: Er zeigt keine vorhandenen Bilder und gibt keinen Zugang zu Home Assistant.

1. Auf der Seite „Wandpanel“ unter „Einladungen“ auf „Neue Einladung“ tippen und Namen, Rahmen und auf Wunsch Album und Enddatum angeben.
2. Link kopieren und verschicken oder den QR-Code zeigen.
3. Der Empfänger öffnet den Link, wählt Fotos aus, schreibt auf Wunsch einen Gruß dazu und sendet. Kurz darauf sind sie auf dem Rahmen.

<img src="../bilder/handy-senden-de.png" alt="Seite zum Senden am Handy" width="280">

- **Freigabe:** Mit „Fotos erst nach meiner Freigabe zeigen“ warten neue Fotos unter „Fotos“ und „Zur Freigabe“, Home Assistant meldet sie dir.
- **Sperren:** Der Link gilt dann sofort nicht mehr, gesendete Fotos bleiben.
- **Gruß und Absender:** Sie erscheinen in der Diashow, wenn dort „Beschreibung“ eingeschaltet ist. Mit dem Schalter „Absender“ lässt sich „Von …“ je Rahmen ausblenden, der Gruß bleibt stehen.
- **Gäste vor Ort:** In der Diashow lange auf den Rahmen drücken und „Fotos vom Handy senden“ wählen, oder in den Einstellungen „Fotos verwalten“ und „Fotos vom Handy“. Der QR-Code gilt 15 Minuten und nur für diesen Rahmen. Dafür braucht der Rahmen den Launcher ab 4.3.0.

  ![QR-Code für Gäste am Rahmen](../bilder/gast-qr-de.png)

- **Von unterwegs:** Home Assistant muss aus dem Internet erreichbar sein, und unter Einstellungen, System, Netzwerk muss diese Adresse eingetragen sein. Sonst funktioniert der Link nur im eigenen WLAN. Ein vorgeschalteter Proxy muss `/api/wandpanel/share/` durchlassen.
- **Grenzen:** 40 MB je Foto, 200 Fotos je Einladung und Tag, 50 je QR-Code. Videos gehen nicht. Zu große Fotos verkleinert das Handy vor dem Senden.

Weitere Wege am Rahmen unter „Fotos verwalten“: vom Computer über USB, von USB-Stick oder Speicherkarte importieren oder direkt davon abspielen.

## Bedienung am Rahmen

![Diashow](../bilder/diashow-de.jpg)

| Geste | Wirkung |
|---|---|
| Diashow antippen | Dashboard öffnen |
| 2 Sekunden oben links halten | Einstellungen öffnen |
| Display im Schlafmodus berühren | Aufwecken |

Ohne Berührung kehrt der Rahmen nach einstellbarer Zeit zur Diashow zurück.

## Alle Einstellungen

![Einstellungen am Rahmen](../bilder/einstellungen-de.png)

Einstellungen mit **HA** lassen sich auch auf der Seite „Wandpanel“ ändern. Bei gleichzeitiger Änderung gilt der Wert aus Home Assistant.

| Bereich | Einstellungen |
|---|---|
| Mein Bilderrahmen | Name und Ort (HA), Wetterstandort, Temperatureinheit, Datum, Uhrzeit und Zeitzone, 24-Stunden-Format, Wochenbeginn, Ruhen, Neu starten, Ausschalten |
| Home Assistant | Verbindung, Koppeln, Adresse, nur das Dashboard zeigen, Darstellung hell oder dunkel (HA), Zurück zur Diashow (HA) |
| Fotos verwalten | Speicher, Meine Fotos, Alben, Fotos vom Handy, Übertragung vom Computer, Import und Export, Wiedergabe von externem Speicher |
| Anzeige | Helligkeit (HA), Schlafmodus nach Zeitplan (HA), Textgröße, Anzeigegröße |
| Diashow | Album, Anzeigedauer, Rahmen füllen, Gesichter im Bild halten, Hintergrund, Reihenfolge, Beschreibung, Absender, Uhr, Wetter, Collage, Videowiedergabe (alles HA) |
| WLAN | Ein und Aus, Details, Netzwerke |
| Benachrichtigungen | Hinweise am oberen Rand |
| Sichern und Wiederherstellen | Sicherung auf USB-Speicher, automatische Sicherung, Zurücksetzen |
| Hilfe | Kurzanleitung, Einrichtungsassistent |
| Über | Versionen, Netzwerk, ADB-Zugang, Android-Einstellungen |

## Entitäten und Automationen

| Typ | Bedeutung |
|---|---|
| `binary_sensor` | Verbunden, Alarm (an, solange eine Alarmmeldung auf dem Rahmen steht) |
| `notify` | Alarm senden |
| `update` | Launcher |
| `switch` | Schlafmodus nach Zeitplan, Rahmen füllen, Uhr, Wetter, Beschreibung, Absender, Collage, Gesichter im Bild halten |
| `time` | Schlafen ab, Aufwachen um (erster Zeitplan) |
| `number` | Sekunden pro Bild, Rückkehr zur Diashow, Helligkeit, Videolautstärke |
| `select` | Panel, Album, Darstellung des Dashboards, Hintergrund, Reihenfolge, Videowiedergabe |
| `sensor` | CPU-Auslastung, RAM-Auslastung, Temperatur, freier Speicher, WLAN-Signal |
| `text` | Dashboard-Adresse |

Beispiel: tagsüber hell, abends dunkel. Den Namen der Entität findest du beim Gerät unter „Einstellungen > Geräte & Dienste > Panel“.

```yaml
automation:
  - alias: Panel hell am Tag
    triggers:
      - trigger: sun
        event: sunrise
        id: light
      - trigger: sun
        event: sunset
        id: dark
    actions:
      - action: select.select_option
        target:
          entity_id: select.flur_darstellung_des_dashboards
        data:
          option: "{{ trigger.id }}"
```

### Alarmmeldungen

Ein Alarm füllt den ganzen Bildschirm, weckt den Rahmen aus dem Standby und bleibt stehen, bis ihn jemand am Rahmen quittiert oder Home Assistant ihn beendet. Danach geht der Rahmen zurück in den vorherigen Zustand.

- **Direkt senden:** beim Gerät die Entität „Alarm senden“ öffnen, Titel und Nachricht eingeben.
- **In Automationen:** die Aktion „Alarm an Rahmen senden“ (`wandpanel.send_alarm`). Zusätzlich wählbar sind Stufe (Alarm rot, Warnung orange, Hinweis blau), Symbol, Lautstärke und Dauer in Sekunden.
- **Beenden:** die Aktion „Alarm beenden“ (`wandpanel.end_alarm`).

Die Entität „Alarm“ zeigt im Attribut `ended_by`, ob der letzte Alarm am Rahmen quittiert wurde (`acknowledged`), abgelaufen ist (`timeout`) oder von Home Assistant beendet wurde (`home_assistant`).

```yaml
automation:
  - alias: Wasser im Keller
    triggers:
      - trigger: state
        entity_id: binary_sensor.keller_wasser
        to: "on"
    actions:
      - action: wandpanel.send_alarm
        target:
          entity_id: notify.flur_alarm_senden
        data:
          title: Wasser im Keller
          message: Der Sensor an der Waschmaschine meldet Feuchtigkeit.
          level: alarm
          icon: water
```

## Aktualisieren

- **Integration:** über den Marketplace (früher HACS), danach Home Assistant neu starten.
- **Rahmen, über WLAN:** Gibt es einen neuen Launcher, erscheint er in Home Assistant unter „Einstellungen“ als Update „Launcher“ des Rahmens. „Installieren“ drücken, nach wenigen Sekunden startet der Rahmen die neue Version. Fotos und Einstellungen bleiben. Geht ab Launcher 4.2.0.
- **Rahmen, per USB:** `Panel-Launcher.apk` aus dem [neuesten Release](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest) laden, Rahmen per USB verbinden und installieren:

  ```bash
  adb install -r -g Panel-Launcher.apk
  ```

- **Rahmen, vollständig:** neue Installationskarte erstellen. Das setzt den Rahmen zurück, sichere vorher seine Einstellungen.

## Sichern und Wiederherstellen

Unter „Sichern und Wiederherstellen“ schreibt der Rahmen seine Einstellungen und Fotos auf einen USB-Stick oder eine Speicherkarte, auf Wunsch einmal am Tag automatisch. Nach einer Neuinstallation spielst du sie dort wieder ein.

Bilder, Alben und Einstellungen aus Home Assistant sind in dessen Backup enthalten.

## Hilfe bei Problemen

| Problem | Lösung |
|---|---|
| Rahmen startet normal statt von der Karte | Netzteil ziehen, einige Sekunden warten und mit Karte wieder einschalten. Ein Neustart über das Menü genügt nicht. |
| Karte erscheint nicht in „Panel Karte“ | Karte neu einstecken, anderen Leser versuchen. Schreibschutzschalter am Adapter prüfen. |
| macOS: „erlaubt der App den Zugriff auf Wechselmedien nicht“ | „Systemeinstellungen > Datenschutz & Sicherheit > Dateien & Ordner“ für „Panel Karte“ einschalten |
| „Die Karte liefert andere Daten, als geschrieben wurden“ | Die Karte ist defekt, eine andere nehmen |
| Installation bricht ab oder die Anzeige bleibt stehen | Auf der Karte liegt danach `protokoll.txt`. Bitte einem Fehlerbericht beilegen. |
| Rahmen findet Home Assistant nicht | Beide müssen im selben Netzwerk sein. Sonst Adresse von Hand eingeben. |
| Dashboard lädt nicht | Läuft Home Assistant? Unter „Home Assistant“ die Verbindung prüfen, sonst neu koppeln |
| Karte im Dashboard bleibt leer | „Schneller Modus“ für diesen Rahmen abschalten |
| Entität „nicht verfügbar“ | Der Launcher auf dem Rahmen ist zu alt für diese Einstellung, siehe [Aktualisieren](#aktualisieren) |

Fehler bitte unter [Issues](https://github.com/PfisterDaniel/home-assistant-panel/issues) melden, mit Version von Rahmen und Integration.

## Zugriff und Datenhaltung

- Bilder liegen in `<config>/wandpanel`, die Angaben zu den Rahmen in `.storage/wandpanel`, Zugangsschlüssel nur als Prüfsumme. Beim Entfernen der Integration werden die Bilder gelöscht.
- Zur Anmeldung legt die Integration den Benutzer „Panel“ an: ohne Passwort, ohne Administratorrechte und nur im lokalen Netzwerk. Wird ein Rahmen entfernt, endet sein Zugang.
- Nach der Installation per Karte ist ADB eingeschaltet. Ein neuer Computer muss am Display einmal bestätigt werden. Abschalten geht unter „Über > ADB-Zugang“. Wie ab Werk lässt sich über ADB Root-Zugriff erlangen.
- Zum Hersteller baut der Rahmen keine Verbindung mehr auf. Der Launcher spricht nur mit deinem Home Assistant, auch die Gesichtserkennung läuft auf dem Rahmen.
- Das zugrunde liegende Android fragt weiterhin die Uhrzeit ab und prüft nach dem Verbinden mit dem WLAN den Internetzugang. Der Rahmen läuft auch ohne Internet, solange er Home Assistant erreicht.
