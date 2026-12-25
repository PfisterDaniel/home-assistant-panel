# User manual

**English** | [Deutsch](../de/handbuch.md)

1. [Tested device and disclaimer](#tested-device-and-disclaimer)
1. [What changes on the frame](#what-changes-on-the-frame)
1. [Requirements](#requirements)
2. [Install the integration](#install-the-integration)
3. [Create the installation card](#create-the-installation-card)
4. [Flash the frame](#flash-the-frame)
5. [Set up and pair the frame](#set-up-and-pair-the-frame)
6. [Panels](#panels)
7. [Images and albums](#images-and-albums)
8. [Using the frame](#using-the-frame)
9. [All settings](#all-settings)
10. [Entities and automations](#entities-and-automations)
11. [Updating](#updating)
12. [Backup and restore](#backup-and-restore)
13. [Troubleshooting](#troubleshooting)
14. [Access and data](#access-and-data)

Home Assistant shows the integration in the language of the signed-in user. On the frame you choose the language in the first step of the setup assistant. The installation card shows German and English.

## Tested device and disclaimer

> [!CAUTION]
> This project was developed and tested **only with the Frameo GBZK-Y1000 photo frame** (10 inch, Rockchip RK3326, factory firmware `RAM_S101_20251229`). Other models, including other Frameo frames, are not supported.

- **Use at your own risk.** To the extent permitted by law, no liability is accepted for damage to the device, data loss, outages or consequential damage.
- **No warranty.** Software and instructions are provided without any promise of function, freedom from errors or fitness for a particular purpose. There is no entitlement to support or updates.
- **Modification of the device.** The installation replaces the manufacturer's software. The frame may become unusable, and warranty claims against the manufacturer may be lost.
- **Back up first.** Photos and settings are lost. The only way back to the original software is your own [backup](development.md#backing-up-the-original).
- **Not an official product.** The project is not affiliated with Frameo, the manufacturer of the frame or Home Assistant. Trademarks belong to their owners.

## What changes on the frame

> [!IMPORTANT]
> After the installation you manage the frame **only through Home Assistant or directly on the device**. The only way back is a [backup of the original](development.md#backing-up-the-original) made beforehand.

| Before | After |
|---|---|
| Send photos with the Frameo app on the phone | Upload photos in Home Assistant or copy them to the frame via USB |
| Settings in the app or on the frame | Settings in Home Assistant or on the frame |
| Account and cloud of the manufacturer | No account, no cloud |
| Updates from the manufacturer | Updates from this project |

**The manufacturer's telemetry and bloatware are removed:** the Frameo app with its cloud connection, the Adups FOTA update service, the Rockchip update service and the factory test apps, including their permissions and system entries. They are not just disabled, they are no longer part of the firmware.

## Requirements

- Frameo GBZK-Y1000 photo frame (10 inch) with factory firmware `RAM_S101_20251229`
- Home Assistant 2026.3 or later on the same network as the frame
- microSD card of 4 GB or more and a card reader
- Computer with macOS 14 or later, or Windows 10/11

## Install the integration

**Using the Marketplace** (Home Assistant 2026.11 or later, replaces HACS)

1. As an administrator, open "Settings > Marketplace" and select "Add from link" at the top right.
2. Enter `https://github.com/PfisterDaniel/home-assistant-panel` and add it. If no GitHub account is connected yet, Home Assistant guides you through it.
3. Open "Home Assistant Panel", install it and restart Home Assistant.
4. Open "Settings > Devices & services > Add integration" and choose "Home Assistant Panel".

**Manually:** Copy the folder `custom_components/wandpanel` to `<config>/custom_components/wandpanel`, restart and continue with step 4.

**Up to Home Assistant 2026.10:** In HACS, choose "Custom repositories" at the top right, enter the address with type "Integration" and download "Home Assistant Panel". Continue with step 4.

Then click "Wandpanel" in the sidebar. This is where you pair frames, create panels and upload pictures, not under "Devices & services". If the item is missing, reload the page in your browser.

## Create the installation card

1. Open "Wandpanel" in Home Assistant and download the program for your computer under "Prepare a new frame".
2. Start the program. It is not registered with Apple or Microsoft, so you are asked the first time:
   - **macOS:** Unpack the ZIP and open "Panel Karte". After the message, open "System Settings > Privacy & Security" and choose "Open Anyway" at the bottom.
   - **Windows:** If "Windows protected your PC" appears, click "More info" and "Run anyway". Then confirm the request for administrator rights, which are required to write a card.
3. Insert the SD card and select it from the list. Only removable media from 3 to 256 GB are offered.
4. Choose the purpose:
   - **Install:** The card flashes every matching frame at power-on **without asking**.
   - **Test only:** The card only checks whether the frame matches and writes nothing.
5. Press "Write card" and confirm that the card will be erased. macOS then asks for your password.

The first time, the program downloads about 700 MB. For the next card the firmware is already there. After writing, the card is read back completely and ejected.

![Card builder](../bilder/panel-karte-en.png)

## Flash the frame

> [!WARNING]
> All photos and settings on the frame will be lost. Do not disconnect the power during installation.

1. Switch the frame off and unplug the power supply. A restart is not enough, the frame only boots from the card after a real power-on.
2. Insert the card, connect the power supply and switch the frame on.
3. The frame shows in turn that it is checking the frame, checking the card, installing and verifying. This takes a few minutes.
4. When it says "Done", remove the card. The frame then restarts. The first start takes longer.

| Installation running | Installation done |
|---|---|
| ![Installation running](../bilder/installation.png) | ![Installation done](../bilder/installation-fertig.png) |

| Display | Meaning |
|---|---|
| Test passed | Test card: frame and card match, nothing was written |
| Already installed | This version is already on the frame |
| Card not readable | Write the card again, use another one if it happens again |
| Different device | Hardware or factory firmware do not match, nothing was written |
| Installation failed | Disconnect the power and start again with the card inserted |

Label an installation card and keep it separate: it flashes every matching frame it is in at power-on. A frame that already has the same version stays unchanged.

## Set up and pair the frame

After the installation the setup assistant starts. "Back" takes you to the previous step at any time.

**1. Choose the language.** The assistant starts in German. Tap "Sprache / Language" and choose "English". With USB storage connected you can also restore a backup here.

![Step 1: Welcome](../bilder/einrichtung-1-en.png)

**2. Connect to Wi-Fi.** Wi-Fi is already on. Tap your network and enter the password. It is hidden while you type, the eye on the right of the field shows and hides it.

![Step 2: Wi-Fi](../bilder/einrichtung-2-en.png)

**3. Check date and time.** With "Set automatically" the time comes from the network. Adjust time zone and first day of the week if necessary.

![Step 3: Date and time](../bilder/einrichtung-3-en.png)

**4. Enter a name.** The frame appears in Home Assistant under this name.

![Step 4: Name and location](../bilder/einrichtung-4-en.png)

**5. Get the code in Home Assistant.** Open "Wandpanel" in the sidebar and press "Pair frame". The code is valid for 10 minutes and for one frame.

![Pairing code in Home Assistant](../bilder/ha-koppeln-en.png)

**6. Pair.** On the frame, tap the Home Assistant that was found. If none is found, enter the address, for example `http://192.168.1.10:8123`. Then enter the code and press "Next". No credentials are needed.

![Step 5: Home Assistant](../bilder/einrichtung-5-en.png)

**7. Done.** The overview shows what has been set up. "Done" starts the slideshow.

![Step 6: Done](../bilder/einrichtung-6-en.png)

**8. Assign a panel.** The frame now appears on the "Wandpanel" page and as a device in Home Assistant. Create a [panel](#panels) and tap the frame below it. After that, a tap on the slideshow opens the dashboard.

![Frame on the Panel page](../bilder/ha-rahmen-en.png)

You can start the assistant again later under "Help" and pair again under "Home Assistant".

## Panels

![Dashboard on the frame](../bilder/dashboard-en.png)

A panel is a dashboard for the frames only. It does not appear in the sidebar and cannot be left on the frame.

1. On the "Wandpanel" page, press "New panel" under "Panels", either empty or as a copy of an existing dashboard.
2. Press "Edit" to design it in the usual Home Assistant editor.
3. Below it, tap the frames that should show it. A frame can have several panels.

![Assigning panels to several frames](../bilder/ha-panels-en.png)

**Several panels on one frame:** Swipe left or right on the frame to change the panel. The name and dots at the bottom briefly show which one is visible. After the last one, the first one follows. Tapping the slideshow always opens the start panel, which you can change for the frame under "Panel" or with the entity "Panel". Swiping on sliders, maps, charts and areas that scroll sideways operates those and does not change the panel. This requires the setting "Show only the dashboard" on the frame, which is on by default.

Panels can only be opened on the frames and by administrators. Other users do not see them and do not receive their content.

**Design tips:** The display has 1280 x 800 pixels in landscape. Several views appear as tabs at the top. The frame has 1 GB of memory, so a few large cards run smoother than many small ones.

**Fast mode:** The frame only loads the cards of its panels and the entities that are named in it or belong to the same device. If something is missing on the frame that you can see in the browser, switch this mode off for the frame under "My frame".

**Dark or light:** The default is dark. Change it per frame on the "Wandpanel" page, on the frame under "Home Assistant", or with the entity "Dashboard appearance".

## Images and albums

![Images on the Panel page](../bilder/ha-bilder-en.png)

- **Upload:** On the "Wandpanel" page, drag images into the field under "Photos" or select them. The frames fetch them on their own.
- **Images per frame:** Tap a frame above the images to see only its images. "Choose images" sets all of them at once, the other frames keep theirs.
- **Frames per image:** With two or more frames, each image shows below it where it appears. Tap it and tick one, several or all frames. "All frames, including future ones" also covers frames you pair later.
- **Adjust:** Use the pencil icon on the image to rotate, enlarge and move images. The original stays unchanged.
- **Caption:** Text for the image, optionally shown in the slideshow.
- **Albums:** A photo can be in several albums. Which album a frame shows is set under "Slideshow" in its settings. "All photos" removes the selection.
### Send photos by phone

Family and friends send photos through a link, without an app or account. The link can only send photos: it does not show existing images and gives no access to Home Assistant.

1. On the "Wandpanel" page, tap "New invitation" under "Invitations" and enter a name, the frames and, if you like, an album and end date.
2. Copy and share the link or show the QR code.
3. The recipient opens the link, chooses photos, optionally adds a message and sends them. Shortly after, they are on the frame.

<img src="../bilder/handy-senden-en.png" alt="Page for sending photos on the phone" width="280">

- **Approval:** With "Show photos only after my approval", new photos wait under "Photos" and "To approve", and Home Assistant notifies you.
- **Revoke:** The link stops working immediately, sent photos are kept.
- **Message and sender:** They appear in the slideshow if "Caption" is switched on there. The switch "Sender" hides "From …" per frame, the message stays.
- **Guests at your home:** Press and hold the frame during the slideshow and choose "Send photos from a phone", or open "Manage photos" and "Photos from a phone" in the settings. The QR code is valid for 15 minutes and only for this frame. The frame needs launcher 4.3.0 or later.

  ![QR code for guests on the frame](../bilder/gast-qr-en.png)

- **From anywhere:** Home Assistant must be reachable from the internet, and this address must be set under Settings, System, Network. Otherwise the link only works in your own Wi-Fi. A proxy in front of it must let `/api/wandpanel/share/` through.
- **Limits:** 40 MB per photo, 200 photos per invitation and day, 50 per QR code. Videos are not supported. The phone shrinks photos that are too large before sending.

More ways on the frame under "Manage photos": transfer from a computer via USB, import from a USB stick or SD card, or play directly from it.

## Using the frame

![Slideshow](../bilder/diashow-en.jpg)

| Gesture | Effect |
|---|---|
| Tap the slideshow | Open the dashboard |
| Hold the top left corner for 2 seconds | Open the settings |
| Touch the display in sleep mode | Wake up |

Without a touch the frame returns to the slideshow after an adjustable time.

## All settings

![Settings on the frame](../bilder/einstellungen-en.png)

Settings marked **HA** can also be changed on the "Wandpanel" page. If both change at the same time, the value from Home Assistant wins.

| Section | Settings |
|---|---|
| My frame | Name and location (HA), weather location, temperature unit, date, time and time zone, 24-hour format, first day of the week, rest, restart, power off |
| Home Assistant | Connection, pairing, address, show only the dashboard, dark or light (HA), return to slideshow (HA) |
| Manage photos | Storage, my photos, albums, photos from a phone, transfer from computer, import and export, playback from external storage |
| Display | Brightness (HA), sleep mode on schedule (HA), text size, display size |
| Slideshow | Album, duration, fill frame, keep faces in view, background, order, caption, sender, clock, weather, collage, video playback (all HA) |
| Wi-Fi | On and off, details, networks |
| Notifications | Notes at the top edge |
| Backup and restore | Backup to USB storage, automatic backup, reset |
| Help | Short guide, setup assistant |
| About | Versions, network, ADB access, Android settings |

## Entities and automations

| Type | Meaning |
|---|---|
| `binary_sensor` | Connected, alarm (on while an alarm message is shown on the frame) |
| `notify` | Send alarm |
| `update` | Launcher |
| `switch` | Sleep mode on schedule, fill frame, clock, weather, caption, sender, collage, keep faces in view |
| `time` | Sleep from, wake up at (first schedule) |
| `number` | Seconds per image, return to slideshow, brightness, video volume |
| `select` | Panel, album, dashboard appearance, background, order, video playback |
| `sensor` | CPU usage, RAM usage, temperature, free storage, Wi-Fi signal |
| `text` | Dashboard address |

Example: light during the day, dark in the evening. You find the entity name on the device under "Settings > Devices & services > Panel".

```yaml
automation:
  - alias: Panel light by day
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
          entity_id: select.hallway_dashboard_appearance
        data:
          option: "{{ trigger.id }}"
```

### Alarm messages

An alarm fills the whole screen, wakes the frame from standby and stays until someone acknowledges it on the frame or Home Assistant ends it. The frame then returns to its previous state.

- **Send directly:** open the entity "Send alarm" on the device and enter title and message.
- **In automations:** the action "Send alarm to frame" (`wandpanel.send_alarm`). You can also choose the level (alarm red, warning orange, notice blue), icon, volume and duration in seconds.
- **End:** the action "End alarm" (`wandpanel.end_alarm`).

The attribute `ended_by` of the entity "Alarm" tells whether the last alarm was acknowledged on the frame (`acknowledged`), timed out (`timeout`) or was ended by Home Assistant (`home_assistant`).

```yaml
automation:
  - alias: Water in the basement
    triggers:
      - trigger: state
        entity_id: binary_sensor.basement_water
        to: "on"
    actions:
      - action: wandpanel.send_alarm
        target:
          entity_id: notify.hallway_send_alarm
        data:
          title: Water in the basement
          message: The sensor at the washing machine reports moisture.
          level: alarm
          icon: water
```

## Updating

- **Integration:** with the Marketplace (formerly HACS), then restart Home Assistant.
- **Frame, over Wi-Fi:** when there is a new launcher, Home Assistant shows it under "Settings" as the update "Launcher" of the frame. Press "Install", after a few seconds the frame starts the new version. Photos and settings are kept. Needs launcher 4.2.0 or later.
- **Frame, via USB:** download `Panel-Launcher.apk` from the [latest release](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest), connect the frame via USB and install it:

  ```bash
  adb install -r -g Panel-Launcher.apk
  ```

- **Frame, completely:** create a new installation card. This resets the frame, so back up its settings first.

## Backup and restore

Under "Backup and restore" the frame writes its settings and photos to a USB stick or SD card, automatically once a day if you like. After a new installation you restore them there.

Images, albums and settings from Home Assistant are part of the Home Assistant backup.

## Troubleshooting

| Problem | Solution |
|---|---|
| Frame starts normally instead of from the card | Unplug the power supply, wait a few seconds and switch on again with the card inserted. A restart from the menu is not enough. |
| Card does not appear in the card builder | Insert the card again, try another reader. Check the write-protect switch on the adapter. |
| macOS "does not let the app access removable media" | Turn it on for "Panel Karte" under "System Settings > Privacy & Security > Files & Folders" |
| "The card returns different data than was written" | The card is defective, use another one |
| Installation stops or the display freezes | The card then contains `protokoll.txt`. Please attach it to your report. |
| Frame does not find Home Assistant | Both must be on the same network. Otherwise enter the address manually. |
| Dashboard does not load | Is Home Assistant running? Check the connection under "Home Assistant", otherwise pair again |
| A card on the dashboard stays empty | Switch off "Fast mode" for this frame |
| Entity "unavailable" | The launcher on the frame is too old for this setting, see [Updating](#updating) |

Please report bugs under [Issues](https://github.com/PfisterDaniel/home-assistant-panel/issues) and include the versions of the frame and the integration.

## Access and data

- Images are stored in `<config>/wandpanel`, frame details in `.storage/wandpanel`, access keys only as hashes. Removing the integration deletes the images.
- For signing in, the integration creates the user "Panel": no password, no administrator rights and only on the local network. When a frame is removed, its access ends.
- After an installation from the card, ADB is switched on. A new computer has to be confirmed once on the display. Switch it off under "About > ADB access". As shipped from the factory, root access is available through ADB.
- The frame no longer connects to the manufacturer. The launcher only talks to your Home Assistant, face detection runs on the frame.
- The underlying Android still queries the time and checks for internet access after connecting to Wi-Fi. The frame also works without internet as long as it reaches Home Assistant.
