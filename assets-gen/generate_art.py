#!/usr/bin/env python3
"""Deterministic procedural pixel-art and GUI generator for Advera (avera).

Generates:
  - 4 fluid cells (reusing exact 140px Machinera casing + recoloring 40px window)
  - 4 bucket_contents overlays (reusing exact 24px Machinera distilled_water mask)
  - 4 animated world fluid strips (16x512 still + 32x1024 flow + .mcmeta)
  - 10 machine block texture sets (front, front_lit, side, top, bottom = 50 PNGs)
  - 17 standalone item sprites (dust, bomb, 4 molds, 11 BOSS seals)
  - 10 GUI textures (256x256 RGBA) rendered directly from gui_coordinates.json
  - assets/SOURCES.md registering every asset file under assets/ (CC BY-SA 4.0)
"""

from __future__ import annotations

import argparse
import json
import math
import os
from datetime import date
from pathlib import Path
from typing import Dict, List, Tuple

from PIL import Image

from art_lib import (
    PAL,
    RGBA,
    add_item_outline,
    clamp,
    det_hash,
    draw_arrow_24x15,
    draw_bar_fill,
    draw_bar_frame,
    draw_blocked_sky_14x14,
    draw_bolt_14x14,
    draw_button_box,
    draw_flame_14x14,
    draw_gui_panel,
    draw_lcd,
    draw_player_inventory,
    draw_rect_border,
    draw_resonance_orb_14x14,
    draw_slot,
    draw_sun_14x14,
    draw_tank_frame,
    draw_tank_overlay_sprite,
    fill_rect,
    lerp_color,
    make_bevel_box,
    make_casing_tile,
    px,
    save_mcmeta,
    save_png,
    shade,
)

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent
ASSETS_ROOT = REPO_ROOT / "assets"
MOD_ASSETS = ASSETS_ROOT / "avera"
TEX_ROOT = MOD_ASSETS / "textures"
GUI_COORDS_PATH = SCRIPT_DIR / "gui_coordinates.json"

MHERA_REPO = Path(os.environ.get("AVERA_MHERA_REPO", str(REPO_ROOT.parent / "Machinera")))
MHERA_CELL_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "cell" / "fluid_cell.png"
MHERA_WINDOW_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "cell" / "fluid_cell_window.png"
MHERA_BUCKET_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "bucket_contents" / "distilled_water.png"

# Exact ARGB fluid palettes: (deep, low, mid [canonical], hi, sparkle)
FLUID_PALETTES: Dict[str, Tuple[RGBA, RGBA, RGBA, RGBA, RGBA]] = {
    "inorganic_mana": (
        (20, 74, 114, 255),
        (42, 134, 184, 255),
        (88, 196, 232, 255),   # 0xFF58C4E8
        (166, 232, 252, 255),
        (232, 252, 255, 255),
    ),
    "organic_mana": (
        (14, 78, 44, 255),
        (28, 148, 78, 255),
        (56, 212, 120, 255),   # 0xFF38D478
        (144, 246, 184, 255),
        (224, 255, 236, 255),
    ),
    "unstable_mana": (
        (78, 14, 52, 255),
        (148, 28, 94, 255),
        (212, 56, 140, 255),   # 0xFFD4388C
        (252, 144, 206, 255),
        (255, 224, 244, 255),
    ),
    "healing_hot_spring": (
        (26, 98, 94, 255),
        (64, 174, 164, 255),
        (120, 232, 216, 255),  # 0xFF78E8D8
        (192, 252, 244, 255),
        (240, 255, 252, 255),
    ),
}

MACHINES = [
    "solar_mana_converter",
    "thermal_mana_converter",
    "mana_fluid_generator",
    "mold_press",
    "mana_caster",
    "mana_assembler",
    "high_voltage_executioner",
    "mana_quencher",
    "mana_bomb_maker",
    "mana_enchantment_upgrader",
]

MHERA_DERIVED_PATHS = {
    f"assets/avera/textures/item/{fl}_cell.png" for fl in FLUID_PALETTES
} | {
    f"assets/avera/textures/item/bucket_contents/{fl}.png" for fl in FLUID_PALETTES
}


# =============================================================================
# 1. FLUID CELLS & BUCKET CONTENTS (EXACT MACHINERA PIXEL-MASK REUSE)
# =============================================================================

def generate_fluid_cells() -> None:
    if not MHERA_CELL_TEMPLATE.is_file() or not MHERA_WINDOW_TEMPLATE.is_file():
        raise FileNotFoundError(
            f"Machinera cell templates missing at {MHERA_CELL_TEMPLATE} / {MHERA_WINDOW_TEMPLATE}"
        )
    casing = Image.open(MHERA_CELL_TEMPLATE).convert("RGBA")
    win_mask = Image.open(MHERA_WINDOW_TEMPLATE).convert("RGBA")

    sparkle_coords = {
        "inorganic_mana": [(7, 4), (8, 8), (6, 11)],
        "organic_mana": [(6, 5), (8, 7), (7, 10)],
        "unstable_mana": [(7, 3), (8, 6), (6, 9), (8, 11)],
        "healing_hot_spring": [(6, 4), (7, 6), (8, 9), (7, 11)],
    }

    for fluid_id, (c_deep, c_lo, c_mid, c_hi, c_spark) in FLUID_PALETTES.items():
        img = casing.copy()
        sparks = set(sparkle_coords[fluid_id])
        for y in range(16):
            for x in range(16):
                if win_mask.getpixel((x, y))[3] > 0:
                    # 4-tone cylinder shading across x in [6..9] and vertical gradient y in [3..12]
                    if (x, y) in sparks:
                        col = c_spark
                    else:
                        if x == 6:
                            base = c_hi if y <= 7 else c_mid
                        elif x == 7:
                            base = c_mid if y <= 9 else c_lo
                        elif x == 8:
                            base = c_mid if y <= 5 else c_lo
                        else:  # x == 9
                            base = c_lo if y <= 6 else c_deep
                        # Slight vertical depth + meniscus top highlight at y == 3
                        if y == 3:
                            base = lerp_color(base, c_hi, 0.55)
                        elif y == 12:
                            base = lerp_color(base, c_deep, 0.45)
                        col = base
                    img.putpixel((x, y), col)
        save_png(img, TEX_ROOT / "item" / f"{fluid_id}_cell.png")


def generate_bucket_contents() -> None:
    if not MHERA_BUCKET_TEMPLATE.is_file():
        raise FileNotFoundError(f"Machinera bucket template missing at {MHERA_BUCKET_TEMPLATE}")
    template = Image.open(MHERA_BUCKET_TEMPLATE).convert("RGBA")

    for fluid_id, (c_deep, c_lo, c_mid, c_hi, c_spark) in FLUID_PALETTES.items():
        img = Image.new("RGBA", (16, 16), PAL["transparent"])
        for y in range(16):
            for x in range(16):
                alpha = template.getpixel((x, y))[3]
                if alpha > 0:
                    # Meniscus curve shading across x in [3..12], y in [3..5] (24px)
                    nx = (x - 3) / 9.0
                    ny = (y - 3) / 2.0
                    if y == 3 and 5 <= x <= 9:
                        col = c_hi
                    elif y == 4 and x in (5, 6):
                        col = c_spark
                    elif ny < 0.45:
                        col = lerp_color(c_hi, c_mid, abs(nx - 0.35) * 1.4)
                    elif ny < 0.8:
                        col = lerp_color(c_mid, c_lo, abs(nx - 0.5) * 1.6)
                    else:
                        col = lerp_color(c_lo, c_deep, abs(nx - 0.5) * 1.4)
                    img.putpixel((x, y), (col[0], col[1], col[2], alpha))
        save_png(img, TEX_ROOT / "item" / "bucket_contents" / f"{fluid_id}.png")


