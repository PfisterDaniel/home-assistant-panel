"""Konstanten."""

DOMAIN = "wandpanel"
VERSION = "4.4.0"
PANEL_URL = "wandpanel"
STATIC_URL = "/wandpanel_static"
MAX_UPLOAD = 40 * 1024 * 1024
MAX_PIXELS = 120_000_000
IMAGE_SIZE = (1920, 1200)
THUMB_SIZE = (360, 360)
CODE_SECONDS = 600
CODE_ATTEMPTS = 5
ONLINE_SECONDS = 60
WAIT_SECONDS = 25  # so lange haelt ein Rahmen die Anfrage nach Neuigkeiten offen
SIGNAL_NEW = f"{DOMAIN}_new"
SIGNAL_UPDATE = f"{DOMAIN}_update"
ALARM_LEVELS = {"alarm": "alert", "warning": "alert", "info": "info"}  # Stufe und ihr uebliches Symbol
ALARM_ICONS = ["alert", "bell", "water", "fire", "smoke", "door", "window", "motion", "doorbell", "shield", "power", "temperature", "battery", "washer", "baby", "info"]
RELEASE_API = "https://api.github.com/repos/PfisterDaniel/home-assistant-panel/releases/latest"
APK_NAME = "Panel-Launcher.apk"
APK_MAX = 30 * 1024 * 1024
UPDATE_FROM = "4.2.0"  # ab hier aktualisiert sich der Launcher selbst
UPDATE_SECONDS = 300
GUEST_SECONDS = 900  # so lange gilt der QR-Code am Rahmen
GUEST_IMAGES = 50  # Bilder je QR-Code
INVITE_IMAGES = 200  # Bilder je Einladung und Tag
MIN_FREE = 1024 * 1024 * 1024  # darunter nimmt die Upload-Seite nichts an
