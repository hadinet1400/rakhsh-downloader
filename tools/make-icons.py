#!/usr/bin/env python3
"""Builds every launcher icon from one square artwork file.

    python3 tools/make-icons.py artwork.jpg

The artwork is cut out of its white background by colour, so the soft drop shadow does
not end up inside the icon. The mark is then placed on a white plate per density, on a
transparent foreground for the adaptive icon, and on a 512 px store icon.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"

# Densities and the legacy icon size each one needs.
LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def cut_out(path: Path) -> Image.Image:
    """Returns the coloured mark on transparency, trimmed to its own edges."""
    src = Image.open(path).convert("RGB").filter(ImageFilter.GaussianBlur(1.1))
    w, h = src.size
    px = src.load()

    alpha = Image.new("L", (w, h), 0)
    ap = alpha.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            mx, mn = max(r, g, b), min(r, g, b)
            if mx == 0:
                continue
            # The mark is either saturated (teal) or dark (navy); the soft shadow is neither.
            sat = (mx - mn) / mx
            lum = 0.299 * r + 0.587 * g + 0.114 * b
            by_dark = (190.0 - lum) / 70.0
            by_sat = (sat - 0.35) / 0.25
            a = max(0.0, min(1.0, max(by_dark, by_sat)))
            ap[x, y] = int(a * 255)

    alpha = alpha.filter(ImageFilter.MinFilter(3))  # drop the speckles JPEG leaves behind
    alpha = alpha.filter(ImageFilter.GaussianBlur(1.0))
    box = alpha.point(lambda v: 255 if v > 40 else 0).getbbox()
    if box is None:
        raise SystemExit("no coloured mark found in the artwork")

    art = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dst = art.load()
    for y in range(box[1], box[3]):
        for x in range(box[0], box[2]):
            a = ap[x, y]
            if a == 0:
                continue
            r, g, b = px[x, y]
            # The edges were blended with white; undo that so no pale halo survives.
            f = a / 255
            r = max(0, min(255, round((r - 255 * (1 - f)) / f)))
            g = max(0, min(255, round((g - 255 * (1 - f)) / f)))
            b = max(0, min(255, round((b - 255 * (1 - f)) / f)))
            dst[x, y] = (r, g, b, a)

    return art.crop(box)


def scale_to(art: Image.Image, size: int) -> Image.Image:
    w, h = art.size
    scale = size / max(w, h)
    return art.resize((max(1, round(w * scale)), max(1, round(h * scale))), Image.LANCZOS)


def on_plate(art: Image.Image, canvas: int, mark_ratio: float, radius_ratio: float) -> Image.Image:
    """White rounded plate with the mark centred at `mark_ratio` of the canvas."""
    plate = Image.new("RGBA", (canvas, canvas), (255, 255, 255, 0))
    draw = ImageDraw.Draw(plate)
    r = round(canvas * radius_ratio)
    draw.rounded_rectangle((0, 0, canvas - 1, canvas - 1), radius=r, fill=(255, 255, 255, 255))

    mark = scale_to(art, round(canvas * mark_ratio))
    plate.alpha_composite(
        mark,
        ((canvas - mark.size[0]) // 2, (canvas - mark.size[1]) // 2),
    )
    return plate


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    art = cut_out(Path(sys.argv[1]))

    # Adaptive foreground: transparent, mark inside the 66 dp safe zone of 108 dp.
    foreground = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    mark = scale_to(art, 254)
    foreground.alpha_composite(mark, ((432 - mark.size[0]) // 2, (432 - mark.size[1]) // 2))
    foreground.save(RES / "drawable-nodpi/ic_launcher_art.png", optimize=True)

    # Store icon: the white plate is part of the art there.
    on_plate(art, 512, 0.69, 0.155).save(
        RES / "drawable-nodpi/ic_launcher_store.png", optimize=True
    )

    for density, size in LEGACY.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        square = on_plate(art, size, 0.68, 0.22)
        square.save(folder / "ic_launcher.png", optimize=True)

        circle = Image.new("RGBA", (size, size), (255, 255, 255, 0))
        ImageDraw.Draw(circle).ellipse((0, 0, size - 1, size - 1), fill=(255, 255, 255, 255))
        round_mark = scale_to(art, round(size * 0.62))
        circle.alpha_composite(round_mark, ((size - round_mark.size[0]) // 2,
                                            (size - round_mark.size[1]) // 2))
        circle.save(folder / "ic_launcher_round.png", optimize=True)

    print("icons written from", sys.argv[1], "mark size", art.size)


if __name__ == "__main__":
    main()
