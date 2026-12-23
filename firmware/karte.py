#!/usr/bin/env python3
"""Abbild fuer die Installationskarte bauen (Speicherkarte ab 4 GB), nach bauen.py aufrufen.

Aufruf: firmware/karte.py [test|installieren]   Ergebnis: firmware/out/panel-firmware.img
Der Bootloader des Rahmens startet von der Karte, wenn in Sektor 64 seine Kennung steht. Danach laeuft karte/init.
Braucht macOS (hdiutil, newfs_msdos) und Pillow.
"""
import gzip, hashlib, io, json, mmap, os, pathlib, plistlib, re, shutil, struct, subprocess, sys, tempfile, uuid, zlib

from PIL import Image, ImageDraw, ImageFont

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent


def sicherung():
    """Ordner aus sichern.sh: PANEL_BACKUP oder die neueste Sicherung unter backup/."""
    if os.environ.get("PANEL_BACKUP"):
        return pathlib.Path(os.environ["PANEL_BACKUP"])
    alle = sorted(p.parent for p in (ROOT / "backup").glob("2*/SHA256SUMS") if (p.parent / "resource.img").exists())
    return alle[-1] if alle else sys.exit("Keine Sicherung unter backup/ gefunden. Zuerst firmware/sichern.sh ausführen.")


BACKUP, FW = sicherung(), HERE / "out"
LOGO = HERE / "boot/logo.bmp"
OUT = FW / "panel-firmware.img"
NEU = OUT.with_suffix(".neu")  # erst am Ende austauschen, die Mac-App koennte das alte Abbild gerade schreiben
MODE = sys.argv[1] if len(sys.argv) > 1 else "test"
VERSION = (ROOT / "VERSION").read_text().strip()
MB = 1 << 20
MODUS = MODE.ljust(12).encode() + b"\n"  # feste Laenge, damit die Mac-App den Modus beim Schreiben umstellen kann

SCREENS = {  # Name: Ueberschrift, Text, Farbe, Englisch
    "start": ("Home Assistant Panel", "Der Rahmen wird geprüft …", "#18bcf2", "Checking the frame …"),
    "karte": ("Karte wird geprüft", "Bitte warten", "#18bcf2", "Checking the card, please wait"),
    "schreiben": ("Home Assistant Panel wird installiert", "Bitte den Strom nicht trennen", "#18bcf2", "Installing Home Assistant Panel. Do not disconnect the power"),
    "vergleichen": ("Installation wird geprüft", "Bitte den Strom nicht trennen", "#18bcf2", "Verifying the installation. Do not disconnect the power"),
    "test": ("Test bestanden", "Rahmen und Karte passen zusammen.\nEs wurde nichts geschrieben. Bitte die Karte entfernen.", "#43a047", "Test passed. Frame and card match, nothing was written.\nPlease remove the card."),
    "fertig": ("Fertig", "Bitte die Karte entfernen.\nDer Rahmen startet dann neu.", "#43a047", "Done. Please remove the card, the frame then restarts."),
    "bereits": ("Bereits installiert", f"Version {VERSION} ist schon auf diesem Rahmen.\nBitte die Karte entfernen.", "#43a047", "Already installed: this version is on the frame.\nPlease remove the card."),
    "fehler-karte": ("Karte nicht lesbar", "Die Dateien auf der Karte sind beschädigt.\nEs wurde nichts geschrieben. Bitte die Karte neu erstellen.", "#e53935", "Card not readable, nothing was written.\nPlease write the card again."),
    "fehler-geraet": ("Anderes Gerät", "Dieser Rahmen hat eine andere Hardware oder Firmware.\nEs wurde nichts geschrieben. Bitte die Karte entfernen.", "#e53935", "Different device: hardware or firmware do not match.\nNothing was written. Please remove the card."),
    "fehler-schreiben": ("Installation fehlgeschlagen", "Bitte den Strom trennen und mit eingesteckter Karte\nerneut starten.", "#e53935", "Installation failed. Disconnect the power\nand start again with the card inserted."),
}


HA = Image.open(HERE / "boot/logo.png").convert("RGBA").resize((210, 210), Image.LANCZOS)


def screen(title, text, color, english, bar=None):
    """1280 x 800 zeichnen. bar: None = ohne Balken, sonst leer (False) oder voll (True)."""
    i = Image.new("RGB", (1280, 800), "#101418")
    d = ImageDraw.Draw(i)
    font = lambda s: ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", s)
    i.paste(HA, (535, 60), HA)
    d.text((640, 330), title, font=font(60), fill="white" if color == "#18bcf2" else color, anchor="mm")
    d.multiline_text((640, 440), text, font=font(32), fill="#b0bec5", anchor="mm", align="center", spacing=14)
    d.multiline_text((640, 680), english, font=font(30), fill="#78909c", anchor="mm", align="center", spacing=12)
    if bar is not None:
        d.rectangle((240, 560, 1039, 579), fill=color if bar else "#2a3238")
    return i.rotate(-90, expand=True)  # das Display ist hochkant eingebaut


