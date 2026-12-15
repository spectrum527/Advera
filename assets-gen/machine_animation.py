"""Work cycles for the original Advera 16-pixel machine faces.

The three strips for each machine run on the atlas clock. Phase represents
motion, not recipe progress, fuel type or the contents of a particular tank.
"""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image

from art_lib import PAL, fill_rect, lerp_color, px, save_mcmeta, save_png, shade

FRAMES = 12
TICKS = 2
# Offset from the retracted position, with a short dwell at contact.
STROKE = (0, 0, 1, 2, 3, 3, 3, 2, 1, 1, 0, 0)
WHITE = PAL["bevel_white"]
DARK = PAL["lcd_bg"]


def orbit(img, phase, radius, tint, trail=2):
    """A bright point on a circular dial with a short, tapered tail."""
    for delay in range(trail, -1, -1):
        angle = math.tau * (phase - delay) / FRAMES
        x = round(7.5 + radius * math.cos(angle))
        y = round(7.5 + radius * math.sin(angle))
        px(img, x, y, WHITE if delay == 0 else shade(tint, 1.2 - delay * 0.22))


def stream(img, x, y, length, step, fluid):
    """Moving glint down a continuous column. Negating step reverses flow."""
    for i in range(length):
        distance = (step - i) % length
        color = PAL[fluid + ("_hi" if distance == 0 else "_mid" if distance <= 2 else "_lo")]
        px(img, x, y + i, color)


def converters(name, front, top, side, t):
    # Both converters have two rising gauges flanking the energy source.
    fill_rect(front, 4, 4, 8, 8, DARK)
    stream(front, 4, 5, 6, -t, "inorg")
    stream(front, 11, 5, 6, 3 - t, "org")
    if name == "solar_mana_converter":
        fill_rect(front, 7, 7, 2, 2, PAL["gold_hi"])
        for r in range(4):
            a = math.tau * (t + r * 3 + 0.5) / FRAMES
            px(front, round(7.5 + 2.4 * math.cos(a)), round(7.5 + 2.4 * math.sin(a)), PAL["gold_mid"])
        # A broad diagonal reflection traveling across the four solar cells.
        for y in range(3, 13):
            for x in range(3, 13):
                distance = abs(x + y - (4 + 2 * t))
                if distance < 3:
                    glint = 0.68 if distance == 0 else 0.35 if distance == 1 else 0.1
                    px(top, x, y, lerp_color(top.getpixel((x, y)), PAL["inorg_hi"], glint))
    else:
        # Tongues of flame above the heat inlet, embers under the louvers.
        for x in (5, 6, 9, 10):
            px(front, x, 12, PAL["orange_mid"])
        for x, offset in enumerate((2, 0, 4, 1), 6):
            height = (3, 5, 4, 6, 4, 3)[(t + offset) % 6] - int(x in (6, 9))
            fill_rect(front, x, 11 - height, 1, height, PAL["orange_mid"])
            fill_rect(front, x, 9 if x in (7, 8) else 10, 1, 2 if x in (7, 8) else 1, PAL["gold_hi"])
        for i in range(4):
            level = (1 + math.cos(math.tau * (t / FRAMES + i / 4))) / 2
            fill_rect(top, 5, 5 + 2 * i, 6, 1, lerp_color(PAL["copper_dark"], PAL["orange_mid"], level))
        for y in range(4, 12):
            for x in range(4, 12):
                radius = max(abs(x - 7.5), abs(y - 7.5))
                glow = (1 + math.cos(math.tau * t / FRAMES - radius)) / 2
                px(side, x, y, shade(side.getpixel((x, y)), 0.7 + 0.52 * glow))


def generator(front, top, side, t):
    fill_rect(front, 4, 4, 8, 8, DARK)
    fill_rect(top, 5, 5, 6, 6, PAL["inorg_deep"])
    for x, fluid, step in ((4, "inorg", t), (11, "org", t + 3)):
        stream(front, x, 5, 6, step, fluid)
        stream(side, 5 if x == 4 else 10, 4, 8, step * 2, fluid)
    for face in (front, top):
        fill_rect(face, 7, 7, 2, 2, PAL["spring_hi"])
        orbit(face, t, 2.4, PAL["inorg_mid"], 4)
        orbit(face, t + 6, 2.4, PAL["org_mid"], 4)


