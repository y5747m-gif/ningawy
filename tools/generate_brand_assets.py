#!/usr/bin/env python3
"""Generate every FARES BLUR brand asset from the master logo artwork.

Source : assets/brand/logo-source.jpg   (1600x1600, glowing winged "F" on black)
Outputs:
  Web    assets/logo.png (transparent), favicons, apple-touch-icon,
         icon-192/512, og-image.jpg, manifest.webmanifest
  Android legacy launcher mipmaps (mdpi..xxxhdpi), adaptive-icon foreground
         (+ monochrome themed-icon layer), in-app splash logo drawable

Run:  python3 tools/generate_brand_assets.py [source.jpg]
Requires Pillow.

Palette sampled from the artwork (used across web + Android theme):
  void black #000000 · deep navy #0A44B8 · electric blue #2693FF
  sky glow #54C8FF · ice highlight #A5DCFF
"""

import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageOps

ROOT = Path(__file__).resolve().parent.parent
SRC = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "assets/brand/logo-source.jpg"

BLACK = (0, 0, 0)
PAD = 0.06  # padding around the bright artwork, as a fraction of its size


def bright_bbox(img: Image.Image, threshold: int = 20) -> tuple[int, int, int, int]:
    """Bounding box of all non-near-black pixels (computed at reduced size)."""
    small = img.convert("L").resize((400, 400), Image.BILINEAR)
    mask = small.point(lambda v: 255 if v > threshold else 0)
    box = mask.getbbox() or (0, 0, small.width, small.height)
    sx, sy = img.width / small.width, img.height / small.height
    return tuple(int(v * s) for v, s in zip(box, (sx, sy, sx, sy)))  # type: ignore[return-value]


def padded_crop(img: Image.Image, box, pad_frac: float) -> Image.Image:
    x0, y0, x1, y1 = box
    pad = int(max(x1 - x0, y1 - y0) * pad_frac)
    x0, y0 = max(0, x0 - pad), max(0, y0 - pad)
    x1, y1 = min(img.width, x1 + pad), min(img.height, y1 + pad)
    return img.crop((x0, y0, x1, y1))


def to_transparent(img_rgb: Image.Image) -> Image.Image:
    """Black -> transparent, keeping the blue glow (screen-style conversion).

    Alpha is feathered to zero at the crop borders so the rectangular crop
    edge never shows when the mark sits on a non-black background.
    """
    lum = img_rgb.convert("L").point(lambda v: max(0, min(255, int((v / 255) ** 0.62 * 255))))
    w, h = lum.size
    fade = max(8, int(min(w, h) * 0.10))
    ramp = [int(255 * (i / fade) ** 1.5) for i in range(fade)] + [255]
    edge = Image.new("L", (w, h), 255)
    ep = edge.load()
    for i in range(fade):
        v = ramp[i]
        for y in range(h):
            ep[i, y] = min(ep[i, y], v)
            ep[w - 1 - i, y] = min(ep[w - 1 - i, y], v)
        for x in range(w):
            ep[x, i] = min(ep[x, i], v)
            ep[x, h - 1 - i] = min(ep[x, h - 1 - i], v)
    alpha = Image.composite(lum, Image.new("L", lum.size, 0), edge)
    out = img_rgb.convert("RGBA")
    out.putalpha(alpha)
    return out


