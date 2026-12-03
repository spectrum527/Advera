#!/usr/bin/env python3
"""Shared deterministic Machinera blue-slate + Advera arcane pixel-art primitives."""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Iterable, Tuple

from PIL import Image

RGBA = Tuple[int, int, int, int]

# Canonical Machinera industrial blue-slate + Advera arcane palette
PAL = {
    "outline": (24, 30, 38, 255),
    "border_dark": (36, 44, 54, 255),
    "shadow_deep": (44, 52, 64, 255),
    "slot_dark": (57, 66, 79, 255),
    "slate_dark": (91, 102, 116, 255),
    "slate_mid": (114, 125, 139, 255),
    "slate_light": (148, 159, 173, 255),
    "panel_face": (176, 185, 196, 255),
    "panel_hi": (194, 202, 212, 255),
    "bevel_hi": (214, 222, 230, 255),
    "bevel_white": (236, 241, 246, 255),
    "lcd_bg": (19, 30, 40, 255),
    "lcd_border": (10, 16, 22, 255),
    # Advera 4-fluid arcane accents
    "inorg_hi": (182, 238, 255, 255),
    "inorg_mid": (88, 196, 232, 255),     # 0xFF58C4E8
    "inorg_lo": (34, 118, 164, 255),
    "inorg_deep": (18, 62, 96, 255),
    "org_hi": (162, 250, 196, 255),
    "org_mid": (56, 212, 120, 255),       # 0xFF38D478
    "org_lo": (24, 132, 68, 255),
    "org_deep": (12, 70, 38, 255),
    "unst_hi": (255, 162, 216, 255),
    "unst_mid": (212, 56, 140, 255),      # 0xFFD4388C
    "unst_lo": (136, 24, 86, 255),
    "unst_deep": (72, 12, 48, 255),
    "spring_hi": (208, 255, 248, 255),
    "spring_mid": (120, 232, 216, 255),   # 0xFF78E8D8
    "spring_lo": (54, 162, 152, 255),
    "spring_deep": (26, 92, 88, 255),
    # Industrial accents
    "gold_hi": (255, 236, 128, 255),
    "gold_mid": (236, 184, 52, 255),
    "gold_dark": (146, 98, 20, 255),
    "copper_hi": (236, 164, 108, 255),
    "copper_mid": (192, 112, 58, 255),
    "copper_dark": (118, 62, 28, 255),
    "red_hi": (255, 112, 92, 255),
    "red_mid": (224, 56, 48, 255),
    "red_dark": (118, 24, 26, 255),
    "orange_hi": (255, 204, 96, 255),
    "orange_mid": (248, 134, 34, 255),
    "orange_dark": (156, 68, 18, 255),
    "violet_hi": (204, 148, 255, 255),
    "violet_mid": (132, 72, 214, 255),
    "violet_dark": (62, 28, 114, 255),
    "terracotta_hi": (198, 142, 112, 255),
    "terracotta_mid": (156, 98, 72, 255),
    "terracotta_dark": (96, 56, 38, 255),
    "transparent": (0, 0, 0, 0),
}


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(v))))


def lerp_color(c1: RGBA, c2: RGBA, t: float) -> RGBA:
    t = max(0.0, min(1.0, t))
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
        clamp(c1[3] + (c2[3] - c1[3]) * t),
    )


def shade(c: RGBA, factor: float) -> RGBA:
    return (
        clamp(c[0] * factor),
        clamp(c[1] * factor),
        clamp(c[2] * factor),
        c[3],
    )


def det_hash(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFFFF) / float(0x1000000)


def px(img: Image.Image, x: int, y: int, color: RGBA) -> None:
    if 0 <= x < img.width and 0 <= y < img.height:
        if color[3] == 255:
            img.putpixel((x, y), color)
        elif color[3] > 0:
            bg = img.getpixel((x, y))
            a = color[3] / 255.0
            ba = bg[3] / 255.0
            out_a = a + ba * (1.0 - a)
            if out_a <= 0:
                return
            r = (color[0] * a + bg[0] * ba * (1.0 - a)) / out_a
            g = (color[1] * a + bg[1] * ba * (1.0 - a)) / out_a
            b = (color[2] * a + bg[2] * ba * (1.0 - a)) / out_a
            img.putpixel((x, y), (clamp(r), clamp(g), clamp(b), clamp(out_a * 255)))