def press(front, top, t):
    stroke = STROKE[t]
    px(front, 12, 2, PAL["org_hi"])
    fill_rect(front, 4, 4, 8, 8, DARK)
    fill_rect(front, 7, 4, 1, 1 + stroke, PAL["gold_hi"])
    fill_rect(front, 8, 4, 1, 1 + stroke, PAL["gold_dark"])
    fill_rect(front, 5, 5 + stroke, 6, 1, PAL["bevel_hi"])
    fill_rect(front, 5, 6 + stroke, 6, 1, PAL["slate_mid"])
    fill_rect(front, 4, 10, 8, 2, PAL["terracotta_dark"])
    fill_rect(front, 5, 10, 6, 1, PAL["terracotta_hi"])
    if stroke == 3:
        px(front, 4, 9, PAL["orange_hi"])
        px(front, 11, 9, PAL["orange_hi"])
    else:
        fill_rect(front, 6, 9, 4, 1, PAL["terracotta_mid"])
    # Opposed guides track the same stroke on the lid.
    for x in (5, 10):
        fill_rect(top, x, 5, 1, 6, PAL["terracotta_dark"])
        fill_rect(top, x, 5 + stroke, 1, 2, PAL["bevel_hi"])
    if stroke == 3:
        fill_rect(top, 7, 7, 2, 2, PAL["gold_hi"])


def caster(front, top, side, t):
    # A shallow crucible catches a stream, then drains into the mold.
    fill_rect(front, 5, 5, 6, 6, DARK)
    fill_rect(front, 6, 4, 4, 1, PAL["slate_light"])
    fill_rect(front, 5, 8, 1, 3, PAL["inorg_mid"])
    fill_rect(front, 10, 8, 1, 3, PAL["inorg_lo"])
    fill_rect(front, 6, 11, 4, 1, PAL["inorg_lo"])
    level = (0, 0, 0, 1, 1, 2, 2, 3, 3, 2, 1, 0)[t]
    if level:
        fill_rect(front, 6, 11 - level, 4, level, PAL["orange_mid"])
        fill_rect(front, 6, 11 - level, 4, 1, PAL["gold_hi"])
    if t < 9:
        y = 5 + max(0, t - 6) * 2
        fill_rect(front, 7, y, 1, min(2 * t + 1, 11 - y), PAL["gold_hi"])
        fill_rect(front, 8, y, 1, min(2 * t + 1, 11 - y), PAL["orange_mid"])
    orbit(top, t, 1.6, PAL["gold_hi"], 3)
    stream(side, 7, 5, 6, t, "inorg")
    stream(side, 8, 5, 6, t - 1, "inorg")


def assembler(front, top, t):
    # Four tool slides close around the center, then retract together.
    for face in (front, top):
        fill_rect(face, 4, 4, 8, 8, DARK)
        fill_rect(face, 7, 7, 2, 2, WHITE if STROKE[t] == 3 else PAL["slate_mid"])
        distance = min(2, STROKE[t])
        for i in range(distance + 1):
            tip = i == distance
            for j in (4 + i, 11 - i):
                fill_rect(face, j, 7, 1, 2, PAL["inorg_hi" if tip else "inorg_lo"])
                fill_rect(face, 7, j, 2, 1, PAL["org_hi" if tip else "org_lo"])
        if STROKE[t] == 3:
            for x, y in ((6, 6), (9, 6), (6, 9), (9, 9)):
                px(face, x, y, PAL["gold_hi"])


def arcs(front, top, side, t):
    fill_rect(front, 4, 4, 8, 7, DARK)
    for x in (4, 11):
        fill_rect(front, x, 5, 1, 5, PAL["copper_mid"])
        px(front, x, 7, PAL["gold_hi"])
    offsets = (0, 1, 1, 0, -1, 0, 1, 0, -1, -1, 0, 1)
    for x in range(5, 11):
        y = 7 + offsets[(t + x) % FRAMES]
        px(front, x, y, WHITE)
        px(front, x, y + 1, PAL["inorg_lo"])
    for cx, cy in ((4, 4), (11, 4), (4, 11), (11, 11)):
        for d in (1, 2, 3):
            jitter = offsets[(t + cx + cy + d) % FRAMES] if d == 2 else 0
            px(top, cx + (d if cx == 4 else -d) + jitter,
               cy + (d if cy == 4 else -d), WHITE if d == 2 else PAL["inorg_mid"])
    stream(side, 4, 4, 6, t, "inorg")
    stream(side, 11, 4, 6, t + 3, "inorg")


