# For developers

**English** | [Deutsch](../de/entwicklung.md)

## Structure

- **`app`**: Launcher in Kotlin without further libraries, `minSdk` and `targetSdk` 27. Shows slideshow and dashboard (WebView) and syncs with the integration.
- **`custom_components/wandpanel`**: Integration with its own page (`frontend/panel.js`, no build step), HTTP interface, pairing and entities. For compatibility, the domain and package name are still `wandpanel`.
- **`firmware`**: `sichern.sh` reads out the frame, `bauen.py` creates `system.img` and `vendor.img`, `karte.py` turns them into the bootable card image. The procedure on the card is in `karte/init`.
- **`builder`**: "Panel Karte" for macOS (SwiftUI) and Windows (WinForms, .NET Framework 4.8).

All parts share the version in the file `VERSION`. `manifest.json` and `const.py` must contain the same one, `release.sh` checks this. Code comments are in German.

## Building

| Part | Command | Requires |
|---|---|---|
| Launcher | `./gradlew testDebugUnitTest assembleRelease` | JDK 21, Android SDK 36 |
| Card builder, macOS | `builder/macos/bauen.sh` | Xcode Command Line Tools |
| Card builder, Windows | `dotnet build builder/windows/PanelKarte.csproj -c Release` | .NET SDK 10, also on macOS and Linux |
| Test of the download and write logic | `PANEL_QUELLE=http://127.0.0.1:18998 dotnet run --project builder/windows/tests` | .NET SDK 10 |

Releases are signed with a dedicated key that only the publisher has (`~/.wandpanel/signatur.properties` with `datei`, `name` and `passwort`). Without it, Gradle signs with the debug key of the machine. A launcher you built yourself therefore cannot be installed over one from a release.

## Backing up the original

It is worth backing up all partitions before the first installation. Enable USB debugging on the frame, connect it and run:

```bash
firmware/sichern.sh
```

The result is in `backup/<date>`, every partition is read twice and has a checksum. The backup also contains personal data from the frame, do not pass it on.

## Building the firmware

The firmware is made from your own backup. The preinstalled photo frame app and the manufacturer's update service are removed, the launcher as a system app and the boot screen are added. Kernel, drivers and bootloader stay unchanged.

```bash
brew install e2fsprogs
python3 -m pip install pillow
./gradlew assembleRelease
firmware/bauen.py
firmware/karte.py installieren
```

The newest backup in `backup/` is used, or the folder in `PANEL_BACKUP`. You can select the image `firmware/out/panel-firmware.img` as your own file in the card builder.

## Card image

The RK3326 bootloader starts from the card if its signature is in sector 64. Then `karte/init` runs with BusyBox:

1. Compare hardware, partition sizes and checksums of kernel, boot image and device tree, otherwise "Different device"
2. Compare the checksums of the files on the card
3. In mode `installieren`, write system, vendor and boot logo, erase user data and read everything back
4. Show the result and write `protokoll.txt` to the card

`panel-firmware.json` describes the image: `version`, `bytes`, `sha256`, `modusOffset` (where the card builder enters the mode) and `gzBytes`.

## Creating a release

1. Add the section `## <version>` to `CHANGELOG.md`, items as `- Deutsch / English`.
2. Run `./veroeffentlichen.sh 4.3.0`. The script sets the version, builds and tests everything, pushes the source, waits for the checks, creates the release with all files and verifies the download. It asks before uploading.

`./veroeffentlichen.sh --probe` only checks and builds. Without a version number the one in the file `VERSION` is used. To build only, run `./release.sh`, the files are then in `out/`.

The card builder and the download buttons always use the latest release. If a file is missing there, the download fails.