def fill_rect(img: Image.Image, x: int, y: int, w: int, h: int, color: RGBA) -> None:
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px(img, xx, yy, color)


def draw_rect_border(img: Image.Image, x: int, y: int, w: int, h: int, color: RGBA) -> None:
    for xx in range(x, x + w):
        px(img, xx, y, color)
        px(img, xx, y + h - 1, color)
    for yy in range(y, y + h):
        px(img, x, yy, color)
        px(img, x + w - 1, yy, color)


def make_casing_tile(
    base: RGBA = PAL["slate_mid"],
    hi: RGBA = PAL["bevel_hi"],
    lo: RGBA = PAL["slot_dark"],
    seed: int = 1,
    rivets: bool = True,
    accent: RGBA | None = None,
) -> Image.Image:
    """Create a 16x16 Machinera-style beveled industrial metal block face."""
    img = Image.new("RGBA", (16, 16), base)
    for y in range(16):
        row_shift = -4 if (y % 2 == 0) else 3
        for x in range(16):
            h = (det_hash(x, y, seed) - 0.5) * 14 + row_shift
            img.putpixel(
                (x, y),
                (clamp(base[0] + h), clamp(base[1] + h), clamp(base[2] + h + 2), 255),
            )
    draw_rect_border(img, 0, 0, 16, 16, PAL["border_dark"])
    for i in range(1, 15):
        px(img, i, 1, hi)
        px(img, 1, i, hi)
        px(img, i, 14, lo)
        px(img, 14, i, lo)
    px(img, 1, 1, PAL["bevel_white"])
    px(img, 14, 1, base)
    px(img, 1, 14, base)
    px(img, 14, 14, PAL["shadow_deep"])

    if rivets:
        for rx, ry in [(2, 2), (13, 2), (2, 13), (13, 13)]:
            px(img, rx, ry, PAL["shadow_deep"])
            if rx < 8 and ry < 8:
                px(img, rx + 1, ry + 1, PAL["slate_light"])

    if accent is not None:
        for x in range(4, 12):
            px(img, x, 2, accent)
            px(img, x, 13, shade(accent, 0.7))

    return img


def make_bevel_box(
    img: Image.Image,
    x: int,
    y: int,
    w: int,
    h: int,
    fill: RGBA = PAL["slate_mid"],
    raised: bool = True,
    hi: RGBA = PAL["bevel_hi"],
    lo: RGBA = PAL["slot_dark"],
    outer: RGBA | None = None,
) -> None:
    if outer is not None:
        draw_rect_border(img, x, y, w, h, outer)
        x += 1
        y += 1
        w -= 2
        h -= 2
    fill_rect(img, x, y, w, h, fill)
    tl = hi if raised else lo
    br = lo if raised else hi
    for xx in range(x, x + w - 1):
        px(img, xx, y, tl)
    for yy in range(y, y + h - 1):
        px(img, x, yy, tl)
    for xx in range(x + 1, x + w):
        px(img, xx, y + h - 1, br)
    for yy in range(y + 1, y + h):
        px(img, x + w - 1, yy, br)
    mid = lerp_color(tl, br, 0.5)
    px(img, x + w - 1, y, mid)
    px(img, x, y + h - 1, mid)


