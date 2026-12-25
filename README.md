# Home Assistant Panel

**English** | [Deutsch](README.de.md)

Turns the **Frameo GBZK-Y1000** digital photo frame (10 inch, Android 8.1) into a wall panel for Home Assistant. When idle it shows a slideshow of your photos, a tap brings up your dashboard.

![Dashboard on the frame](docs/bilder/dashboard-en.png)

| Slideshow | Settings on the frame |
|---|---|
| ![Slideshow with clock and weather](docs/bilder/diashow-en.jpg) | ![Settings](docs/bilder/einstellungen-en.png) |
| **Management in Home Assistant** | **Installation from a memory card** |
| ![Panel page in Home Assistant](docs/bilder/ha-rahmen-en.png) | ![Installation](docs/bilder/installation.png) |
| **Several panels per frame** | **Photos by phone** |
| ![Assigning panels to frames](docs/bilder/ha-panels-en.png) | ![QR code for guests on the frame](docs/bilder/gast-qr-en.png) |

## Features

- **Distraction-free dashboard:** no sidebar, no search, no way into other areas, dark or light per frame
- **No credentials on the frame:** pair once with a code, after that it signs in by itself
- **Slideshow:** photos and videos from Home Assistant, USB storage or your computer, with albums, collages, clock and weather
- **Photos by phone:** family and friends send photos to the frame through a link or QR code, without an app or account
- **Sleep mode:** display off on a schedule, wakes up on touch
- **Controlled from Home Assistant:** settings per frame, entities for automations, readings such as CPU, RAM, temperature and Wi-Fi signal
- **Alarm messages:** full screen from any automation, wakes the frame, with acknowledge button
- **Updates over Wi-Fi:** Home Assistant offers new launcher versions as an update
- **Multiple frames**, each with its own album and one or more panels, swipe to switch between them
- **SD card installation:** insert the card, power on, done

## What changes on the frame

> [!IMPORTANT]
> After the installation you manage the frame **only through Home Assistant or directly on the device**. The original phone app, sending photos with it, the cloud and the manufacturer's updates no longer work with this frame.

- **Telemetry to the manufacturer is completely removed:** the Frameo app, the Adups FOTA update service and the Rockchip update service are no longer part of the firmware, including their permissions and entries.
- **Bloatware is removed:** the factory test apps are gone as well.
- **No account, no cloud:** photos and settings stay between the frame and your Home Assistant.

## Tested device and disclaimer

> [!CAUTION]
> This project was developed and tested **only with the Frameo GBZK-Y1000 photo frame** (10 inch, Rockchip RK3326, factory firmware `RAM_S101_20251229`). Other models, including other Frameo frames, are not supported.

- **Use at your own risk.** To the extent permitted by law, no liability is accepted for damage to the device, data loss, outages or consequential damage.
- **No warranty.** Software and instructions are provided without any promise of function, freedom from errors or fitness for a particular purpose. There is no entitlement to support or updates.
- **Modification of the device.** The installation replaces the manufacturer's software. The frame may become unusable, and warranty claims against the manufacturer may be lost.
- **Back up first.** Photos and settings are lost. The only way back to the original software is your own [backup](docs/en/development.md#backing-up-the-original).
- **Not an official product.** The project is not affiliated with Frameo, the manufacturer of the frame or Home Assistant. Trademarks belong to their owners.

## Quick start

1. **Install the integration.** Open "Settings > Marketplace", select "Add from link" at the top right, enter `https://github.com/PfisterDaniel/home-assistant-panel`, install "Home Assistant Panel" and restart Home Assistant. Before Home Assistant 2026.11, use HACS instead. Then add the "Home Assistant Panel" integration under "Settings > Devices & services".
2. **Open "Wandpanel" in the sidebar.** After the installation, the sidebar has a new item "Wandpanel". On this page you pair frames, create panels, upload pictures and change the settings. There is no button for this under "Devices & services". If the item is missing, reload the page in your browser.

   ![The "Wandpanel" page with a pairing code](docs/bilder/ha-koppeln-en.png)

3. **Create the installation card.** On the "Wandpanel" page, download the card builder "Panel Karte", or get it here: [macOS](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest/download/Panel-Karte-macOS.zip), [Windows x64 and ARM](https://github.com/PfisterDaniel/home-assistant-panel/releases/latest/download/Panel-Karte-Windows.exe). It downloads the latest firmware and writes the card (4 GB or larger).
4. **Flash the frame.** Insert the card into the powered-off frame and switch it on. Remove the card once it says "Fertig" (done).
5. **Pair.** Click "Wandpanel" in the sidebar, press "Pair frame" at the top right and enter the code in the frame's setup assistant.

> [!WARNING]
> The installation replaces the frame's software and erases all data on it. You can only go back to the original software if you made a [backup](docs/en/development.md#backing-up-the-original) first.

## Documentation

- [User manual](docs/en/manual.md): installation, operation, all settings, troubleshooting
- [For developers](docs/en/development.md): structure, building, firmware, releases
- [Changelog](CHANGELOG.md)

## Supported devices

| Device | Factory firmware | Status |
|---|---|---|
| Frameo GBZK-Y1000 (Rockchip RK3326, 1280 x 800, model `RAM`) | `RAM_S101_20251229`, Android 8.1 | works |

Before writing, the card checks whether hardware and factory firmware match. On other devices it shows "Different device" and writes nothing. "Test only" lets you check this beforehand without any risk.

## Repository layout

| Folder | Content |
|---|---|
| `custom_components/wandpanel` | Home Assistant integration |
| `app` | Launcher for the frame (Kotlin) |
| `firmware` | Scripts for backup, firmware and card image |
| `builder/macos`, `builder/windows` | Card builder "Panel Karte" |
| `docs` | Manuals in German and English |

The frame, the integration and the card builder are available in German and English.

This project is not affiliated with Home Assistant or Frameo. Third-party components are listed in [THIRD_PARTY.md](THIRD_PARTY.md).

License: [MIT](LICENSE), © 2026 Daniel Lippert. It covers the code in this repository, not the parts of Android and of the manufacturer contained in the firmware image.
