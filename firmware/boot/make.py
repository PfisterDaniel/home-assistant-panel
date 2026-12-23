"""Erzeugt bootanimation.zip und logo.bmp fuer den Rahmen. Aufruf: make.py ZIEL (braucht Pillow)."""
import io, struct, sys, zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE, OUT = Path(__file__).parent, Path(sys.argv[1])
BG, TRACK, BLUE, LIGHT = (17, 17, 17), (52, 56, 60), (24, 188, 242), (150, 226, 250)
W, H, FPS = 640, 480, 15
FILL_SECONDS = 20  # gemessen: Animation laeuft beim Start rund 20 s
BAR = (110, 420, 530, 432)

base = Image.new("RGB", (W, H), BG)
logo = Image.open(HERE / "logo.png").convert("RGBA").resize((260, 260), Image.LANCZOS)
base.paste(logo, ((W - 260) // 2, 10), logo)
font = ImageFont.truetype(str(HERE / "Roboto-Regular.woff2"), 48)
ImageDraw.Draw(base).text((W // 2, 335), "Home Assistant", font=font, fill=(240, 240, 240), anchor="mm")


def frame(progress, shine=None):
    """Balken vierfach vergroessert zeichnen, damit die Rundungen glatt sind."""
    x0, y0, x1, y1 = BAR
    w, h = (x1 - x0) * 4, (y1 - y0) * 4
    bar = Image.new("RGB", (w, h), BG)
    d = ImageDraw.Draw(bar)
    d.rounded_rectangle((0, 0, w - 1, h - 1), h // 2, fill=TRACK)
    if progress > 0:
        fill = max(h, int(w * progress))
        color = Image.new("RGB", (w, h), BLUE)
        if shine is not None:
            c = ImageDraw.Draw(color)
            mid = int(shine * (fill + 400)) - 200
            for i in range(200, 0, -4):
                t = 1 - i / 200
                c.rectangle((mid - i, 0, mid + i, h), fill=tuple(int(a + (b - a) * t) for a, b in zip(BLUE, LIGHT)))
        mask = Image.new("L", (w, h), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, fill - 1, h - 1), h // 2, fill=255)
        bar.paste(color, (0, 0), mask)
    img = base.copy()
    img.paste(bar.resize((x1 - x0, y1 - y0), Image.LANCZOS), (x0, y0))
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    n, period = FILL_SECONDS * FPS, 2 * FPS
    ease = lambda t: 0.95 * (1 - (1 - t) ** 1.6)
    parts = [
        [frame(ease(i / (n - 1)), i % period / period) for i in range(n)],  # fuellen
        [frame(0.95, i / period) for i in range(period)],  # warten, falls der Start laenger dauert
        [frame(0.95 + 0.05 * i / 4) for i in range(1, 5)] + [frame(1)] * 3,  # Abschluss, laeuft immer zu Ende
    ]
    # p = bricht ab, sobald Android fertig ist, c = wird immer ganz gezeigt
    desc = f"{W} {H} {FPS}\n" + "".join(f"{k} 0 part{i} #111111\n" for i, k in enumerate(("p 1", "p 0", "c 1"))) + "\n"
    with zipfile.ZipFile(OUT / "bootanimation.zip", "w", zipfile.ZIP_STORED) as z:  # Android verlangt unkomprimiert
        z.writestr("desc.txt", desc)
        for p, frames in enumerate(parts):
            for i, f in enumerate(frames):
                b = io.BytesIO()
                f.save(b, "PNG", optimize=True)
                z.writestr(f"part{p}/{i:04d}.png", b.getvalue())

    # Startlogo: Aufbau wie das Original (800x1280, 8 Bit, 255 Farben, unkomprimiert), im Uhrzeigersinn gedreht
    screen = Image.new("RGB", (1280, 800), BG)
    screen.paste(frame(0), ((1280 - W) // 2, (800 - H) // 2))
    screen.save(OUT / "vorschau.png")
    pal = screen.transpose(Image.ROTATE_270).quantize(255, dither=Image.Dither.NONE)
    rgb = (pal.getpalette() + [0] * 765)[:765]
    table = b"".join(bytes((rgb[i * 3 + 2], rgb[i * 3 + 1], rgb[i * 3], 0)) for i in range(255))
    pixels = pal.transpose(Image.FLIP_TOP_BOTTOM).tobytes() + b"\0\0"
    data = 54 + len(table)
    header = struct.pack("<2sIHHI", b"BM", data + len(pixels), 0, 0, data)
    header += struct.pack("<IiiHHIIiiII", 40, 800, 1280, 1, 8, 0, len(pixels), 3779, 3779, 255, 255)
    (OUT / "logo.bmp").write_bytes(header + table + pixels)


main()