def bath(front, top, t):
    depth = STROKE[t]
    fill_rect(front, 4, 4, 8, 8, DARK)
    fill_rect(front, 7, 4 + depth, 1, 6 - depth, PAL["inorg_hi"])
    fill_rect(front, 8, 4 + depth, 1, 6 - depth, PAL["violet_hi"])
    fill_rect(front, 5, 5 + depth, 6, 1, PAL["gold_hi"])
    for x in range(4, 12):
        wave = (x + t) % 4
        px(front, x, 11, PAL["org_lo"])
        px(front, x, 10, PAL["org_hi" if wave == 0 else "org_mid"])
        if depth >= 2 and wave == 0:
            px(front, x, 9, PAL["spring_hi"])
    for x in (4, 11):
        px(front, x, 9 - (t + x) % 5, PAL["spring_mid"])
    for y in range(5, 11):
        for x in range(5, 11):
            distance = math.hypot(x - 7.5, y - 7.5)
            intensity = (1 + math.cos(2.3 * distance - math.tau * t / FRAMES)) / 2
            px(top, x, y, lerp_color(PAL["violet_mid"], PAL["spring_hi"], intensity))


def orb(front, top, t):
    fill_rect(front, 4, 4, 8, 8, DARK)
    for face in (front, top):
        for y in range(5, 11):
            for x in range(5, 11):
                d = math.hypot(x - 7.5, y - 7.5)
                if d <= 2.6:
                    brightness = 0.9 - 0.27 * d + 0.24 * math.sin(math.tau * t / FRAMES)
                    px(face, x, y, lerp_color(PAL["unst_lo"], PAL["unst_hi"], brightness))
        radius = 3.6 if face is front else 2.6
        orbit(face, t, radius, PAL["unst_hi"])
        orbit(face, t + 6, radius, PAL["violet_hi"])


def pedestal(front, top, side, t):
    # The upper four rows of this short block are outside the face UVs.
    for face in (front, side):
        for y, direction in ((8, 1), (12, -1)):
            for x in (3, 4, 11, 12):
                phase = math.tau * (direction * t - x) / FRAMES
                px(face, x, y, lerp_color(PAL["unst_lo"], PAL["unst_hi"], (1 + math.cos(phase)) / 2))
        for x in (7, 8):
            stream(face, x, 9, 4, -t, "unst")
        px(face, 6, 10, PAL["inorg_hi"])
        px(face, 9, 10, PAL["inorg_hi"])
    orbit(top, t, 4.1, PAL["inorg_hi"], 3)
    orbit(top, t + 6, 4.1, PAL["inorg_hi"], 3)
    orbit(top, -t, 2.2, PAL["violet_hi"])


def write_work_cycle(directory: Path, name: str, front: Image.Image, top: Image.Image, side: Image.Image):
    """Compile a synchronized loop from the generator's in-memory face recipes."""
    strips = {face: Image.new("RGBA", (16, 16 * FRAMES)) for face in ("front", "top", "side")}
    for t in range(FRAMES):
        f, u, s = front.copy(), top.copy(), side.copy()
        if name in {"solar_mana_converter", "thermal_mana_converter"}:
            converters(name, f, u, s, t)
        elif name == "mana_fluid_generator":
            generator(f, u, s, t)
        elif name == "mold_press":
            press(f, u, t)
        elif name == "mana_caster":
            caster(f, u, s, t)
        elif name == "mana_assembler":
            assembler(f, u, t)
        elif name == "high_voltage_executioner":
            arcs(f, u, s, t)
        elif name == "mana_quencher":
            bath(f, u, t)
        elif name == "mana_bomb_maker":
            orb(f, u, t)
        elif name == "mana_enchantment_upgrader":
            pedestal(f, u, s, t)
        else:
            raise ValueError(f"No animation for {name}")
        if name not in {"high_voltage_executioner", "thermal_mana_converter", "mana_enchantment_upgrader"}:
            # Reuse each cabinet's colored rails; no new ports on the side.
            for y, step in ((2, t), (13, -t)):
                for x in range(4, 12):
                    strength = max(0, 1 - abs((x - 2 - step) % FRAMES - 3) / 3)
                    px(s, x, y, lerp_color(s.getpixel((x, y)), WHITE, 0.82 * strength))
        for face, tile in (("front", f), ("top", u), ("side", s)):
            strips[face].paste(tile, (0, 16 * t))
    for face, strip in strips.items():
        path = directory / f"{name}_{face}_lit.png"
        save_png(strip, path)
        save_mcmeta(path, frametime=TICKS, interpolate=False)
