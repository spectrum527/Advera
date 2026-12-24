"""Advera equipment sprite sources and palette indices, on a 16-pixel grid.

The project's Machinera bronze atlas is licensed CC BY-SA 4.0. Use its exact
tool, armor and resource templates, including the UVs of both wearable layers.
The derived sprites and authored equipment are credited in assets/SOURCES.md.
"""
import json
import os
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
TEMPLATE = Path(os.environ.get("AVERA_MHERA_REPO", ROOT.parent / "Machinera")) / "assets/mhera/textures"
TOOLS = ("sword", "axe", "pickaxe", "shovel", "hoe")
ARMOR = ("helmet", "chestplate", "leggings", "boots")
BRONZE = {
    **{kind: f"items/tool/bronze_{kind}.png" for kind in TOOLS},
    **{kind: f"items/armor/bronze_{kind}.png" for kind in ARMOR},
    "ingot": "items/resource/ingot/bronze.png",
    "dust": "items/resource/dust/bronze.png",
    "ominous_powder": "items/resource/dust/bronze.png",
    **{f"layer_{i}": f"models/armor/bronze_layer_{i}.png" for i in (1, 2)},
}

# Garnet shadows, hot copper, a pale gold bevel and a white reflection.
RED = ("340d1b", "781424", "af1c29", "e42d2c", "ff5537", "ff9761", "fff0be")
POWDER = ("1c132e", "37213e", "56275b", "834284", "af69ad", "e0a6dd", "fff0f5")
BASE = ("2a180a", "523015", "824e22", "b37134", "d49654", "ebc082", "fae1b4")
METAL = {
    "321c0b": "3b0c19", "573316": "811328", "7d4b20": "ae1926", "9e612b": "d52329",
    "c07d3a": "fa4030", "df9f57": "ff7346", "f6cf89": "ffb275", "fde5b6": "fff9dc",
}
# Brown grip pixels are distinct from metal in the Machinera tool palette.
GRIP = {"2b190b": "24131a", "523317": "472325", "7d5229": "874731", "a67441": "c5824b"}


def rgba(code):
    return tuple(bytes.fromhex(code))+(255,)


C = {k: rgba(v) for k, v in zip("kdbcors", RED)}
C.update({k: rgba(v) for k, v in {
    "w": "fff9dc", "p": "291925", "t": "572d31", "u": "9f553c", "h": "e69859",
    "i": "8390a2", "j": "cdc6b4", "l": "e9f1ed", "a": "17b4ed", "g": "61eeff",
}.items()})


class Icon:
    def __init__(self, size=(16, 16)):
        self.im = Image.new("RGBA", size)
        self.pen = ImageDraw.Draw(self.im)

    def dot(self, color, *coords):
        self.pen.point(coords, C[color])

    def stroke(self, color, *coords):
        self.pen.line(coords, C[color])

    def rows(self, x, y, pattern):
        for j, row in enumerate(pattern.strip().splitlines()):
            for i, char in enumerate(row.strip()):
                if char != ".":
                    assert 0 <= x+i < self.im.width and 0 <= y+j < self.im.height
                    self.dot(char, (x+i, y+j))

    def save(self, path):
        path.parent.mkdir(exist_ok=True, parents=True)
        self.im.save(path, optimize=True)


def bronze_sprite(kind):
    palette = {**METAL, **GRIP} if kind in TOOLS else dict(zip(BASE, POWDER if kind == "ominous_powder" else RED))
    with Image.open(TEMPLATE / BRONZE[kind]) as native:
        template = native.convert("RGBA")
    icon = Icon(template.size)
    for y in range(template.height):
        for x in range(template.width):
            pixel = template.getpixel((x, y))
            if pixel[3]:
                icon.im.putpixel((x, y), rgba(palette[bytes(pixel[:3]).hex()]))
    return icon


def saber(active):
    icon = Icon()
    for n in range(6, 16) if active else ():
        for dy, rgb in [(-2, (25, 150, 241, 84)), (2, (25, 150, 241, 84)),
                        (-1, (40, 212, 255, 255)), (1, (29, 172, 255, 255)),
                        (0, (237, 255, 255, 255))]:
            if 0 <= 15-n+dy < 16:
                icon.im.putpixel((n, 15-n+dy), rgb)
    icon.rows(0, 7, """
        ....pp
        ...pljp
        ..pjipip
        ..pljip
        .piprop
        pjirop
        plpip
        .pjp
        ..p""")
    return icon


