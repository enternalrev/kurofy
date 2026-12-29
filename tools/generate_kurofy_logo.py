#!/usr/bin/env python3
"""Generate Kurofy Nothing-OS style app icons, launcher mipmaps, Logo.png, and Banner.png."""

import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

FG_DENSITIES = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}

BG_BLACK = (0, 0, 0, 255)
SURFACE_DARK = (16, 16, 18, 255)
WHITE = (255, 255, 255, 255)
MUTED_DOT = (52, 52, 58, 255)
NOTHING_RED = (215, 25, 33, 255)


def draw_kurofy_mark(
    draw: ImageDraw.ImageDraw,
    size: int,
    padding_ratio: float = 0.22,
    fg_color: tuple = WHITE,
    dot_color: tuple = NOTHING_RED,
):
    """Draw the geometric Kurofy 'K' + Nothing Red dot emblem."""
    pad = size * padding_ratio
    w = size - 2 * pad
    h = size - 2 * pad

    # Subtle dot-matrix ring in background
    cx, cy = size / 2.0, size / 2.0
    ring_r = size * 0.39
    dot_r = max(1.2, size * 0.011)
    import math
    for i in range(24):
        ang = (2 * math.pi * i) / 24.0
        dx = cx + ring_r * math.cos(ang)
        dy = cy + ring_r * math.sin(ang)
        draw.ellipse([dx - dot_r, dy - dot_r, dx + dot_r, dy + dot_r], fill=MUTED_DOT)

    # Geometric 'K' stem (left vertical bar with rounded ends)
    stem_x0 = pad + w * 0.14
    stem_x1 = pad + w * 0.30
    stem_y0 = pad + h * 0.10
    stem_y1 = pad + h * 0.90
    r_stem = (stem_x1 - stem_x0) / 2.0
    draw.rounded_rectangle([stem_x0, stem_y0, stem_x1, stem_y1], radius=r_stem, fill=fg_color)

    # Upper diagonal arm of 'K'
    mid_y = pad + h * 0.50
    arm_x_start = stem_x1 + w * 0.04
    arm_x_end = pad + w * 0.84
    top_y = pad + h * 0.12
    bot_y = pad + h * 0.88
    stroke = w * 0.15

    # Draw upper arm polygon
    draw.polygon([
        (arm_x_start, mid_y - stroke * 0.45),
        (arm_x_end - stroke * 0.5, top_y),
        (arm_x_end, top_y + stroke * 0.55),
        (arm_x_start + stroke * 0.45, mid_y + stroke * 0.35),
    ], fill=fg_color)

    # Draw lower arm polygon
    draw.polygon([
        (arm_x_start + stroke * 0.25, mid_y - stroke * 0.15),
        (arm_x_end, bot_y - stroke * 0.55),
        (arm_x_end - stroke * 0.5, bot_y),
        (arm_x_start, mid_y + stroke * 0.55),
    ], fill=fg_color)

    # Signature Nothing Red dot at the top-right / soundwave accent
    red_r = w * 0.095
    red_cx = pad + w * 0.82
    red_cy = pad + h * 0.50
    draw.ellipse([red_cx - red_r, red_cy - red_r, red_cx + red_r, red_cy + red_r], fill=dot_color)


def render_icon(
    size: int,
    round_mask: bool = False,
    transparent_bg: bool = False,
    pad_ratio: float = 0.20,
    fg_color: tuple = WHITE,
    dot_color: tuple = NOTHING_RED,
) -> Image.Image:
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0) if transparent_bg else BG_BLACK)
    draw = ImageDraw.Draw(img)
    if not transparent_bg:
        draw.rectangle([0, 0, size, size], fill=BG_BLACK)
    draw_kurofy_mark(draw, size, padding_ratio=pad_ratio, fg_color=fg_color, dot_color=dot_color)

    if round_mask and not transparent_bg:
        mask = Image.new("L", (size, size), 0)
        mdraw = ImageDraw.Draw(mask)
        mdraw.ellipse([0, 0, size, size], fill=255)
        out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out.paste(img, (0, 0), mask)
        return out
    return img


def main():
    # 1. Root Logo.png (1024x1024)
    logo = render_icon(1024, round_mask=False, transparent_bg=False, pad_ratio=0.18)
    logo.save(os.path.join(ROOT, "Logo.png"), "PNG")

    # 2. Root Banner.png (1600x600)
    banner = Image.new("RGBA", (1600, 600), BG_BLACK)
    bdraw = ImageDraw.Draw(banner)
    # Dot grid background
    for gx in range(40, 1600, 40):
        for gy in range(40, 600, 40):
            bdraw.ellipse([gx - 2, gy - 2, gx + 2, gy + 2], fill=(28, 28, 32, 255))
    icon_small = render_icon(320, round_mask=False, transparent_bg=True, pad_ratio=0.12)
    banner.paste(icon_small, (160, 140), icon_small)
    font_path = os.path.join(RES, "font", "doto_variable.ttf")
    sub_font_path = os.path.join(RES, "font", "space_mono_regular.ttf")
    try:
        title_font = ImageFont.truetype(font_path, 140)
        sub_font = ImageFont.truetype(sub_font_path, 34)
    except Exception:
        title_font = ImageFont.load_default()
        sub_font = ImageFont.load_default()
    bdraw.text((540, 190), "KUROFY", font=title_font, fill=WHITE)
    bdraw.text((548, 355), "NOTHING UI  •  LIQUID GLASS  •  HI-RES AUDIO", font=sub_font, fill=(160, 160, 168, 255))
    bdraw.ellipse([1165, 290, 1195, 320], fill=NOTHING_RED)
    banner.save(os.path.join(ROOT, "Banner.png"), "PNG")

    # 3. Mipmap launcher icons & monochrome foregrounds
    for density, px in DENSITIES.items():
        mdir = os.path.join(RES, f"mipmap-{density}")
        if not os.path.isdir(mdir):
            continue
        sq = render_icon(px, round_mask=False, transparent_bg=False, pad_ratio=0.18)
        sq.save(os.path.join(mdir, "ic_launcher.webp"), "WEBP", quality=95)
        rd = render_icon(px, round_mask=True, transparent_bg=False, pad_ratio=0.18)
        rd.save(os.path.join(mdir, "ic_launcher_round.webp"), "WEBP", quality=95)

        fg_px = FG_DENSITIES[density]
        for fname in os.listdir(mdir):
            if not fname.endswith("_foreground.png"):
                continue
            fpath = os.path.join(mdir, fname)
            if "cyan" in fname:
                fg_c, dot_c = (56, 189, 248, 255), WHITE
            elif "violet" in fname:
                fg_c, dot_c = (168, 85, 247, 255), WHITE
            elif "silver" in fname:
                fg_c, dot_c = (226, 232, 240, 255), NOTHING_RED
            elif "dark" in fname:
                fg_c, dot_c = WHITE, NOTHING_RED
            elif "glass" in fname and "clear" not in fname:
                fg_c, dot_c = (20, 20, 24, 255), NOTHING_RED
            else:
                fg_c, dot_c = WHITE, NOTHING_RED
            fg = render_icon(fg_px, round_mask=False, transparent_bg=True, pad_ratio=0.25, fg_color=fg_c, dot_color=dot_c)
            fg.save(fpath, "PNG")

    print("Generated Kurofy Logo.png, Banner.png, and mipmap icons successfully.")


if __name__ == "__main__":
    main()