# =============================================================================
# 2. ANIMATED WORLD FLUID STRIPS (16x512 STILL, 32x1024 FLOW + .MCMETA)
# =============================================================================

def generate_world_fluids() -> None:
    frames = 32
    fluid_profiles = {
        "inorganic_mana": (11, "crystal", 232, 2),
        "organic_mana": (23, "cellular", 226, 2),
        "unstable_mana": (37, "plasma", 242, 1),
        "healing_hot_spring": (53, "steam", 216, 3),
    }

    for fluid_id, (seed, style, alpha_val, frametime) in fluid_profiles.items():
        # Still strip: 16 x (16 * 32) = 16 x 512
        still = Image.new("RGBA", (16, 16 * frames), PAL["transparent"])
        for f in range(frames):
            phase = 2.0 * math.pi * f / frames
            for y in range(16):
                for x in range(16):
                    ux = 2.0 * math.pi * x / 16.0
                    uy = 2.0 * math.pi * y / 16.0
                    if style == "crystal":
                        w = (
                            0.5 * math.sin(ux + uy + phase)
                            + 0.35 * math.cos(ux - uy - phase)
                            + 0.15 * math.sin(2.0 * ux + phase)
                        )
                    elif style == "cellular":
                        w = (
                            0.55 * math.sin(ux + math.sin(uy + phase) + phase)
                            + 0.45 * math.cos(uy - ux * 0.5 - phase)
                        )
                    elif style == "plasma":
                        w = (
                            0.45 * math.sin(2.0 * ux + uy + 2.0 * phase)
                            + 0.35 * math.cos(ux - 2.0 * uy - phase)
                            + 0.20 * math.sin(3.0 * (ux + uy) - 2.0 * phase)
                        )
                    else:  # steam rings
                        dx = min(abs(x - 8), 16 - abs(x - 8))
                        dy = min(abs(y - 8), 16 - abs(y - 8))
                        r = math.hypot(dx, dy)
                        w = 0.6 * math.sin(r * 1.15 - phase) + 0.4 * math.cos(ux + uy + phase)

                    n = (det_hash(x, y, seed) - 0.5) * 0.16
                    lum = clamp(210 + (w + n) * 42, 155, 255)
                    # Subtle sparkle highlights for plasma/crystal/spring
                    if style == "plasma" and w > 0.78:
                        lum = 255
                    elif style == "steam" and w > 0.72:
                        lum = 252
                    still.putpixel((x, f * 16 + y), (lum, lum, clamp(lum + 3), alpha_val))

        still_path = TEX_ROOT / "block" / "fluid" / f"{fluid_id}_still.png"
        save_png(still, still_path)
        save_mcmeta(still_path, frametime=frametime, interpolate=True)

        # Flow strip: 32 x (32 * 32) = 32 x 1024
        flow = Image.new("RGBA", (32, 32 * frames), PAL["transparent"])
        for f in range(frames):
            phase = 2.0 * math.pi * f / frames
            shift_y = f  # Smooth downward flow: 1 pixel per frame across 32 frames
            for y in range(32):
                sy = (y - shift_y) % 32
                uy = 2.0 * math.pi * sy / 32.0
                for x in range(32):
                    ux = 2.0 * math.pi * x / 32.0
                    streak = (
                        0.50 * math.sin(2.0 * ux + math.sin(uy) * 1.2)
                        + 0.35 * math.cos(ux - 2.0 * uy + phase)
                        + 0.15 * math.sin(4.0 * ux + uy)
                    )
                    if style == "plasma":
                        streak += 0.25 * math.sin(3.0 * ux - 3.0 * uy + 2.0 * phase)
                    elif style == "steam":
                        streak = 0.7 * streak + 0.3 * math.sin(2.0 * uy - phase)
                    n = (det_hash(x, sy, seed + 100) - 0.5) * 0.14
                    lum = clamp(206 + (streak + n) * 44, 150, 255)
                    flow.putpixel((x, f * 32 + y), (lum, lum, clamp(lum + 3), alpha_val))

        flow_path = TEX_ROOT / "block" / "fluid" / f"{fluid_id}_flow.png"
        save_png(flow, flow_path)
        save_mcmeta(flow_path, frametime=1, interpolate=True)


# =============================================================================
# 3. 10 MACHINE BLOCK TEXTURES (front, front_lit, side, top, bottom)
# =============================================================================

def draw_dual_gauge_front(
    img: Image.Image,
    left_col: RGBA,
    right_col: RGBA,
    core_col: RGBA,
    lit: bool,
) -> None:
    make_bevel_box(img, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False, hi=PAL["slate_light"], lo=PAL["border_dark"])
    # Left fluid column
    for yy in range(5, 11):
        px(img, 5, yy, left_col if lit else shade(left_col, 0.55))
    # Right fluid column
    for yy in range(5, 11):
        px(img, 10, yy, right_col if lit else shade(right_col, 0.55))
    # Central core
    c = core_col if lit else shade(core_col, 0.45)
    fill_rect(img, 7, 6, 2, 4, c)
    if lit:
        px(img, 7, 7, PAL["bevel_white"])


def draw_heat_port_face(img: Image.Image, lit: bool) -> None:
    """Draw an Era-ecosystem recessed beveled copper-square heat input port on a 16x16 casing."""
    # Metallic bezel ring (2..13) preserving bright corner mounting pins
    for i in range(3, 13):
        px(img, i, 2, PAL["border_dark"])
        px(img, i, 13, PAL["border_dark"])
        px(img, 2, i, PAL["border_dark"])
        px(img, 13, i, PAL["border_dark"])
    for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px(img, cx, cy, PAL["slate_light"])

    # Deep recessed socket well (3..12) and inner dark bronze collar (4..11)
    fill_rect(img, 3, 3, 10, 10, PAL["outline"])
    bronze_deep = (54, 24, 14, 255)
    fill_rect(img, 4, 4, 8, 8, bronze_deep)

    if not lit:
        # 6x6 beveled copper conductor plate (5..10)
        fill_rect(img, 5, 5, 6, 6, PAL["copper_mid"])
        for i in range(5, 10):
            px(img, i, 5, PAL["copper_hi"])
            px(img, 5, i, PAL["copper_hi"])
        for i in range(5, 11):
            px(img, i, 10, PAL["copper_dark"])
            px(img, 10, i, PAL["copper_dark"])
        # Top-left specular highlight and bottom-right inner shadow corner
        px(img, 6, 6, (250, 202, 156, 255))
        px(img, 7, 6, PAL["copper_hi"])
        px(img, 6, 7, PAL["copper_hi"])
        px(img, 9, 9, (88, 42, 20, 255))
    else:
        # Active incandescent concentric heat core matching Era heat-port glow
        amber_edge = (132, 68, 20, 255)
        for i in range(5, 11):
            px(img, i, 4, amber_edge)
            px(img, i, 11, amber_edge)
            px(img, 4, i, amber_edge)
            px(img, 11, i, amber_edge)
        fill_rect(img, 5, 5, 6, 6, (234, 82, 22, 255))
        fill_rect(img, 6, 6, 4, 4, (255, 158, 36, 255))
        fill_rect(img, 7, 7, 2, 2, PAL["gold_hi"])