def draw_gui_panel(
    w: int,
    h: int,
    seed: int = 10,
    accent: RGBA | None = PAL["inorg_mid"],
) -> Image.Image:
    """Create a 256x256 RGBA canvas with a Machinera blue-slate panel at (0,0,w,h)."""
    canvas = Image.new("RGBA", (256, 256), PAL["transparent"])
    fill_rect(canvas, 1, 0, w - 2, h, PAL["outline"])
    fill_rect(canvas, 0, 1, w, h - 2, PAL["outline"])
    draw_rect_border(canvas, 1, 1, w - 2, h - 2, PAL["border_dark"])
    for yy in range(2, h - 2):
        grad = 1.04 - 0.08 * (yy / max(1, h))
        band = 3 if (yy % 2 == 0) else -2
        for xx in range(2, w - 2):
            noise = (det_hash(xx, yy, seed) - 0.5) * 4
            canvas.putpixel(
                (xx, yy),
                (
                    clamp(PAL["panel_face"][0] * grad + band + noise),
                    clamp(PAL["panel_face"][1] * grad + band + noise),
                    clamp(PAL["panel_face"][2] * grad + band + noise + 2),
                    255,
                ),
            )
    for xx in range(2, w - 2):
        px(canvas, xx, 2, PAL["bevel_white"])
        px(canvas, xx, 3, PAL["bevel_hi"])
        px(canvas, xx, h - 3, PAL["slot_dark"])
        px(canvas, xx, h - 4, PAL["slate_dark"])
    for yy in range(2, h - 2):
        px(canvas, 2, yy, PAL["bevel_white"])
        px(canvas, 3, yy, PAL["bevel_hi"])
        px(canvas, w - 3, yy, PAL["slot_dark"])
        px(canvas, w - 4, yy, PAL["slate_dark"])

    for cx, cy in [(4, 4), (w - 6, 4), (4, h - 6), (w - 6, h - 6)]:
        px(canvas, cx, cy, PAL["bevel_white"])
        px(canvas, cx + 1, cy, PAL["slate_dark"])
        px(canvas, cx, cy + 1, PAL["slate_dark"])
        px(canvas, cx + 1, cy + 1, PAL["border_dark"])

    if accent is not None:
        for xx in range(8, w - 8):
            px(canvas, xx, 15, shade(accent, 0.65))
            if xx % 4 == 0:
                px(canvas, xx, 15, accent)

    return canvas


def draw_slot(
    img: Image.Image,
    x: int,
    y: int,
    rim_accent: RGBA | None = None,
    w: int = 18,
    h: int = 18,
) -> None:
    if rim_accent is not None:
        draw_rect_border(img, x - 1, y - 1, w + 2, h + 2, rim_accent)
    make_bevel_box(
        img, x, y, w, h,
        fill=PAL["slate_mid"],
        raised=False,
        hi=PAL["bevel_hi"],
        lo=PAL["slot_dark"],
    )
    px(img, x, y, PAL["border_dark"])


def draw_player_inventory(img: Image.Image, top_left_item_x: int, top_left_item_y: int) -> None:
    sx = top_left_item_x - 1
    sy = top_left_item_y - 1
    make_bevel_box(
        img, sx - 2, sy - 2, 166, 78,
        fill=PAL["panel_face"], raised=False, hi=PAL["bevel_hi"], lo=PAL["slate_dark"],
    )
    for row in range(3):
        for col in range(9):
            draw_slot(img, sx + col * 18, sy + row * 18)
    for col in range(9):
        draw_slot(img, sx + col * 18, sy + 58)


def draw_lcd(
    img: Image.Image,
    x: int,
    y: int,
    w: int,
    h: int,
    accent: RGBA | None = PAL["inorg_lo"],
) -> None:
    make_bevel_box(
        img, x, y, w, h,
        fill=PAL["lcd_bg"],
        raised=False,
        hi=PAL["bevel_hi"],
        lo=PAL["border_dark"],
    )
    draw_rect_border(img, x + 1, y + 1, w - 2, h - 2, PAL["lcd_border"])
    for yy in range(y + 2, y + h - 2, 2):
        for xx in range(x + 2, x + w - 2):
            px(img, xx, yy, (14, 34, 46, 255))
    if accent is not None:
        for dx in range(3):
            px(img, x + 2 + dx, y + 2, accent)
            px(img, x + w - 3 - dx, y + 2, accent)
            px(img, x + 2 + dx, y + h - 3, accent)
            px(img, x + w - 3 - dx, y + h - 3, accent)


def draw_tank_frame(img: Image.Image, x: int, y: int, w: int, h: int, accent: RGBA = PAL["inorg_mid"]) -> None:
    make_bevel_box(img, x, y, w, h, fill=PAL["lcd_bg"], raised=False, hi=PAL["bevel_hi"], lo=PAL["border_dark"])
    draw_rect_border(img, x + 1, y + 1, w - 2, h - 2, PAL["lcd_border"])
    inner_x, inner_y, inner_w, inner_h = x + 2, y + 2, w - 4, h - 4
    for yy in range(inner_y, inner_y + inner_h):
        px(img, inner_x + 1, yy, (26, 48, 60, 255))
    for i in range(1, 10):
        ty = inner_y + int(inner_h * i / 10)
        tick_w = 4 if i == 5 else 2
        for dx in range(tick_w):
            px(img, inner_x + inner_w - 1 - dx, ty, shade(accent, 0.72))