def raw(i):
    return i.convert("RGBA").tobytes("raw", "BGRA")


def bmp(i):
    """Wie im Original: 8 Bit, 800 x 1280, Daten ab 1074, 1025076 Byte."""
    p = i.quantize(255)
    pal = (p.getpalette() + [0] * 768)[:765]
    head = b"BM" + struct.pack("<IHHI", 1025076, 0, 0, 1074) + struct.pack("<IiiHHIIiiII", 40, 800, 1280, 1, 8, 0, 1024002, 3779, 3779, 255, 255)
    colors = b"".join(bytes((pal[k + 2], pal[k + 1], pal[k], 0)) for k in range(0, 765, 3))
    return head + colors + p.transpose(Image.FLIP_TOP_BOTTOM).tobytes() + b"\0\0"


def cpio(files):
    out = io.BytesIO()
    for n, (name, mode, data, dev) in enumerate([*files, ("TRAILER!!!", 0, b"", (0, 0))], 1):
        raw_name = name.encode() + b"\0"
        out.write(b"070701" + b"".join(b"%08x" % v for v in (n, mode, 0, 0, 1, 0, len(data), 0, 0, *dev, len(raw_name), 0)) + raw_name)
        out.write(b"\0" * (-out.tell() % 4) + data)
        out.write(b"\0" * (-out.tell() % 4))
    return out.getvalue()


def krnl(data):
    """Rockchip-Huelle mit eigener CRC (Polynom 04c11db7, Start 0, nicht gespiegelt)."""
    table = []
    for i in range(256):
        c = i << 24
        for _ in range(8):
            c = ((c << 1) ^ 0x04C10DB7 if c & 0x80000000 else c << 1) & 0xFFFFFFFF
        table.append(c)
    c = 0
    for b in data:
        c = ((c << 8) & 0xFFFFFFFF) ^ table[(c >> 24) ^ b]
    return b"KRNL" + struct.pack("<I", len(data)) + data + struct.pack("<I", c)


def md5(p, size=None):
    with open(p, "rb") as f:
        return hashlib.md5(f.read(size)).hexdigest() if size else hashlib.file_digest(f, "md5").hexdigest()


def pages(name):
    """Belegte 4-KB-Seiten eines KRNL-Images."""
    with open(BACKUP / name, "rb") as f:
        return (struct.unpack("<4sI", f.read(8))[1] + 12 + 4095) // 4096


def ramdisk():
    d, f = 0o040755, 0o100644
    files = [(n, d, b"", (0, 0)) for n in ("bin", "bilder", "dev", "proc", "sys", "karte", "ziel")]
    files += [("dev/console", 0o020600, b"", (5, 1)), ("bin/busybox", 0o100755, (HERE / "karte/busybox").read_bytes(), (0, 0)),
              ("init", 0o100755, (HERE / "karte/init").read_bytes(), (0, 0))]
    for name, s in SCREENS.items():
        bar = name in ("karte", "schreiben", "vergleichen")
        files.append((f"bilder/{name}", f, raw(screen(*s, bar=False if bar else None)), (0, 0)))
        if bar:
            files.append((f"bilder/{name}-voll", f, raw(screen(*s, bar=True)), (0, 0)))
    return files