def polearm(kind):
    icon = Icon()
    for x in range(1, 11):
        icon.dot("p", (x-1, 15-x), (x, 16-x))
        icon.dot("c" if x%4 == 0 else "u", (x, 15-x))
    icon.dot("k", (0, 15))
    icon.dot("s", (1, 14), (7, 8))
    if kind == "trident":
        # Three narrow, separate tines meeting a stepped yoke.
        icon.stroke("d", (6, 4), (11, 9))
        icon.stroke("o", (6, 5), (10, 9))
        for x, y in ((9, 1), (13, 2), (14, 6)):
            icon.stroke("b", (x, y+1), (x-3, y+4))
            icon.stroke("r", (x, y), (x-3, y+3))
            icon.dot("s", (x, y))
        icon.dot("w", (8, 7))
    else:
        icon.rows(7, 0, """
            .......kk
            .....kkwk
            ....ksrok
            ...krsock
            ..kroobk
            .ksocck
            .korbk
            .kcbk
            .bk""")
    return icon


# Distinct silhouettes for equipment without bronze counterparts.
PLATES = {
    "shield": (2, 1, """
        .kkkkkkkkkk
        kwrroooorrok
        krdptptptpbk
        kotuhtthutck
        kotttbbtttbk
        kcttboobttck
        kbtbosrobtdk
        kcttbcobttbk
        kottpbbpttck
        kctuttttutbk
        kbptptptptdk
        .kcbptptdbk
        ..krocccbk
        ...kkkkkk"""),
    "horse_armor": (1, 3, """
        .........k.k
        ........korkk
        ........ksoork
        .......krbpock
        .......kodkdbk
        .kkkkkkrokkbk
        krsororocc.k
        kocbcddocbk
        kdcpttpbdbk
        .kbk..kkbk
        ..k.....k"""),
    "nautilus_armor": (0, 1, """
        ......kkkkkk
        ....kksrroook
        ...krrooccbcck
        ..kroobdddbock
        .krocbrrockcobk
        .kocdrobcckbobk
        krocdoosodbdocbk
        koccbdckrodcoobk
        kboocbkkcbccoobk
        .kcbcooooorocbk
        ..kbotcccbccbk
        ...kcrrocoobk
        ....kkobbkkk
        ......kkk"""),
}


def bow(stage):
    icon = Icon()
    # Rest pose faces upper left. Draw stages move both limb tips in
    # toward the nock while the center grip stays still.
    n = max(0, stage)
    top, bottom = (14, 2+n), (2+n, 14)
    middle = (8+n, 8+n)
    icon.stroke("i", bottom, middle, top)
    for start, bend, end in [(top, (8, 3), (6, 5)), (bottom, (3, 8), (5, 6))]:
        x, y = start
        u, v = bend
        icon.stroke("k", (x-1, y-1), (u-1, v-1), (end[0]-1, end[1]-1))
        icon.stroke("d", (x+1, y+1), (u+1, v+1), (end[0]+1, end[1]+1))
        icon.stroke("o", start, bend, end)
        icon.dot("s", bend, start)
    for i in range(3, 8):
        icon.dot("p", (i, 9-i), (i, 11-i))
        icon.dot("h" if i in (3, 7) else "u", (i, 10-i))
    if stage >= 0:
        icon.stroke("h", (n, n), middle)
        icon.rows(n, n, "ijj\njli\nji.")
        icon.dot("l", (middle[0]+1, middle[1]), (middle[0], middle[1]+1))
    return icon


