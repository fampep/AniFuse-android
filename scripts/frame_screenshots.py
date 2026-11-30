#!/usr/bin/env python3
# Copyright 2026 fampep
# Licensed under the Apache License, Version 2.0. See the LICENSE file.

"""Frame raw screenshots with Google's Pixel 8 device art.

Raw captures live in docs/screenshots/raw/. This writes:

  - docs/screenshots/*.png          transparent framed phones (README)
  - site/assets/screens/*.png       16:9 cinematic stages for anikitty.moe

Bezel files download when this runs; they are not committed. Android Studio
device art is not for Play Store listings.
"""

from __future__ import annotations

import argparse
import re
import sys
import urllib.request
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "docs" / "screenshots" / "raw"
OUT = ROOT / "docs" / "screenshots"
SITE_SCREENS = ROOT / "site" / "assets" / "screens"
CACHE = Path.home() / ".cache" / "anikitty-device-art" / "pixel_8"

ART_BASE = (
    "https://raw.githubusercontent.com/JetBrains/android/master/"
    "artwork/resources/device-art-resources/pixel_8"
)
ART_FILES = ("back.webp", "mask.webp", "layout")

# Pixel 3-button / gesture bar height at 1440-wide captures (approx).
DEFAULT_NAV_CROP = 168
# Render device art at 2× then downscale — kills stair-stepped bezels.
SUPERSAMPLE = 2
STAGE_SIZE = (1920, 1080)


def fetch_art() -> None:
    CACHE.mkdir(parents=True, exist_ok=True)
    for name in ART_FILES:
        dest = CACHE / name
        if dest.exists() and dest.stat().st_size > 0:
            continue
        url = f"{ART_BASE}/{name}"
        print(f"download {url}")
        urllib.request.urlretrieve(url, dest)


def parse_layout(text: str) -> tuple[int, int, int, int, int, int]:
    """Return frame width, height, screen x, y, screen width, screen height."""
    frame_w = int(re.search(r"layouts\s*\{\s*portrait\s*\{\s*width\s+(\d+)", text).group(1))
    frame_h = int(
        re.search(r"layouts\s*\{\s*portrait\s*\{\s*width\s+\d+\s*height\s+(\d+)", text).group(1)
    )
    screen_w = int(re.search(r"display\s*\{\s*width\s+(\d+)", text).group(1))
    screen_h = int(re.search(r"display\s*\{\s*width\s+\d+\s*height\s+(\d+)", text).group(1))
    device = re.search(r"name\s+device\s+x\s+(\d+)\s+y\s+(\d+)", text)
    if device is None:
        raise SystemExit("pixel 8 layout has no device inset")
    return frame_w, frame_h, int(device.group(1)), int(device.group(2)), screen_w, screen_h


def scale_box(
    box: tuple[int, int, int, int, int, int], factor: int
) -> tuple[int, int, int, int, int, int]:
    return tuple(v * factor for v in box)  # type: ignore[return-value]