def fit_on_canvas(src: Image.Image, size: int, fill_w_frac: float) -> Image.Image:
    """Center `src` on a transparent square canvas; src spans fill_w_frac of it."""
    target_w = int(size * fill_w_frac)
    scale = target_w / src.width
    target_h = max(1, int(src.height * scale))
    resized = src.resize((target_w, target_h), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(resized, ((size - target_w) // 2, (size - target_h) // 2))
    return canvas


def opaque_icon(transparent_mark: Image.Image, size: int, fill_w_frac: float) -> Image.Image:
    """Full-bleed black square icon with the mark centered (legacy/web/PWA)."""
    canvas = Image.new("RGB", (size, size), BLACK)
    mark = fit_on_canvas(transparent_mark, size, fill_w_frac)
    canvas.paste(mark, (0, 0), mark)
    return canvas


def radial_glow(size: tuple[int, int], color, strength: int) -> Image.Image:
    """Soft radial RGB glow layer for the OG image background."""
    w, h = size
    glow = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(glow)
    d.ellipse([-w * 0.1, -h * 0.55, w * 0.75, h * 1.05], fill=strength)
    glow = glow.filter(ImageFilter.GaussianBlur(w * 0.08))
    layer = Image.new("RGB", size, color)
    return Image.composite(layer, Image.new("RGB", size, BLACK), glow)


def main() -> None:
    src = Image.open(SRC).convert("RGB")
    box = bright_bbox(src)
    print(f"source {src.size}, artwork bbox {box}")

    crop_rgb = padded_crop(src, box, PAD)
    mark = to_transparent(crop_rgb)

    assets = ROOT / "assets"
    assets.mkdir(exist_ok=True)

    # ---- Web: transparent master mark -------------------------------------
    logo_w = 1024
    logo = mark.resize((logo_w, int(mark.height * logo_w / mark.width)), Image.LANCZOS)
    logo.save(assets / "logo.png", optimize=True)
    # Small-weight copy for the site header / in-page marks (palette-quantized
    # so the page header does not ship a ~120 KB glow gradient at 46 px).
    small_mark = logo.resize((320, int(logo.height * 320 / logo.width)), Image.LANCZOS)
    small_mark.quantize(colors=256, method=Image.FASTOCTREE).save(
        assets / "logo-mark.png", optimize=True
    )

    # ---- Web: favicons / touch / PWA icons --------------------------------
    icon_sizes = {
        "favicon-16.png": 16,
        "favicon-32.png": 32,
        "favicon-48.png": 48,
        "apple-touch-icon.png": 180,
        "icon-192.png": 192,
        "icon-512.png": 512,
    }
    for name, size in icon_sizes.items():
        opaque_icon(mark, size, 0.84).save(assets / name, optimize=True)

    multi = ROOT / "assets" / "favicon.ico"
    multi_img = opaque_icon(mark, 48, 0.84)
    multi_img.save(multi, sizes=[(16, 16), (32, 32), (48, 48)])

    # ---- Web: Open Graph image 1200x630 -----------------------------------
    # Opaque black crop on a black canvas (exactly like the source artwork),
    # with the navy glow screen-blended over everything so no crop edge shows.
    og = Image.new("RGB", (1200, 630), BLACK)
    og_crop = crop_rgb.resize((820, int(crop_rgb.height * 820 / crop_rgb.width)), Image.LANCZOS)
    og.paste(og_crop, ((1200 - og_crop.width) // 2, (630 - og_crop.height) // 2))
    glow = radial_glow((1200, 630), (4, 26, 82), 150).point(lambda v: int(v * 0.5))
    og = ImageChops.screen(og, glow)
    og.save(assets / "og-image.jpg", quality=88)

    # ---- Android: legacy launcher icons (pre-adaptive fallbacks) ----------
    res = ROOT / "app/src/main/res"
    density_icons = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, size in density_icons.items():
        out_dir = res / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        icon = opaque_icon(mark, size, 0.86)
        icon.save(out_dir / "ic_launcher.png", optimize=True)
        icon.save(out_dir / "ic_launcher_round.png", optimize=True)

    # ---- Android: adaptive-icon foreground + monochrome -------------------
    # 108dp canvas, content must live in the central 66dp safe zone.
    fg_dir = res / "drawable-xxxhdpi"
    fg_dir.mkdir(parents=True, exist_ok=True)
    foreground = fit_on_canvas(mark, 432, 0.62)
    foreground.save(fg_dir / "ic_launcher_foreground.png", optimize=True)

    mono_alpha = foreground.getchannel("A").point(
        lambda v: 0 if v < 46 else max(0, min(255, int(((v - 46) / 209) ** 0.7 * 255)))
    )
    mono = Image.new("RGBA", foreground.size, (255, 255, 255, 0))
    mono.putalpha(mono_alpha)
    mono.save(fg_dir / "ic_launcher_foreground_mono.png", optimize=True)

    # ---- Android: in-app splash logo --------------------------------------
    splash_dir = res / "drawable-nodpi"
    splash_dir.mkdir(parents=True, exist_ok=True)
    splash = mark.resize((768, int(mark.height * 768 / mark.width)), Image.LANCZOS)
    splash.save(splash_dir / "logo_splash.png", optimize=True)

    print("generated web + android brand assets")


if __name__ == "__main__":
    main()