def draw_tank_overlay_sprite(img: Image.Image, x: int, y: int, w: int, h: int) -> None:
    for yy in range(y, y + h):
        px(img, x + 1, yy, (220, 245, 255, 70))
        if w >= 12:
            px(img, x + 2, yy, (220, 245, 255, 32))
    for i in range(1, 10):
        ty = y + int(h * i / 10)
        tick_w = 5 if i == 5 else 3
        col = (140, 255, 225, 220) if i == 5 else (80, 210, 190, 170)
        for dx in range(tick_w):
            px(img, x + w - 1 - dx, ty, col)


def draw_bar_frame(img: Image.Image, x: int, y: int, w: int, h: int, vertical: bool = True) -> None:
    make_bevel_box(img, x, y, w, h, fill=PAL["lcd_bg"], raised=False, hi=PAL["bevel_hi"], lo=PAL["border_dark"])
    draw_rect_border(img, x + 1, y + 1, w - 2, h - 2, PAL["lcd_border"])
    if vertical:
        for sy in range(y + 5, y + h - 3, 5):
            for xx in range(x + 2, x + w - 2):
                px(img, xx, sy, (28, 42, 56, 255))
    else:
        for sx in range(x + 5, x + w - 3, 5):
            for yy in range(y + 2, y + h - 2):
                px(img, sx, yy, (28, 42, 56, 255))


def draw_bar_fill(
    img: Image.Image,
    x: int,
    y: int,
    w: int,
    h: int,
    c_hi: RGBA,
    c_mid: RGBA,
    c_lo: RGBA,
    vertical: bool = True,
) -> None:
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            if vertical:
                t = abs((xx - x) - (w - 1) / 2.0) / max(1.0, (w - 1) / 2.0)
                seg = (yy - y) % 5 == 4
            else:
                t = abs((yy - y) - (h - 1) / 2.0) / max(1.0, (h - 1) / 2.0)
                seg = (xx - x) % 5 == 4
            base = lerp_color(c_hi, c_mid, t)
            px(img, xx, yy, c_lo if seg else base)


def draw_arrow_24x15(
    img: Image.Image,
    x: int,
    y: int,
    fill_color: RGBA,
    hi_color: RGBA,
    border_color: RGBA = PAL["outline"],
) -> None:
    mask = set()
    for yy in range(4, 11):
        for xx in range(1, 15):
            mask.add((xx, yy))
    for step in range(8):
        xx = 15 + step
        for yy in range(step, 15 - step):
            if 0 <= yy < 15:
                mask.add((xx, yy))
    for xx, yy in mask:
        is_edge = any((xx + dx, yy + dy) not in mask for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)])
        if is_edge:
            px(img, x + xx, y + yy, border_color)
        else:
            t = max(0.0, min(1.0, (yy - 2) / 11.0))
            px(img, x + xx, y + yy, lerp_color(hi_color, fill_color, t))


def draw_button_box(
    img: Image.Image,
    x: int,
    y: int,
    w: int,
    h: int,
    fill: RGBA = PAL["slate_light"],
    accent: RGBA | None = None,
    pressed: bool = False,
) -> None:
    make_bevel_box(
        img, x, y, w, h,
        fill=fill,
        raised=not pressed,
        hi=PAL["bevel_white"] if not pressed else PAL["slot_dark"],
        lo=PAL["slot_dark"] if not pressed else PAL["bevel_hi"],
        outer=PAL["border_dark"],
    )
    if accent is not None:
        for xx in range(x + 3, x + w - 3):
            px(img, xx, y + h - 3, accent)


def draw_bolt_14x14(img: Image.Image, x: int, y: int, lit: bool) -> None:
    pattern = [
        "......##......",
        ".....###......",
        "....####......",
        "...#####......",
        "..######......",
        ".###########..",
        ".##########...",
        ".....#####....",
        "....#####.....",
        "...#####......",
        "..####........",
        "..###.........",
        ".##...........",
        ".#............",
    ]
    c_hi = (255, 245, 130, 255) if lit else PAL["slate_light"]
    c_lo = (245, 132, 24, 255) if lit else PAL["slot_dark"]
    for yy, row in enumerate(pattern):
        for xx, ch in enumerate(row):
            if ch == "#":
                px(img, x + xx, y + yy, lerp_color(c_hi, c_lo, yy / 13.0))