def fat(tmp):
    """FAT32-Partition mit den Images und den Angaben fuer init."""
    k, b, dtb = pages("kernel.img"), pages("boot.img"), 200 * 512 // 4096
    info = {
        "VERSION": VERSION, "SYSTEM_BYTES": (FW / "system.img").stat().st_size, "SYSTEM_MD5": md5(FW / "system.img"),
        "VENDOR_BYTES": (FW / "vendor.img").stat().st_size, "VENDOR_MD5": md5(FW / "vendor.img"), "LOGO_MD5": md5(LOGO),
        "KERNEL_4K": k, "KERNEL_MD5": md5(BACKUP / "kernel.img", k * 4096), "BOOT_4K": b, "BOOT_MD5": md5(BACKUP / "boot.img", b * 4096),
        "DTB_4K": dtb, "DTB_MD5": md5(BACKUP / "resource.img", dtb * 4096),
    }
    path = tmp / "fat.img"
    with open(path, "wb") as f:
        f.truncate((info["SYSTEM_BYTES"] + info["VENDOR_BYTES"]) // MB * MB + 64 * MB)
    dev = subprocess.run(["hdiutil", "attach", "-nomount", "-imagekey", "diskimage-class=CRawDiskImage", path], check=True, capture_output=True, text=True).stdout.split()[0]
    try:
        subprocess.run(["newfs_msdos", "-F", "32", "-v", "PANEL", dev.replace("/disk", "/rdisk")], check=True, capture_output=True)
        mnt = tmp / "mnt"
        mnt.mkdir()
        subprocess.run(["diskutil", "mount", "-mountPoint", mnt, dev], check=True, capture_output=True)
        for p in (FW / "system.img", FW / "vendor.img", LOGO):
            shutil.copyfile(p, mnt / p.name)
        (mnt / "angaben.txt").write_text("".join(f"{a}={v}\n" for a, v in info.items()))
        (mnt / "modus.txt").write_bytes(MODUS)
    finally:
        subprocess.run(["hdiutil", "detach", dev], check=True, capture_output=True)
    return path


def gpt(parts, total):
    """Schutz-MBR, Kopf und Tabelle vorn, Kopie hinten."""
    entries = b""
    for name, start, count in parts:
        kind = uuid.UUID("ebd0a0a2-b9e5-4433-87c0-68b6b72699c7")
        entries += struct.pack("<16s16sQQQ72s", kind.bytes_le, uuid.uuid4().bytes_le, start, start + count - 1, 0, name.encode("utf-16-le"))
    entries = entries.ljust(128 * 128, b"\0")
    disk = uuid.uuid4().bytes_le

    def header(own, other, table):
        h = struct.pack("<8sIIIIQQQQ16sQIII", b"EFI PART", 0x10000, 92, 0, 0, own, other, 34, total - 34, disk, table, 128, 128, zlib.crc32(entries))
        return (h[:16] + struct.pack("<I", zlib.crc32(h)) + h[20:]).ljust(512, b"\0")

    mbr = b"\0" * 446 + struct.pack("<B3sB3sII", 0, b"\0\2\0", 0xEE, b"\xff\xff\xff", 1, total - 1) + b"\0" * 48 + b"\x55\xaa"
    return mbr + header(1, total - 1, 2) + entries, entries + header(total - 1, 1, total - 33)


def main():
    if MODE not in ("test", "installieren"):
        sys.exit("Modus: test oder installieren")
    boot = krnl(gzip.compress(cpio(ramdisk()), 9))
    resource = bytearray((BACKUP / "resource.img").read_bytes()[:4300 * 512])
    logo = bmp(screen("Home Assistant Panel", "Installationskarte erkannt", "#18bcf2", "Installation card detected"))
    assert len(logo) == 1025076
    for s in (200, 2203):
        resource[s * 512:s * 512 + len(logo)] = logo
    kernel = (BACKUP / "kernel.img").read_bytes()[:pages("kernel.img") * 4096]
    with tempfile.TemporaryDirectory() as t:
        data = fat(pathlib.Path(t))
        # uboot und trust nur als Kopie, falls schon der erste Lader auf die Karte schaut
        content = [("uboot", (BACKUP / "uboot.img").read_bytes(), 8192), ("trust", (BACKUP / "trust.img").read_bytes(), 8192), ("misc", b"", 8192),
                   ("resource", bytes(resource), 32768), ("kernel", kernel, 65536), ("boot", boot, 65536), ("recovery", boot, 65536)]
        parts, at = [], 16384
        with open(NEU, "wb") as f:
            for name, blob, count in content:
                assert len(blob) <= count * 512, name
                f.seek(at * 512)
                f.write(blob)
                parts.append((name, at, count))
                at += count
            size = data.stat().st_size // 512
            parts.append(("PANEL", at, size))
            f.seek(at * 512)
            with open(data, "rb") as d:
                shutil.copyfileobj(d, f, 8 * MB)
            total = at + size + 2048
            f.truncate(total * 512)
            front, back = gpt(parts, total)
            f.seek(0)
            f.write(front)
            f.seek(total * 512 - len(back))
            f.write(back)
            # Kennung fuer den Bootloader. Wort bei 0x268 ungleich 0: nicht den Werks-Updater starten
            f.seek(64 * 512)
            f.write(struct.pack("<I", 0xFCDC8C3B).ljust(0x268, b"\0") + struct.pack("<I", 1))
    # Angaben fuer die Mac-App: Pruefsumme und Lage des Modus im Abbild
    with open(NEU, "rb") as f:
        digest = hashlib.sha256()
        while block := f.read(8 * MB):
            digest.update(block)
        with mmap.mmap(f.fileno(), 0, prot=mmap.PROT_READ) as m:
            spot = m.find(MODUS, at * 512)
            assert spot > 0 and spot % 512 == 0 and m.find(MODUS, spot + 1) < 0, "Modus nicht eindeutig gefunden"
    NEU.replace(OUT)
    OUT.with_suffix(".json").write_text(json.dumps({"version": VERSION, "bytes": total * 512, "sha256": digest.hexdigest(), "modusOffset": spot}) + "\n")
    print(f"{OUT} fertig, Panel {VERSION}, Modus {MODE}, {total * 512 // MB} MB, Ramdisk {len(boot) // 1024} KB")


main()