def crossbow(stage):
    icon = Icon()
    for n in range(1, 13):
        icon.dot("p", (n-1, 15-n), (n, 16-n))
        icon.dot("h" if n in (3, 8, 11) else "u", (n, 15-n))
        if n < 8:
            icon.dot("t", (n+1, 16-n))
            if n > 1:
                icon.dot("p", (n+1, 17-n))
    icon.rows(0, 12, ".kok\nkrck\nkbd\n.k")
    icon.rows(0, 0, """
        ..kkkkk
        .ksroocck
        kocbdkkork
        .kk....kco.k
        ........kohrk
        .......krcokck
        ........kdk.kck
        ...........k.ok
        ............krok
        ............k.cj
        .............kco
        .............kbo
        ............kbc
        ...........kcck
        ............kk""")
    n = min(4, stage+1)
    icon.stroke("i", (2, 3), (8-n, 7+n), (12, 13))
    if stage >= 3:
        icon.stroke("h", (5, 10), (13, 2))
        icon.rows(11, 0, "..ppp\n.pjlp\n.pijj\npiip\n.pp" if stage == 3 else "..kkk\n.kork\n.kljc\nkrlk\n.kk")
    return icon


def armor_textures(root):
    for layer, name in [(1, "humanoid"), (2, "humanoid_leggings")]:
        plate = bronze_sprite(f"layer_{layer}")
        plate.save(root / "models" / "armor" / f"radiant_copper_layer_{layer}.png")
        plate.save(root / "entity" / "equipment" / name / "radiant_copper.png")
    # The baby model has separate torso and limb UV islands. Leave the visor and head sides open.
    baby = Icon((64, 64))
    for x, y, w, h in [(0,0,24,4),(0,4,8,7),(16,4,16,7),(8,4,8,3),(0,16,40,9),(0,26,16,5),(16,31,24,10)]:
        for j in range(h):
            baby.stroke("orocbddcp"[j%9],(x,y+j),(x+w-1,y+j))
    baby.save(root / "entity" / "equipment" / "humanoid_baby" / "radiant_copper.png")
    for kind, size in (("horse_body", 64), ("nautilus_body", 128)):
        armor = Icon((size, size))
        for y in range(size):
            for x in range(size):
                if kind=="horse_body" and y<15:
                    continue
                if kind=="nautilus_body" and (x>62 or y>54):
                    continue
                shade = "roccbbdp"[(y+x//8) % 8]
                if (x+y//8) % 12 == 0:
                    shade = "socrbcdb"[y % 8]
                armor.dot(shade, (x, y))
        armor.save(root / "entity" / "equipment" / kind / "radiant_copper.png")


def glimmer(icon, path):
    """Animate a thin reflection across the metal without tinting grips or empty pixels."""
    frames = 12
    strip = Icon((16, 16*frames))
    colors = {rgba(code) for code in (*RED[3:], *list(METAL.values())[3:])}
    for frame in range(1, frames):
        for y in range(16):
            for x in range(16):
                if icon.im.getpixel((x, y)) not in colors:
                    continue
                distance = abs(2*x-y-(4*frame-16))
                if distance < 3:
                    strip.im.putpixel((x, y+16*frame), (255, 249-22*distance, 204-29*distance, 205-distance*70))
    strip.save(path)
    animation = {"frametime": 2, "interpolate": True, "frames": [{"index": 0, "time": 50}, *range(1, frames)]}
    path.with_suffix(".png.mcmeta").write_text(json.dumps({"animation": animation}, indent=2)+"\n")


def draw_gear(root: Path):
    icons = {kind: bronze_sprite(kind) for kind in BRONZE if not kind.startswith("layer_")}
    for active, name in ((False, "quantum_saber"), (True, "quantum_saber_active")):
        saber(active).save(root / "item" / (name+".png"))
    for kind in ("trident", "spear"):
        icons[kind] = polearm(kind)
    for kind, (x, y, pattern) in PLATES.items():
        icon = Icon()
        icon.rows(x, y, pattern)
        icons[kind] = icon
    for stage, suffix in enumerate(["", "_pulling_0", "_pulling_1", "_pulling_2", "_arrow", "_rocket"]):
        icons["crossbow"+suffix] = crossbow(stage-1)
        if stage < 4:
            icons["bow"+suffix] = bow(stage-1)
    for key, icon in icons.items():
        name = key if key == "ominous_powder" else "radiant_copper_"+key
        icon.save(root / "item" / (name+".png"))
        if key != "ominous_powder" and not key.startswith(("bow_", "crossbow_")):
            glimmer(icon, root / "item" / "glint" / (name+".png"))
    armor_textures(root)