def generate_machine_blocks() -> None:
    bdir = TEX_ROOT / "block"

    def save_machine(name: str, front: Image.Image, front_lit: Image.Image, side: Image.Image, top: Image.Image, bottom: Image.Image) -> None:
        save_png(front, bdir / f"{name}_front.png")
        save_png(front_lit, bdir / f"{name}_front_lit.png")
        save_png(side, bdir / f"{name}_side.png")
        save_png(top, bdir / f"{name}_top.png")
        save_png(bottom, bdir / f"{name}_bottom.png")

    # 1. solar_mana_converter
    side = make_casing_tile(seed=101, accent=PAL["inorg_mid"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=102)
    top = make_casing_tile(seed=103)
    make_bevel_box(top, 2, 2, 12, 12, fill=(24, 52, 92, 255), raised=False, hi=PAL["bevel_hi"], lo=PAL["border_dark"])
    for xx in range(3, 13):
        for yy in range(3, 13):
            if xx in (7, 8) or yy in (7, 8):
                px(top, xx, yy, PAL["inorg_mid"])
            elif (xx + yy) % 2 == 0:
                px(top, xx, yy, (36, 86, 144, 255))
    px(top, 7, 7, PAL["gold_hi"])
    px(top, 8, 8, PAL["inorg_hi"])
    front = make_casing_tile(seed=104)
    draw_dual_gauge_front(front, PAL["inorg_mid"], PAL["org_mid"], PAL["gold_mid"], lit=False)
    front_lit = make_casing_tile(seed=104)
    draw_dual_gauge_front(front_lit, PAL["inorg_hi"], PAL["org_hi"], PAL["gold_hi"], lit=True)
    save_machine("solar_mana_converter", front, front_lit, side, top, bottom)

    # 2. thermal_mana_converter (copper heat-input ports on horizontal non-front sides; louver exhaust cap on top)
    side = make_casing_tile(seed=111, rivets=False)
    draw_heat_port_face(side, lit=False)
    side_lit = make_casing_tile(seed=111, rivets=False)
    draw_heat_port_face(side_lit, lit=True)
    top = make_casing_tile(seed=112, accent=PAL["copper_mid"])
    make_bevel_box(top, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False, hi=PAL["slate_light"], lo=PAL["border_dark"])
    for yy in (4, 6, 8, 10):
        for xx in range(5, 11):
            px(top, xx, yy, PAL["slate_light"] if yy in (4, 8) else PAL["slate_mid"])
        px(top, 4, yy, PAL["copper_dark"])
        px(top, 11, yy, PAL["copper_dark"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=113)
    front = make_casing_tile(seed=114)
    draw_dual_gauge_front(front, PAL["inorg_mid"], PAL["org_mid"], PAL["orange_mid"], lit=False)
    front_lit = make_casing_tile(seed=114)
    draw_dual_gauge_front(front_lit, PAL["inorg_hi"], PAL["org_hi"], PAL["orange_hi"], lit=True)
    for xx in (5, 6, 9, 10):
        px(front_lit, xx, 12, PAL["orange_mid"])
    save_machine("thermal_mana_converter", front, front_lit, side, top, bottom)
    save_png(side_lit, bdir / "thermal_mana_converter_side_lit.png")

    # 3. mana_fluid_generator
    side = make_casing_tile(seed=121, accent=PAL["org_mid"])
    for yy in range(4, 12):
        px(side, 5, yy, PAL["inorg_lo"])
        px(side, 10, yy, PAL["org_lo"])
    top = make_casing_tile(seed=122)
    make_bevel_box(top, 4, 4, 8, 8, fill=PAL["lcd_bg"], raised=False)
    fill_rect(top, 6, 6, 4, 4, PAL["inorg_mid"])
    px(top, 7, 7, PAL["org_hi"])
    px(top, 8, 8, PAL["inorg_hi"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=123)
    front = make_casing_tile(seed=124)
    draw_dual_gauge_front(front, PAL["inorg_mid"], PAL["org_mid"], PAL["spring_mid"], lit=False)
    front_lit = make_casing_tile(seed=124)
    draw_dual_gauge_front(front_lit, PAL["inorg_hi"], PAL["org_hi"], PAL["spring_hi"], lit=True)
    px(front_lit, 7, 5, PAL["inorg_hi"])
    px(front_lit, 8, 10, PAL["org_hi"])
    save_machine("mana_fluid_generator", front, front_lit, side, top, bottom)

    # 4. mold_press
    side = make_casing_tile(seed=131, accent=PAL["terracotta_mid"])
    top = make_casing_tile(seed=132)
    make_bevel_box(top, 4, 4, 8, 8, fill=PAL["terracotta_mid"], raised=True, hi=PAL["terracotta_hi"], lo=PAL["terracotta_dark"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=133)
    for lit in (False, True):
        f = make_casing_tile(seed=134)
        make_bevel_box(f, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
        # Press upper jaw & lower clay bed
        fill_rect(f, 4, 4, 8, 3, PAL["slate_light"])
        fill_rect(f, 4, 10, 8, 2, PAL["terracotta_mid"])
        # Piston shaft + LED
        fill_rect(f, 7, 7, 2, 3, PAL["gold_hi"] if lit else PAL["slate_dark"])
        px(f, 12, 2, PAL["org_hi"] if lit else PAL["red_dark"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("mold_press", front, front_lit, side, top, bottom)

    # 5. mana_caster
    side = make_casing_tile(seed=141, accent=PAL["inorg_mid"])
    fill_rect(side, 6, 4, 4, 8, PAL["slot_dark"])
    fill_rect(side, 7, 5, 2, 6, PAL["inorg_lo"])
    top = make_casing_tile(seed=142)
    make_bevel_box(top, 3, 3, 10, 10, fill=PAL["shadow_deep"], raised=False)
    fill_rect(top, 5, 5, 6, 6, PAL["inorg_mid"])
    fill_rect(top, 6, 6, 4, 4, PAL["orange_mid"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=143)
    for lit in (False, True):
        f = make_casing_tile(seed=144)
        make_bevel_box(f, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
        # Crucible cavity
        fill_rect(f, 5, 5, 6, 6, PAL["inorg_hi"] if lit else PAL["inorg_deep"])
        fill_rect(f, 6, 6, 4, 4, PAL["orange_hi"] if lit else PAL["terracotta_dark"])
        px(f, 4, 4, PAL["inorg_mid"])
        px(f, 11, 4, PAL["org_mid"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("mana_caster", front, front_lit, side, top, bottom)

    # 6. mana_assembler
    side = make_casing_tile(seed=151, accent=PAL["org_mid"])
    top = make_casing_tile(seed=152)
    make_bevel_box(top, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
    for i in range(4, 12, 2):
        px(top, i, 7, PAL["inorg_mid"])
        px(top, 7, i, PAL["org_mid"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=153)
    for lit in (False, True):
        f = make_casing_tile(seed=154)
        make_bevel_box(f, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
        # Blueprint crosshair & assembly beams
        for xx in range(5, 11):
            px(f, xx, 8, PAL["inorg_hi"] if lit else PAL["inorg_lo"])
        for yy in range(5, 11):
            px(f, 8, yy, PAL["org_hi"] if lit else PAL["org_lo"])
        fill_rect(f, 7, 7, 2, 2, PAL["bevel_white"] if lit else PAL["slate_mid"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("mana_assembler", front, front_lit, side, top, bottom)

    # 7. high_voltage_executioner
    side = make_casing_tile(base=PAL["slate_dark"], seed=161)
    # HV hazard stripe band at bottom of side
    for xx in range(2, 14):
        px(side, xx, 12, PAL["gold_mid"] if (xx // 2) % 2 == 0 else PAL["outline"])
        px(side, xx, 13, PAL["gold_mid"] if ((xx + 1) // 2) % 2 == 0 else PAL["outline"])
    top = make_casing_tile(base=PAL["slate_dark"], seed=162)
    # Tesla arc emitter grid on top!
    make_bevel_box(top, 2, 2, 12, 12, fill=PAL["lcd_bg"], raised=False)
    for gx, gy in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        fill_rect(top, gx - 1, gy - 1, 3, 3, PAL["copper_mid"])
        px(top, gx, gy, PAL["inorg_hi"])
    fill_rect(top, 7, 7, 2, 2, PAL["gold_hi"])
    bottom = make_casing_tile(base=PAL["slot_dark"], seed=163)
    for lit in (False, True):
        f = make_casing_tile(base=PAL["slate_dark"], seed=164)
        make_bevel_box(f, 3, 3, 10, 9, fill=PAL["lcd_bg"], raised=False)
        # Electric arc zig-zag
        arc_col = PAL["inorg_hi"] if lit else PAL["slate_light"]
        for ax, ay in [(5, 5), (6, 6), (7, 6), (8, 7), (9, 8), (10, 9), (8, 5), (7, 8)]:
            px(f, ax, ay, arc_col)
        if lit:
            px(f, 7, 7, PAL["gold_hi"])
            px(f, 8, 6, PAL["bevel_white"])
        for xx in range(2, 14):
            px(f, xx, 13, PAL["gold_mid"] if (xx // 2) % 2 == 0 else PAL["outline"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("high_voltage_executioner", front, front_lit, side, top, bottom)

    # 8. mana_quencher (EV tier: dark steel + iridium white trim + arcane sword bath)
    side = make_casing_tile(base=PAL["slot_dark"], hi=PAL["bevel_white"], lo=PAL["outline"], seed=171, accent=PAL["violet_mid"])
    top = make_casing_tile(base=PAL["slot_dark"], hi=PAL["bevel_white"], lo=PAL["outline"], seed=172)
    make_bevel_box(top, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
    fill_rect(top, 5, 5, 6, 6, PAL["inorg_lo"])
    fill_rect(top, 6, 6, 4, 4, PAL["violet_hi"])
    bottom = make_casing_tile(base=PAL["shadow_deep"], seed=173)
    for lit in (False, True):
        f = make_casing_tile(base=PAL["slot_dark"], hi=PAL["bevel_white"], lo=PAL["outline"], seed=174)
        make_bevel_box(f, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
        # Sword silhouette plunged into dual-mana quenching bath
        blade_col = PAL["inorg_hi"] if lit else PAL["bevel_hi"]
        for i in range(4, 11):
            px(f, 7, i, blade_col)
            px(f, 8, i, PAL["violet_hi"] if lit else PAL["slate_light"])
        fill_rect(f, 5, 5, 6, 1, PAL["gold_hi"] if lit else PAL["gold_mid"])
        fill_rect(f, 4, 10, 8, 2, PAL["org_hi"] if lit else PAL["org_lo"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("mana_quencher", front, front_lit, side, top, bottom)

    # 9. mana_bomb_maker
    side = make_casing_tile(seed=181, accent=PAL["unst_mid"])
    top = make_casing_tile(seed=182)
    make_bevel_box(top, 4, 4, 8, 8, fill=PAL["lcd_bg"], raised=False)
    fill_rect(top, 6, 6, 4, 4, PAL["unst_mid"])
    px(top, 7, 7, PAL["unst_hi"])
    bottom = make_casing_tile(base=PAL["slate_dark"], seed=183)
    for lit in (False, True):
        f = make_casing_tile(seed=184)
        make_bevel_box(f, 3, 3, 10, 10, fill=PAL["lcd_bg"], raised=False)
        # Bomb sphere inside containment chamber
        for yy in range(5, 11):
            for xx in range(5, 11):
                d = math.hypot(xx - 7.5, yy - 7.5)
                if d <= 2.6:
                    c = PAL["unst_hi"] if (lit and d < 1.3) else (PAL["unst_mid"] if lit else PAL["unst_lo"])
                    px(f, xx, yy, c)
        if lit:
            px(f, 4, 4, PAL["unst_hi"])
            px(f, 11, 11, PAL["unst_hi"])
        if not lit:
            front = f
        else:
            front_lit = f
    save_machine("mana_bomb_maker", front, front_lit, side, top, bottom)

    # 10. mana_enchantment_upgrader (12px-tall pedestal: carved side + arcane ring top!)
    def make_pedestal_side(seed: int, lit: bool = False, is_front: bool = False) -> Image.Image:
        img = make_casing_tile(base=PAL["slot_dark"], hi=PAL["slate_light"], lo=PAL["outline"], seed=seed, rivets=False)
        # Top cap band sits at y=4..6 for 12px tall block (y=0..3 unused on side faces in 12px model, kept clean dark steel)
        fill_rect(img, 1, 4, 14, 2, PAL["slate_light"])
        fill_rect(img, 1, 6, 14, 1, PAL["border_dark"])
        # Carved magenta-cyan arcane conduit inlay on pedestal body (y=7..13)
        conduit = PAL["unst_hi"] if lit else PAL["unst_mid"]
        rune = PAL["inorg_hi"] if lit else PAL["inorg_mid"]
        for xx in range(3, 13):
            px(img, xx, 8, conduit)
            px(img, xx, 12, shade(conduit, 0.75))
        if is_front:
            make_bevel_box(img, 5, 7, 6, 7, fill=PAL["lcd_bg"], raised=False)
            fill_rect(img, 7, 9, 2, 3, PAL["unst_hi"] if lit else PAL["unst_mid"])
            px(img, 6, 10, rune)
            px(img, 9, 10, rune)
        else:
            px(img, 5, 10, rune)
            px(img, 10, 10, rune)
            fill_rect(img, 7, 9, 2, 3, conduit)
        return img

    side = make_pedestal_side(191, lit=False, is_front=False)
    front = make_pedestal_side(192, lit=False, is_front=True)
    front_lit = make_pedestal_side(192, lit=True, is_front=True)
    top = make_casing_tile(base=PAL["slot_dark"], hi=PAL["slate_light"], lo=PAL["outline"], seed=193)
    make_bevel_box(top, 2, 2, 12, 12, fill=PAL["lcd_bg"], raised=False)
    # Glowing arcane enchantment ring on top pedestal surface
    for yy in range(3, 13):
        for xx in range(3, 13):
            d = math.hypot(xx - 7.5, yy - 7.5)
            if 3.4 <= d <= 4.6:
                px(top, xx, yy, PAL["unst_hi"] if (xx + yy) % 2 == 0 else PAL["unst_mid"])
            elif d <= 1.6:
                px(top, xx, yy, PAL["inorg_hi"])
    for rx, ry in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        px(top, rx, ry, PAL["gold_hi"])
    bottom = make_casing_tile(base=PAL["shadow_deep"], seed=194)
    save_machine("mana_enchantment_upgrader", front, front_lit, side, top, bottom)


# =============================================================================
# 4. STANDALONE ITEM SPRITES (18 ITEMS INCLUDING 11 BOSS SEALS)
# =============================================================================

def draw_seal_medallion(emblem_fn, rim_hi: RGBA, rim_mid: RGBA, rim_lo: RGBA, bg_col: RGBA) -> Image.Image:
    img = Image.new("RGBA", (16, 16), PAL["transparent"])
    cx, cy = 7.5, 7.5
    for y in range(1, 15):
        for x in range(1, 15):
            d = math.hypot(x - cx, y - cy)
            if 5.2 < d <= 6.4:
                c = rim_hi if (x + y < 14) else (rim_mid if (x + y < 18) else rim_lo)
                px(img, x, y, c)
            elif d <= 5.2:
                px(img, x, y, bg_col)
    # 4 cardinal arcane studs
    for sx, sy in [(7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)]:
        px(img, sx, sy, rim_hi)
    emblem_fn(img)
    return add_item_outline(img)


def generate_items() -> None:
    idir = TEX_ROOT / "item"

    # 1. divine_crystal_dust (Ambrosium Shard Dust — matching The Aether's luminous golden-yellow ambrosium_shard)
    img = Image.new("RGBA", (16, 16), PAL["transparent"])
    ambrosium_pal = {
        ".": PAL["transparent"],
        "O": (108, 62, 12, 255),    # warm dark amber-brown outline
        "d": (176, 108, 16, 255),   # deep amber-ochre shadow
        "m": (224, 158, 22, 255),   # rich warm honey-gold
        "g": (248, 204, 46, 255),   # vibrant Ambrosium golden-yellow
        "b": (255, 232, 98, 255),   # luminous lemon-gold upper facet
        "c": (255, 248, 178, 255),  # pale cream-yellow crystal glow
        "s": (255, 254, 234, 255),  # crisp white-gold crystal sparkle
    }
    dust_grid = [
        "................",
        ".......OO.......",
        "......OcbO......",
        ".....OcsgbO.....",
        "....OcbgggmO....",
        "...ObbgsggmdO...",
        "..OcbgcbggmmdO..",
        "..ObgccggmgmdO..",
        ".ObgbggmggcsmdO.",
        ".ObbggmgggcbmdO.",
        ".OmgmggbggmmdmO.",
        "..OmmggcgmddmO..",
        "...OdmmmmddmO...",
        "....OOddddOO....",
        "......OOOO......",
        "................",
    ]
    for y, row in enumerate(dust_grid):
        for x, ch in enumerate(row):
            if ch != ".":
                px(img, x, y, ambrosium_pal[ch])
    save_png(img, idir / "divine_crystal_dust.png")

    # 3. unstable_mana_bomb
    img = Image.new("RGBA", (16, 16), PAL["transparent"])
    for y in range(3, 15):
        for x in range(2, 14):
            d = math.hypot(x - 7.5, y - 9.0)
            if d <= 4.8:
                if d <= 2.2:
                    col = PAL["unst_hi"] if x < 8 else PAL["unst_mid"]
                elif d <= 3.6:
                    col = PAL["unst_lo"] if (x + y) % 2 == 0 else PAL["slot_dark"]
                else:
                    col = PAL["slate_dark"]
                px(img, x, y, col)
    # Detonator fuse cap
    fill_rect(img, 6, 2, 4, 3, PAL["slate_light"])
    px(img, 7, 1, PAL["unst_hi"])
    px(img, 8, 1, PAL["gold_hi"])
    px(img, 9, 2, PAL["inorg_hi"])
    save_png(add_item_outline(img), idir / "unstable_mana_bomb.png")

    # 3b. healing_spring_bomb (warm-jade aqua glass sphere with restorative mist cap)
    img = Image.new("RGBA", (16, 16), PAL["transparent"])
    for y in range(3, 15):
        for x in range(2, 14):
            d = math.hypot(x - 7.5, y - 9.0)
            if d <= 4.8:
                if d <= 2.1:
                    col = PAL["bevel_white"] if (x == 7 or y == 9) else PAL["spring_hi"]
                elif d <= 3.6:
                    col = PAL["spring_hi"] if (x + y) % 2 == 0 else PAL["spring_mid"]
                else:
                    col = PAL["spring_lo"]
                px(img, x, y, col)
    # Brass mist diffuser neck & steam highlight
    fill_rect(img, 6, 2, 4, 3, PAL["gold_mid"])
    fill_rect(img, 6, 2, 2, 1, PAL["gold_hi"])
    px(img, 7, 1, PAL["bevel_white"])
    px(img, 8, 1, PAL["spring_hi"])
    px(img, 9, 2, PAL["gold_dark"])
    save_png(add_item_outline(img), idir / "healing_spring_bomb.png")

    # 3c. mana_coolant_cell_60k (heavy industrial dual-chamber reactor coolant canister)
    img = Image.new("RGBA", (16, 16), PAL["transparent"])
    # Main reinforced casing & top/bottom reactor coupling collars
    make_bevel_box(img, 3, 2, 10, 12, fill=PAL["slate_mid"], raised=True, hi=PAL["bevel_hi"], lo=PAL["slate_dark"])
    fill_rect(img, 5, 1, 6, 2, PAL["copper_mid"])
    fill_rect(img, 5, 1, 3, 1, PAL["copper_hi"])
    fill_rect(img, 5, 13, 6, 2, PAL["copper_dark"])
    fill_rect(img, 5, 13, 3, 1, PAL["copper_mid"])
    # Recessed twin sight-glass chambers: left Healing Hot Spring, right Inorganic Mana
    fill_rect(img, 4, 4, 8, 8, PAL["lcd_bg"])
    for yy in range(4, 12):
        # Left chamber (x=5..6): warm-jade healing spring
        px(img, 5, yy, PAL["spring_hi"] if yy in (5, 7, 9) else PAL["spring_mid"])
        px(img, 6, yy, PAL["spring_mid"] if yy < 9 else PAL["spring_lo"])
        # Center thermal fin divider (x=7..8)
        px(img, 7, yy, PAL["gold_hi"] if yy % 3 == 0 else PAL["slate_light"])
        px(img, 8, yy, PAL["gold_mid"] if yy % 3 == 0 else PAL["slate_dark"])
        # Right chamber (x=9..10): arcane cyan inorganic mana
        px(img, 9, yy, PAL["inorg_hi"] if yy in (4, 6, 8) else PAL["inorg_mid"])
        px(img, 10, yy, PAL["inorg_mid"] if yy < 9 else PAL["inorg_lo"])
    # Corner cooling studs
    for sx, sy in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        px(img, sx, sy, PAL["gold_hi"])
    save_png(add_item_outline(img), idir / "mana_coolant_cell_60k.png")

    # 4-7. Molds (casting, assembly, fragile_casting, fragile_assembly)
    def make_mold(is_assembly: bool, fragile: bool) -> Image.Image:
        m = Image.new("RGBA", (16, 16), PAL["transparent"])
        outer = PAL["violet_mid"] if fragile else PAL["terracotta_mid"]
        hi = PAL["violet_hi"] if fragile else PAL["terracotta_hi"]
        lo = PAL["violet_dark"] if fragile else PAL["terracotta_dark"]
        cavity = PAL["inorg_hi"] if (is_assembly and fragile) else (PAL["inorg_mid"] if is_assembly else PAL["gold_mid"])
        make_bevel_box(m, 2, 2, 12, 12, fill=outer, raised=True, hi=hi, lo=lo)
        if not is_assembly:
            # Casting cavity (shield/breastplate silhouette)
            fill_rect(m, 5, 4, 6, 7, PAL["lcd_bg"])
            fill_rect(m, 6, 5, 4, 5, cavity)
            fill_rect(m, 7, 10, 2, 2, cavity)
        else:
            # Assembly cavity (cross-gear / blade blueprint)
            fill_rect(m, 4, 4, 8, 8, PAL["lcd_bg"])
            for i in range(5, 11):
                px(m, i, i, cavity)
                px(m, 15 - i, i, PAL["org_mid"])
            fill_rect(m, 7, 7, 2, 2, PAL["bevel_white"])
        if fragile:
            # Crack lines indicating limited uses!
            for cx, cy in [(3, 4), (4, 5), (5, 5), (11, 10), (12, 11), (10, 11)]:
                px(m, cx, cy, PAL["gold_hi"])
        return add_item_outline(m)

    save_png(make_mold(False, False), idir / "casting_mold.png")
    save_png(make_mold(True, False), idir / "assembly_mold.png")
    save_png(make_mold(False, True), idir / "fragile_casting_mold.png")
    save_png(make_mold(True, True), idir / "fragile_assembly_mold.png")

    # 8-18. 11 BOSS Seals
    def emb_naga(im: Image.Image) -> None:
        for x, y in [(5, 5), (6, 4), (7, 4), (8, 5), (9, 6), (8, 7), (7, 8), (6, 9), (7, 10), (8, 10), (9, 10), (10, 9)]:
            px(im, x, y, PAL["org_hi"])
        px(im, 5, 4, PAL["gold_hi"])

    def emb_lich(im: Image.Image) -> None:
        fill_rect(im, 5, 4, 6, 2, PAL["gold_hi"])
        px(im, 5, 3, PAL["gold_hi"])
        px(im, 7, 3, PAL["gold_hi"])
        px(im, 10, 3, PAL["gold_hi"])
        fill_rect(im, 6, 6, 4, 5, PAL["bevel_white"])
        px(im, 6, 7, PAL["violet_hi"])
        px(im, 9, 7, PAL["violet_hi"])

    def emb_minoshroom(im: Image.Image) -> None:
        fill_rect(im, 5, 4, 6, 4, PAL["red_mid"])
        px(im, 6, 5, PAL["bevel_white"])
        px(im, 9, 5, PAL["bevel_white"])
        fill_rect(im, 6, 8, 4, 3, PAL["terracotta_hi"])
        px(im, 4, 6, PAL["gold_hi"])
        px(im, 11, 6, PAL["gold_hi"])

    def emb_hydra(im: Image.Image) -> None:
        for hx in (5, 7, 10):
            fill_rect(im, hx, 4, 2, 4, PAL["inorg_mid"])
            px(im, hx, 4, PAL["orange_hi"])
        fill_rect(im, 5, 8, 6, 3, PAL["inorg_lo"])
        px(im, 7, 6, PAL["red_hi"])

    def emb_knight_phantom(im: Image.Image) -> None:
        fill_rect(im, 5, 4, 6, 7, PAL["spring_mid"])
        fill_rect(im, 6, 6, 4, 2, PAL["lcd_bg"])
        px(im, 6, 7, PAL["spring_hi"])
        px(im, 9, 7, PAL["spring_hi"])

    def emb_ur_ghast(im: Image.Image) -> None:
        fill_rect(im, 5, 4, 6, 5, PAL["bevel_white"])
        px(im, 6, 6, PAL["red_mid"])
        px(im, 9, 6, PAL["red_mid"])
        for tx in (5, 7, 9):
            fill_rect(im, tx, 9, 1, 3, PAL["red_hi"])

    def emb_alpha_yeti(im: Image.Image) -> None:
        fill_rect(im, 5, 5, 6, 6, PAL["inorg_hi"])
        fill_rect(im, 6, 7, 4, 3, PAL["inorg_lo"])
        px(im, 4, 4, PAL["bevel_white"])
        px(im, 11, 4, PAL["bevel_white"])
        px(im, 6, 6, PAL["inorg_deep"])
        px(im, 9, 6, PAL["inorg_deep"])

    def emb_snow_queen(im: Image.Image) -> None:
        for i in range(4, 12):
            px(im, i, 7, PAL["inorg_hi"])
            px(im, 7, i, PAL["inorg_hi"])
        for d in (-2, 2):
            px(im, 7 + d, 7 + d, PAL["bevel_white"])
            px(im, 7 + d, 7 - d, PAL["bevel_white"])
        fill_rect(im, 6, 4, 4, 1, PAL["gold_hi"])

    def emb_slider(im: Image.Image) -> None:
        make_bevel_box(im, 4, 4, 8, 8, fill=PAL["slate_light"], raised=True)
        fill_rect(im, 6, 6, 4, 4, PAL["inorg_hi"])
        fill_rect(im, 7, 7, 2, 2, PAL["inorg_deep"])

    def emb_valkyrie(im: Image.Image) -> None:
        fill_rect(im, 6, 3, 4, 1, PAL["gold_hi"])
        for i in range(5, 12):
            px(im, 7, i, PAL["bevel_white"])
            px(im, 8, i, PAL["gold_mid"])
        for wx, wy in [(4, 5), (5, 6), (4, 7), (11, 5), (10, 6), (11, 7)]:
            px(im, wx, wy, PAL["bevel_white"])

    def emb_sun_spirit(im: Image.Image) -> None:
        fill_rect(im, 5, 5, 6, 6, PAL["gold_mid"])
        fill_rect(im, 6, 6, 4, 4, PAL["gold_hi"])
        px(im, 6, 7, PAL["red_mid"])
        px(im, 9, 7, PAL["red_mid"])
        for rx, ry in [(7, 3), (8, 3), (7, 12), (8, 12), (3, 7), (12, 7)]:
            px(im, rx, ry, PAL["orange_hi"])

    seals = [
        ("tf_naga_seal", emb_naga, PAL["org_hi"], PAL["org_mid"], PAL["org_lo"], (18, 44, 30, 255)),
        ("tf_lich_seal", emb_lich, PAL["gold_hi"], PAL["gold_mid"], PAL["gold_dark"], (44, 24, 62, 255)),
        ("tf_minoshroom_seal", emb_minoshroom, PAL["copper_hi"], PAL["copper_mid"], PAL["copper_dark"], (46, 22, 22, 255)),
        ("tf_hydra_seal", emb_hydra, PAL["orange_hi"], PAL["orange_mid"], PAL["orange_dark"], (24, 34, 54, 255)),
        ("tf_knight_phantom_seal", emb_knight_phantom, PAL["spring_hi"], PAL["spring_mid"], PAL["spring_lo"], (20, 42, 46, 255)),
        ("tf_ur_ghast_seal", emb_ur_ghast, PAL["red_hi"], PAL["red_mid"], PAL["red_dark"], (44, 18, 28, 255)),
        ("tf_alpha_yeti_seal", emb_alpha_yeti, PAL["inorg_hi"], PAL["inorg_mid"], PAL["inorg_lo"], (20, 38, 60, 255)),
        ("tf_snow_queen_seal", emb_snow_queen, PAL["bevel_white"], PAL["inorg_hi"], PAL["inorg_lo"], (24, 34, 68, 255)),
        ("aether_slider_seal", emb_slider, PAL["inorg_hi"], PAL["slate_light"], PAL["slate_dark"], (28, 36, 48, 255)),
        ("aether_valkyrie_queen_seal", emb_valkyrie, PAL["gold_hi"], PAL["gold_mid"], PAL["gold_dark"], (36, 42, 64, 255)),
        ("aether_sun_spirit_seal", emb_sun_spirit, PAL["gold_hi"], PAL["orange_mid"], PAL["red_dark"], (54, 26, 16, 255)),
    ]
    for name, fn, rhi, rmid, rlo, bg in seals:
        save_png(draw_seal_medallion(fn, rhi, rmid, rlo, bg), idir / f"{name}.png")


# =============================================================================
# 5. 10 GUI TEXTURES (256x256 RGBA, DRIVEN STRICTLY BY gui_coordinates.json)
# =============================================================================

def generate_guis() -> None:
    coords = json.loads(GUI_COORDS_PATH.read_text(encoding="utf-8"))
    gdir = TEX_ROOT / "gui"

    machine_accents = {
        "solar_mana_converter": PAL["inorg_mid"],
        "thermal_mana_converter": PAL["orange_mid"],
        "mana_fluid_generator": PAL["spring_mid"],
        "mold_press": PAL["terracotta_hi"],
        "mana_caster": PAL["inorg_mid"],
        "mana_assembler": PAL["org_mid"],
        "high_voltage_executioner": PAL["gold_mid"],
        "mana_quencher": PAL["violet_mid"],
        "mana_bomb_maker": PAL["unst_mid"],
        "mana_enchantment_upgrader": PAL["unst_mid"],
    }

    for idx, (mname, spec) in enumerate(coords.items()):
        pw, ph = spec["panel"][2], spec["panel"][3]
        accent = machine_accents.get(mname, PAL["inorg_mid"])
        canvas = draw_gui_panel(pw, ph, seed=300 + idx, accent=accent)

        # Player inventory
        inv = spec["player_inventory"]
        draw_player_inventory(canvas, inv["top_left_item"][0], inv["top_left_item"][1])

        # Bars (EU or HU)
        for bname, bar in spec.get("bars", {}).items():
            bx, by, bw, bh = bar["frame"]
            draw_bar_frame(canvas, bx, by, bw, bh, vertical=(bar.get("orientation") != "horizontal"))

        # Tanks
        for tname, tank in spec.get("tanks", {}).items():
            tx, ty, tw, th = tank["frame"]
            t_acc = (
                PAL["inorg_mid"] if "inorganic" in tname else
                PAL["org_mid"] if "organic" in tname else
                PAL["unst_mid"]
            )
            draw_tank_frame(canvas, tx, ty, tw, th, accent=t_acc)

        # Slots
        slot_rim_map = {
            "template": PAL["gold_mid"],
            "mold": PAL["gold_mid"],
            "weapon": PAL["violet_mid"],
            "target": PAL["unst_mid"],
            "lapis": PAL["inorg_mid"],
            "output": PAL["inorg_lo"],
            "inorganic_container": PAL["inorg_lo"],
            "organic_container": PAL["org_lo"],
            "fluid_container": PAL["unst_lo"],
        }
        for sname, sdata in spec.get("slots", {}).items():
            rim = slot_rim_map.get(sname)
            if isinstance(sdata, list):
                for entry in sdata:
                    fx, fy, fw, fh = entry["frame"]
                    r = PAL["slate_dark"] if sname == "upgrades" else rim
                    draw_slot(canvas, fx, fy, rim_accent=r, w=fw, h=fh)
            else:
                fx, fy, fw, fh = sdata["frame"]
                draw_slot(canvas, fx, fy, rim_accent=rim, w=fw, h=fh)

        # Scrollable list (mana_enchantment_upgrader)
        if "list" in spec:
            lx, ly, lw, lh = spec["list"]["enchant_list_area"]
            draw_lcd(canvas, lx, ly, lw, lh, accent=PAL["unst_lo"])
            row_h = spec["list"]["row_height"]
            for r in range(1, spec["list"]["visible_rows"]):
                ry = ly + r * row_h
                for xx in range(lx + 2, lx + lw - 2):
                    px(canvas, xx, ry, (34, 46, 62, 255))
            tx, ty, tw, th = spec["list"]["scroll_track"]
            make_bevel_box(canvas, tx, ty, tw, th, fill=PAL["lcd_bg"], raised=False)

        # Buttons
        for bname, rect in spec.get("buttons", {}).items():
            bx, by, bw, bh = rect
            b_acc = PAL["unst_mid"] if "confirm" in bname else (PAL["gold_mid"] if "mode" in bname or "target" in bname else None)
            draw_button_box(canvas, bx, by, bw, bh, fill=PAL["slate_light"], accent=b_acc)
            if bname == "scroll_up":
                for row in range(4):
                    for dx in range(-row, row + 1):
                        px(canvas, bx + bw // 2 + dx, by + 5 + row, PAL["outline"])
            elif bname == "scroll_down":
                for row in range(4):
                    for dx in range(-row, row + 1):
                        px(canvas, bx + bw // 2 + dx, by + 8 - row, PAL["outline"])

        # Indicators on panel
        for iname, rect in spec.get("indicators", {}).items():
            ix, iy, iw, ih = rect
            if iname == "sun":
                draw_sun_14x14(canvas, ix, iy, lit=False)
            elif iname == "heat_rate":
                draw_flame_14x14(canvas, ix, iy, lit=False)
            elif iname in ("progress_arrow", "progress_bar"):
                if iw == 24 and ih == 15:
                    draw_arrow_24x15(canvas, ix, iy, PAL["slate_dark"], PAL["slate_mid"])
                else:
                    draw_bar_frame(canvas, ix, iy, iw, ih, vertical=False)
            elif iname == "resonance_lcd":
                draw_lcd(canvas, ix, iy, iw, ih, accent=PAL["spring_lo"])
            elif iname == "resonance_icon":
                draw_resonance_orb_14x14(canvas, ix, iy, PAL["slate_dark"], PAL["slate_dark"], PAL["slot_dark"])
            elif iname == "charge_bolt":
                draw_bolt_14x14(canvas, ix, iy, lit=False)

        # Off-panel dynamic sprites (x >= 178)
        for spname, rect in spec.get("sprites", {}).items():
            sx, sy, sw, sh = rect
            if spname == "progress_fill":
                if sw == 24 and sh == 15:
                    draw_arrow_24x15(canvas, sx, sy, accent, lerp_color(accent, (255, 255, 255, 255), 0.5))
                else:
                    draw_bar_fill(canvas, sx, sy, sw, sh, PAL["unst_hi"], PAL["unst_mid"], PAL["unst_lo"], vertical=False)
            elif spname == "eu_bar_fill":
                draw_bar_fill(canvas, sx, sy, sw, sh, PAL["inorg_hi"], PAL["inorg_mid"], PAL["inorg_lo"], vertical=(sh > sw))
            elif spname == "hu_bar_fill":
                draw_bar_fill(canvas, sx, sy, sw, sh, PAL["gold_hi"], PAL["orange_mid"], PAL["red_mid"], vertical=True)
            elif spname == "tank_overlay":
                draw_tank_overlay_sprite(canvas, sx, sy, sw, sh)
            elif spname == "sun_lit":
                draw_sun_14x14(canvas, sx, sy, lit=True)
            elif spname == "sun_dark":
                draw_sun_14x14(canvas, sx, sy, lit=False)
            elif spname == "sky_blocked":
                draw_blocked_sky_14x14(canvas, sx, sy)
            elif spname == "flame_lit":
                draw_flame_14x14(canvas, sx, sy, lit=True)
            elif spname == "flame_unlit":
                draw_flame_14x14(canvas, sx, sy, lit=False)
            elif spname == "bolt_lit":
                draw_bolt_14x14(canvas, sx, sy, lit=True)
            elif spname == "mode_idle":
                draw_resonance_orb_14x14(canvas, sx, sy, PAL["slate_dark"], PAL["slate_dark"], PAL["slot_dark"])
            elif spname == "mode_inorganic":
                draw_resonance_orb_14x14(canvas, sx, sy, PAL["inorg_hi"], PAL["inorg_mid"], PAL["inorg_lo"])
            elif spname == "mode_organic":
                draw_resonance_orb_14x14(canvas, sx, sy, PAL["org_hi"], PAL["org_mid"], PAL["org_lo"])
            elif spname == "mode_resonance":
                draw_resonance_orb_14x14(canvas, sx, sy, PAL["inorg_hi"], PAL["org_hi"], PAL["gold_hi"])
            elif spname == "mode_loot":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_light"], accent=PAL["gold_hi"])
            elif spname == "mode_fluid":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_light"], accent=PAL["inorg_hi"])
            elif spname == "looting_btn_off":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_mid"])
            elif spname == "looting_btn_on":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["gold_mid"], pressed=True)
            elif spname == "target_arcane":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_light"], accent=PAL["inorg_hi"])
            elif spname == "target_decay":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_light"], accent=PAL["violet_hi"])
            elif spname == "row_selected":
                make_bevel_box(canvas, sx, sy, sw, sh, fill=(58, 28, 72, 255), raised=True, hi=PAL["unst_hi"], lo=PAL["unst_lo"])
            elif spname == "row_disabled":
                fill_rect(canvas, sx, sy, sw, sh, (32, 36, 44, 255))
            elif spname == "confirm_idle":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_light"], accent=PAL["unst_mid"])
            elif spname == "confirm_active":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["unst_mid"], accent=PAL["unst_hi"], pressed=True)
            elif spname == "confirm_disabled":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["slate_dark"])
            elif spname == "scroll_up_btn":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["bevel_hi"])
                for row in range(4):
                    for dx in range(-row, row + 1):
                        px(canvas, sx + sw // 2 + dx, sy + 5 + row, PAL["outline"])
            elif spname == "scroll_down_btn":
                draw_button_box(canvas, sx, sy, sw, sh, fill=PAL["bevel_hi"])
                for row in range(4):
                    for dx in range(-row, row + 1):
                        px(canvas, sx + sw // 2 + dx, sy + 8 - row, PAL["outline"])

        save_png(canvas, gdir / f"{mname}.png")


# =============================================================================
# 6. REGISTER EVERY ASSET IN assets/SOURCES.md
# =============================================================================

def write_sources_md() -> int:
    today = date.today().isoformat()
    sources_path = ASSETS_ROOT / "SOURCES.md"
    existing_dates: Dict[str, str] = {}
    existing_sources: Dict[str, str] = {}
    if sources_path.is_file():
        for line in sources_path.read_text(encoding="utf-8").splitlines():
            cells = [c.strip().strip("`") for c in line.split("|") if c.strip()]
            if len(cells) >= 6 and cells[1] == "new":
                existing_sources[cells[0]] = cells[4]
                existing_dates[cells[0]] = cells[5]

    tracked_files: List[Path] = []
    for p in sorted(ASSETS_ROOT.rglob("*")):
        if not p.is_file():
            continue
        if p.name.startswith(".") or p.suffix in (".md", ".csv"):
            continue
        tracked_files.append(p)

    lines = [
        "# Advera (`avera`) 资产来源登记",
        "",
        "本表登记 `assets/` 目录下所有生产美术、动画元数据与百科静态资源，全部按 **CC BY-SA 4.0** 协议发布（详见仓库根目录 `LICENSE-ASSETS`）。",
        "其中 4 种流体单元与 4 种流体桶液面纹理严格基于同生态前置模组 **机电纪元（Machinera）** 的 CC BY-SA 4.0 模板像素掩码衍生重绘；其余方块、流体长条、道具、印记、GUI 与双语百科均为 Advera 项目原创生成。",
        "项目图标与封面由 OpenAI ImageGen 辅助生成，参考同生态模组的品牌视觉风格。",
        "",
        "| resource_path | status | author | license | source | date |",
        "|---|---|---|---|---|---|",
    ]
    for p in tracked_files:
        rel = p.relative_to(REPO_ROOT).as_posix()
        if rel.startswith("assets/brand/") and rel in existing_sources:
            src = existing_sources[rel]
        elif rel in MHERA_DERIVED_PATHS:
            if rel.endswith("_cell.png"):
                src = "Derived from Machinera (CC BY-SA 4.0) fluid_cell.png casing + recolored 40px window via assets-gen/generate_art.py"
            else:
                src = "Derived from Machinera (CC BY-SA 4.0) bucket_contents/distilled_water.png 24px mask via assets-gen/generate_art.py"
        elif "/era_wiki/" in rel:
            src = "Original Advera bilingual Wikiera encyclopedia JSON"
        elif "/textures/gui/" in rel:
            src = "Original Advera industrial GUI generated from assets-gen/gui_coordinates.json"
        elif "/textures/block/fluid/" in rel:
            src = "Original Advera procedural animated fluid texture/mcmeta via assets-gen/generate_art.py"
        else:
            src = "Original Advera procedural pixel art via assets-gen/generate_art.py"
        entry_date = existing_dates.get(rel, today)
        lines.append(f"| `{rel}` | new | Advera 项目 | CC BY-SA 4.0 | {src} | {entry_date} |")

    sources_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return len(tracked_files)


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate Advera procedural art, GUIs, and assets/SOURCES.md")
    parser.add_argument("--sources-only", action="store_true", help="Only regenerate assets/SOURCES.md")
    args = parser.parse_args()

    if not args.sources_only:
        generate_fluid_cells()
        generate_bucket_contents()
        generate_world_fluids()
        generate_machine_blocks()
        generate_items()
        generate_guis()

    n = write_sources_md()
    print(f"[generate_art] Completed successfully; registered {n} assets in assets/SOURCES.md")


if __name__ == "__main__":
    main()
