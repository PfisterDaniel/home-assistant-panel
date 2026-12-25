# Changelog

## 4.4.0

- Absender in der Diashow je Rahmen abschaltbar: „Von …“ verschwindet, die Beschreibung bleibt / sender in the slideshow can be switched off per frame: "From …" disappears, the caption stays

## 4.3.0

- Mehrere Panels je Rahmen: am Rahmen nach links oder rechts wischen, um das Panel zu wechseln, Name und Punkte zeigen kurz, welches zu sehen ist / several panels per frame: swipe left or right on the frame to change the panel, the name and dots briefly show which one is visible
- Fotos per Handy: Familie und Freunde schicken Fotos über einen Link oder QR-Code auf den Rahmen, ohne App und ohne Konto, je Einladung mit Rahmen, Album, Enddatum und Freigabe / photos by phone: family and friends send photos to the frame through a link or QR code, without an app or account, each invitation with frames, album, end date and approval
- Launcher: QR-Code für Gäste, 15 Minuten gültig, über langes Drücken in der Diashow oder „Fotos verwalten“ / QR code for guests, valid for 15 minutes, by long-pressing the slideshow or in "Manage photos"
- Seite „Wandpanel“ neu gestaltet: Reiter statt einer langen Seite, Vorschau je Rahmen, größere Fotokacheln, am Handy besser bedienbar / redesigned "Wandpanel" page: tabs instead of one long page, a preview per frame, larger photo tiles, easier to use on phones

## 4.2.0

**Einmalig nötig:** Der Launcher ist ab jetzt mit einem eigenen Schlüssel signiert. Rahmen mit 4.1.0 oder älter brauchen einmal eine neue Installationskarte, das setzt sie zurück. Danach gehen Updates über WLAN.
**Required once:** the launcher is now signed with a dedicated key. Frames with 4.1.0 or older need a new installation card once, which resets them. After that, updates work over Wi-Fi.

- Launcher-Update über WLAN: Home Assistant zeigt neue Versionen je Rahmen als Update an und installiert sie auf Knopfdruck, Fotos und Einstellungen bleiben / launcher update over Wi-Fi: Home Assistant shows new versions per frame as an update and installs them at the push of a button, photos and settings are kept
- Bilder je Rahmen: Ansicht für jeden Rahmen, mehrere Bilder auf einmal zuweisen, ein Bild auf mehreren ausgewählten Rahmen zeigen / images per frame: a view for each frame, assign several images at once, show an image on several selected frames

## 4.1.0

- Alarmmeldungen: Home Assistant schickt sie als Benachrichtigung oder mit der Aktion „Alarm an Rahmen senden“, der Rahmen wacht dafür auf und zeigt sie bildschirmfüllend, bis sie quittiert wird / alarm messages: Home Assistant sends them as a notification or with the action "Send alarm to frame", the frame wakes up and shows them full screen until they are acknowledged

## 4.0.2

- Launcher: WLAN-Passwort wird verdeckt eingegeben und lässt sich über das Auge rechts im Feld einblenden / the Wi-Fi password is hidden while typing, the eye on the right shows it
- Launcher: WLAN ist im Einrichtungsassistenten von selbst an, verfügbare Netzwerke stehen sofort da / Wi-Fi is on by default in the setup assistant, available networks show up right away
- Launcher: Schlägt eine WLAN-Verbindung fehl, geht es sofort zurück, statt 20 Sekunden zu warten / a failed Wi-Fi connection returns immediately instead of waiting for 20 seconds

## 4.0.1

- Integration: heißt „Home Assistant Panel“, ihr Eintrag in der Seitenleiste „Wandpanel“ / is called "Home Assistant Panel", its sidebar item "Wandpanel"
- Launcher: „Über > Firmware“ zeigt „Home Assistant Wandpanel“ mit Version und Copyright / "About > Firmware" shows "Home Assistant Wandpanel" with version and copyright

## 4.0.0

Erste öffentliche Version. Launcher, Integration, Firmware und „Panel Karte“ tragen ab jetzt dieselbe Versionsnummer.
First public version. Launcher, integration, firmware and card builder now share one version number.

- Integration: „Panel Karte“ für macOS und Windows direkt von der Seite „Panel“ laden / download the card builder from the "Panel" page
- „Panel Karte“: lädt die neueste Firmware von GitHub, neu für Windows (x64 und ARM), Deutsch und Englisch / downloads the latest firmware from GitHub, new for Windows (x64 and ARM), German and English
- Launcher, Integration und Installationskarte auf Deutsch und Englisch, Sprache im Einrichtungsassistenten wählbar / launcher, integration and installation card in German and English, language selectable in the setup assistant
- Firmware ohne den Updatedienst von Rockchip und ohne Test-Apps aus dem Werk / firmware without the Rockchip update service and the factory test apps
- Dashboard hell oder dunkel, je Rahmen / light or dark dashboard per frame