def prepare_shot(
    shot: Image.Image, screen_w: int, screen_h: int, nav_crop: int
) -> Image.Image:
    """Drop system nav, top-align cover-crop to device display aspect."""
    rgba = shot.convert("RGBA")
    w, h = rgba.size
    crop = max(0, min(nav_crop, h // 8))
    if crop:
        rgba = rgba.crop((0, 0, w, h - crop))
        w, h = rgba.size
    target_aspect = screen_w / screen_h
    current = w / h
    if current > target_aspect:
        new_w = int(round(h * target_aspect))
        left = (w - new_w) // 2
        rgba = rgba.crop((left, 0, left + new_w, h))
    else:
        new_h = int(round(w / target_aspect))
        rgba = rgba.crop((0, 0, w, new_h))
    return rgba.resize((screen_w, screen_h), Image.Resampling.LANCZOS)


def frame_screen(shot: Image.Image, art: dict, nav_crop: int) -> Image.Image:
    frame_w, frame_h, sx, sy, screen_w, screen_h = art["box"]
    back: Image.Image = art["back"]
    mask: Image.Image = art["mask"]
    screen = prepare_shot(shot, screen_w, screen_h, nav_crop)
    phone = Image.new("RGBA", (frame_w, frame_h), (0, 0, 0, 0))
    phone.alpha_composite(back, (0, 0))
    phone.paste(screen, (sx, sy), screen)
    mask_layer = Image.new("RGBA", phone.size, (0, 0, 0, 0))
    mask_layer.paste(mask, (sx, sy), mask)
    phone.alpha_composite(mask_layer)
    return phone


def with_shadow(phone: Image.Image) -> Image.Image:
    pad_x, pad_y = 72, 96
    alpha = phone.getchannel("A").point(lambda a: int(a * 0.5))
    black = Image.new("RGBA", phone.size, (0, 0, 0, 255))
    black.putalpha(alpha)
    soft = black.filter(ImageFilter.GaussianBlur(34))
    hard = black.filter(ImageFilter.GaussianBlur(8))
    canvas = Image.new(
        "RGBA",
        (phone.width + pad_x * 2, phone.height + pad_y * 2),
        (0, 0, 0, 0),
    )
    canvas.alpha_composite(soft, (pad_x, pad_y + 36))
    canvas.alpha_composite(hard, (pad_x, pad_y + 18))
    canvas.alpha_composite(phone, (pad_x, pad_y))
    return canvas


def downscale(img: Image.Image, factor: int) -> Image.Image:
    if factor <= 1:
        return img
    w = max(1, img.width // factor)
    h = max(1, img.height // factor)
    return img.resize((w, h), Image.Resampling.LANCZOS)


def make_stage(phone: Image.Image, size: tuple[int, int] = STAGE_SIZE) -> Image.Image:
    """Place the full framed phone on a cinematic 16:9 stage."""
    sw, sh = size
    stage = Image.new("RGBA", (sw, sh), (5, 7, 11, 255))
    draw = ImageDraw.Draw(stage, "RGBA")

    # Soft radial glow behind the device (orange brand, desaturated).
    glow = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    gdraw = ImageDraw.Draw(glow, "RGBA")
    cx, cy = sw // 2, int(sh * 0.52)
    for i, alpha in ((0, 55), (1, 28), (2, 12)):
        rx = int(sw * (0.22 + i * 0.12))
        ry = int(sh * (0.38 + i * 0.14))
        gdraw.ellipse(
            (cx - rx, cy - ry, cx + rx, cy + ry),
            fill=(249, 115, 22, alpha),
        )
    glow = glow.filter(ImageFilter.GaussianBlur(48))
    stage.alpha_composite(glow)

    # Subtle floor gradient.
    floor = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    fdraw = ImageDraw.Draw(floor, "RGBA")
    for y in range(int(sh * 0.55), sh):
        t = (y - sh * 0.55) / (sh * 0.45)
        a = int(40 * t * t)
        fdraw.line([(0, y), (sw, y)], fill=(255, 255, 255, a))
    stage.alpha_composite(floor)

    # Fit phone large — product-shot scale, never crop the device.
    max_w = int(sw * 0.48)
    max_h = int(sh * 0.94)
    scale = min(max_w / phone.width, max_h / phone.height)
    pw = max(1, int(phone.width * scale))
    ph = max(1, int(phone.height * scale))
    scaled = phone.resize((pw, ph), Image.Resampling.LANCZOS)
    px = (sw - pw) // 2
    py = max(12, (sh - ph) // 2)

    # Contact shadow under the phone.
    shadow = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    sdraw = ImageDraw.Draw(shadow, "RGBA")
    ellipse_w = int(pw * 0.72)
    ellipse_h = max(18, int(ph * 0.035))
    ex = px + (pw - ellipse_w) // 2
    ey = py + ph - ellipse_h // 2
    sdraw.ellipse((ex, ey, ex + ellipse_w, ey + ellipse_h), fill=(0, 0, 0, 140))
    shadow = shadow.filter(ImageFilter.GaussianBlur(22))
    stage.alpha_composite(shadow)
    stage.alpha_composite(scaled, (px, py))

    # Soft vignette.
    vignette = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    vdraw = ImageDraw.Draw(vignette, "RGBA")
    for i in range(6):
        inset = i * 28
        alpha = 10 + i * 8
        vdraw.rectangle(
            (inset, inset, sw - 1 - inset, sh - 1 - inset),
            outline=(0, 0, 0, alpha),
            width=28,
        )
    vignette = vignette.filter(ImageFilter.GaussianBlur(18))
    stage.alpha_composite(vignette)

    # Hairline frame so cards feel intentional on the site.
    draw.rounded_rectangle(
        (1, 1, sw - 2, sh - 2),
        radius=28,
        outline=(255, 255, 255, 28),
        width=2,
    )
    return stage.convert("RGBA")


def load_art(supersample: int) -> dict:
    fetch_art()
    box = parse_layout((CACHE / "layout").read_text())
    hi = scale_box(box, supersample)
    back = Image.open(CACHE / "back.webp").convert("RGBA")
    mask = Image.open(CACHE / "mask.webp").convert("RGBA")
    if supersample > 1:
        bw, bh = hi[0], hi[1]
        sw, sh = hi[4], hi[5]
        back = back.resize((bw, bh), Image.Resampling.LANCZOS)
        mask = mask.resize((sw, sh), Image.Resampling.LANCZOS)
    return {"box": hi, "back": back, "mask": mask}


def process_one(
    path: Path, art: dict, nav_crop: int, supersample: int
) -> tuple[Image.Image, Image.Image]:
    phone_hi = frame_screen(Image.open(path), art, nav_crop)
    phone = with_shadow(downscale(phone_hi, supersample))
    stage = make_stage(phone)
    return phone, stage


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--nav-crop",
        type=int,
        default=DEFAULT_NAV_CROP,
        help="pixels to crop from raw bottom (system nav)",
    )
    parser.add_argument(
        "--supersample",
        type=int,
        default=SUPERSAMPLE,
        help="render scale before downscale (2 = crisp bezels)",
    )
    parser.add_argument(
        "--skip-site",
        action="store_true",
        help="only write docs/screenshots framed phones",
    )
    args = parser.parse_args(argv)

    if not RAW.is_dir():
        print(f"missing {RAW}", file=sys.stderr)
        return 1
    shots = sorted(RAW.glob("*.png"))
    if not shots:
        print(f"no png files in {RAW}", file=sys.stderr)
        return 1

    art = load_art(max(1, args.supersample))
    if not args.skip_site:
        SITE_SCREENS.mkdir(parents=True, exist_ok=True)

    for path in shots:
        phone, stage = process_one(path, art, args.nav_crop, max(1, args.supersample))
        dest = OUT / path.name
        phone.save(dest, "PNG", optimize=True)
        print(f"framed {dest.relative_to(ROOT)} ({phone.size[0]}x{phone.size[1]})")
        if not args.skip_site:
            site_dest = SITE_SCREENS / path.name
            # Flatten onto near-black so browsers don't checkerboard.
            flat = Image.new("RGB", stage.size, (5, 7, 11))
            flat.paste(stage, mask=stage.split()[-1])
            flat.save(site_dest, "PNG", optimize=True)
            print(
                f"stage  {site_dest.relative_to(ROOT)} ({flat.size[0]}x{flat.size[1]})"
            )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