def draw_flame_14x14(img: Image.Image, x: int, y: int, lit: bool) -> None:
    pattern = [
        "......##......",
        ".....###......",
        "....####......",
        "...#####..#...",
        "..######.##...",
        ".###########..",
        ".###########..",
        ".####oo#####..",
        ".###oooo####..",
        ".###oooo####..",
        "..##oooo###...",
        "..###oo####...",
        "...#######....",
        "....#####.....",
    ]
    c_outer = PAL["orange_mid"] if lit else PAL["slot_dark"]
    c_inner = PAL["gold_hi"] if lit else PAL["slate_dark"]
    for yy, row in enumerate(pattern):
        for xx, ch in enumerate(row):
            if ch == "#":
                px(img, x + xx, y + yy, shade(c_outer, 0.8 + 0.3 * (1 - yy / 14.0)))
            elif ch == "o":
                px(img, x + xx, y + yy, c_inner)


def draw_sun_14x14(img: Image.Image, x: int, y: int, lit: bool = True) -> None:
    c_core = (255, 248, 175, 255) if lit else PAL["slate_dark"]
    c_mid = (255, 198, 48, 255) if lit else PAL["slot_dark"]
    c_ray = (255, 162, 24, 255) if lit else PAL["border_dark"]
    cx, cy = 6.5, 6.5
    for yy in range(14):
        for xx in range(14):
            d = math.hypot(xx - cx, yy - cy)
            if d <= 2.3:
                px(img, x + xx, y + yy, c_core)
            elif d <= 4.0:
                px(img, x + xx, y + yy, c_mid)
    for rx, ry in [
        (6, 0), (7, 0), (6, 1), (7, 1),
        (6, 12), (7, 12), (6, 13), (7, 13),
        (0, 6), (0, 7), (1, 6), (1, 7),
        (12, 6), (12, 7), (13, 6), (13, 7),
        (2, 2), (11, 2), (2, 11), (11, 11),
    ]:
        px(img, x + rx, y + ry, c_ray)


def draw_blocked_sky_14x14(img: Image.Image, x: int, y: int) -> None:
    draw_rect_border(img, x + 1, y + 1, 12, 12, PAL["red_dark"])
    for i in range(3, 11):
        px(img, x + i, y + i, PAL["red_mid"])
        px(img, x + 13 - i, y + i, PAL["red_mid"])


def draw_resonance_orb_14x14(img: Image.Image, x: int, y: int, left: RGBA, right: RGBA, ring: RGBA) -> None:
    cx, cy = 6.5, 6.5
    for yy in range(14):
        for xx in range(14):
            d = math.hypot(xx - cx, yy - cy)
            if 4.6 < d <= 5.8:
                px(img, x + xx, y + yy, ring)
            elif d <= 4.6:
                c = left if xx < 7 else right
                if d < 2.0:
                    c = lerp_color(c, (255, 255, 255, 255), 0.55)
                px(img, x + xx, y + yy, c)


def add_item_outline(img: Image.Image, outline_col: RGBA = PAL["outline"]) -> Image.Image:
    out = img.copy()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if img.getpixel((x, y))[3] == 0:
                for dx, dy in [(-1, 0), (1, 0), (0, -1), (0, 1)]:
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < w and 0 <= ny < h and img.getpixel((nx, ny))[3] >= 128:
                        out.putpixel((x, y), outline_col)
                        break
    return out


def save_png(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG", optimize=True)


def save_mcmeta(path: Path, frametime: int = 2, interpolate: bool = True, frames: Iterable[int] | None = None) -> None:
    anim: dict = {"frametime": frametime}
    if interpolate:
        anim["interpolate"] = True
    if frames is not None:
        anim["frames"] = list(frames)
    mcmeta_path = Path(str(path) + ".mcmeta")
    mcmeta_path.parent.mkdir(parents=True, exist_ok=True)
    mcmeta_path.write_text(json.dumps({"animation": anim}, indent=2) + "\n", encoding="utf-8")
