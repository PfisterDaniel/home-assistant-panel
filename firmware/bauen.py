#!/usr/bin/env python3
"""Firmware aus der eigenen Sicherung bauen: ohne Frameo und Adups, mit dem Launcher als Systemapp.

Aufruf: firmware/bauen.py [Zielordner]   (Vorgabe: firmware/out)
Veraendert nur Kopien der Images, nie das Backup und nie den Rahmen. Braucht e2fsprogs (brew).
"""
import hashlib, os, pathlib, re, shutil, subprocess, sys, tempfile

ROOT = pathlib.Path(__file__).resolve().parents[1]


def sicherung():
    """Ordner aus sichern.sh: PANEL_BACKUP oder die neueste Sicherung unter backup/."""
    if os.environ.get("PANEL_BACKUP"):
        return pathlib.Path(os.environ["PANEL_BACKUP"])
    alle = sorted(p.parent for p in (ROOT / "backup").glob("2*/SHA256SUMS") if (p.parent / "resource.img").exists())
    return alle[-1] if alle else sys.exit("Keine Sicherung unter backup/ gefunden. Zuerst firmware/sichern.sh ausführen.")


BACKUP = sicherung()
APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
SBIN = pathlib.Path("/opt/homebrew/opt/e2fsprogs/sbin")
OUT = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "firmware/out"
PKG = "de.lippert.wandpanel"
VERSION = (ROOT / "VERSION").read_text().strip()
PERMS = ["READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "ACCESS_COARSE_LOCATION"]
LABEL = b"u:object_r:system_file:s0\0"


def sha(p):
    with open(p, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


class Image:
    """ext4-Image ueber debugfs bearbeiten, ohne es einzuhaengen."""

    def __init__(self, name, tmp):
        source, self.path, self.tmp = BACKUP / f"{name}.img", OUT / f"{name}.img", tmp
        want = dict(reversed(l.split()) for l in (BACKUP / "SHA256SUMS").read_text().splitlines())
        if want.get(source.name, want.get("*" + source.name)) != sha(source):
            sys.exit(f"{source.name}: Pruefsumme des Backups stimmt nicht")
        subprocess.run(["cp", "-c", source, self.path], check=True)  # APFS-Klon

    def read(self, *cmds):
        return subprocess.run([SBIN / "debugfs", "-f", "-", self.path], input="\n".join(cmds), text=True, capture_output=True).stdout

    def write(self, *cmds):
        r = subprocess.run([SBIN / "debugfs", "-w", "-f", "-", self.path], input="\n".join(cmds), text=True, capture_output=True)
        bad = [l for l in r.stderr.splitlines() if not l.startswith("debugfs 1.")]
        if r.returncode or bad:
            sys.exit(f"debugfs: {bad}")

    def exists(self, path):
        return "Inode:" in self.read(f"stat {path}")

    def names(self, path):
        return [n for l in self.read(f"ls -p {path}").splitlines() if l.startswith("/") and (n := l.split("/")[5]) not in (".", "..", "")]

    def remove(self, path):
        if not self.exists(path):
            sys.exit(f"{path} fehlt im Image")
        if re.search(r"Type: directory", self.read(f"stat {path}")):
            for n in self.names(path):
                self.remove(f"{path}/{n}")
            self.write(f"rmdir {path}")
        else:
            self.write(f"rm {path}")

    def _own(self, path, mode, label):
        lab = self.tmp / "label"
        lab.write_bytes(label)
        self.write(f"sif {path} mode {mode}", f"sif {path} uid 0", f"sif {path} gid 0", f"ea_set -f {lab} {path} security.selinux")

    def mkdir(self, path):
        self.write(f"mkdir {path}")
        self._own(path, "040755", LABEL)

    def put(self, path, data, mode="0100644", label=LABEL):
        src = self.tmp / "datei"
        src.write_bytes(data)
        if self.exists(path):
            st = self.read(f"stat {path}")
            mode = "010" + re.search(r"Mode:\s+(\d+)", st)[1]
            label = re.search(r'"(u:object_r:\w+:s0)', self.read(f"ea_get {path} security.selinux"))[1].encode() + b"\0"
            self.write(f"rm {path}")
        self.write(f"write {src} {path}")
        self._own(path, mode, label)

    def get(self, path):
        dst = self.tmp / "lesen"
        dst.unlink(missing_ok=True)
        self.read(f"dump {path} {dst}")
        return dst.read_bytes()

    def check(self):
        # debugfs gibt ausgelagerte Attributbloecke geloeschter Dateien nicht frei, das holt e2fsck nach
        subprocess.run([SBIN / "e2fsck", "-fy", self.path], text=True, capture_output=True)
        r = subprocess.run([SBIN / "e2fsck", "-fn", self.path], text=True, capture_output=True)
        if r.returncode:
            sys.exit(f"{self.path.name}: Dateisystem fehlerhaft\n{r.stdout}")


def props(text, extra=()):
    """Eintraege von Frameo und Adups entfernen, eigene setzen."""
    lines = [l for l in text.splitlines() if not re.search(r"frameo|fota", l, re.I)]
    for key, value in extra:
        lines = [l for l in lines if not l.startswith(key + "=")] + [f"{key}={value}"]
    return ("\n".join(lines) + "\n").encode()


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as t:
        tmp = pathlib.Path(t)
        s = Image("system", tmp)
        for p in ("/priv-app/Frameo", "/app/FotaUpdate", "/app/RKUpdateService", "/app/DeviceTest", "/priv-app/StressTest"):
            s.remove(p)
        s.put("/build.prop", props(s.get("/build.prop").decode(), [
            ("ro.build.display.id", f"Home Assistant Wandpanel {VERSION}"), ("persist.sys.timezone", "Europe/Berlin"), ("ro.product.locale", "de-DE")]))
        for f in ("platform.xml", "privapp-permissions-platform.xml"):
            x = s.get(f"/etc/permissions/{f}").decode()
            x = re.sub(r"\s*<!--[^>]*ADUPS_FOTA[^>]*-->", "", x)
            x = re.sub(r'\s*<allow-in-power-save package="com\.adups[^>]*/>', "", x)
            x = re.sub(r'\s*<privapp-permissions package="com\.adups\.fota">.*?</privapp-permissions>', "", x, flags=re.S)
            s.put(f"/etc/permissions/{f}", x.encode())
        s.mkdir("/priv-app/Wandpanel")
        s.put("/priv-app/Wandpanel/Wandpanel.apk", APK.read_bytes())
        if not s.exists("/etc/default-permissions"):
            s.mkdir("/etc/default-permissions")
        grants = "".join(f'        <permission name="android.permission.{p}" fixed="false"/>\n' for p in PERMS)
        s.put(f"/etc/default-permissions/{PKG}.xml",
              f'<?xml version="1.0" encoding="utf-8"?>\n<exceptions>\n    <exception package="{PKG}">\n{grants}    </exception>\n</exceptions>\n'.encode())
        s.put("/media/bootanimation.zip", (ROOT / "firmware/boot/bootanimation.zip").read_bytes())
        s.check()
        v = Image("vendor", tmp)
        v.remove("/frameo")
        # Diese Datei wird zuletzt geladen. Ab Werk steht hier nur mtp, damit waere ADB nach der Installation aus
        v.put("/build.prop", props(v.get("/build.prop").decode(), [("persist.sys.usb.config", "mtp,adb")]))
        v.check()
    sums = "".join(f"{sha(OUT / n)}  {n}\n" for n in ("system.img", "vendor.img"))
    (OUT / "SHA256SUMS").write_text(sums)
    print(sums + f"Panel {VERSION} fertig in {OUT}")


main()
