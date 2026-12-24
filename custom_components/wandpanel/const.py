"""Konstanten."""

DOMAIN = "wandpanel"
VERSION = "4.1.0"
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
