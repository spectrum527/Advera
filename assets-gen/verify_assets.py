#!/usr/bin/env python3
"""Comprehensive static asset, pixel-mask, GUI, Wikiera, Machinera-ID, and 5-target datagen verifier for Advera."""

from __future__ import annotations

import io
import json
import os
import re
import sys
import tempfile
import zipfile
from pathlib import Path
from typing import Any, Dict, List, Set, Tuple

from PIL import Image
from gear_data import GEAR
from machine_animation import FRAMES, TICKS

from generate_data import (
    ALL_ITEMS,
    ALL_SEALS,
    BUCKETS,
    FLUIDS,
    MACHINES,
    MOLDS,
    NAMED_CELLS,
    STANDALONE_ITEMS,
    TARGETS,
    WIP_BLACKLIST,
    TargetConfig,
    generate_target,
)

SCRIPT_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCRIPT_DIR.parent
ASSETS_ROOT = REPO_ROOT / "assets"
MOD_ASSETS = ASSETS_ROOT / "avera"
TEX_ROOT = MOD_ASSETS / "textures"
WIKI_ROOT = MOD_ASSETS / "era_wiki"
GUI_COORDS_PATH = SCRIPT_DIR / "gui_coordinates.json"
SOURCES_MD_PATH = ASSETS_ROOT / "SOURCES.md"

MHERA_REPO = Path(os.environ.get("AVERA_MHERA_REPO", str(REPO_ROOT.parent / "Machinera")))
MHERA_CELL_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "cell" / "fluid_cell.png"
MHERA_WINDOW_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "cell" / "fluid_cell_window.png"
MHERA_BUCKET_TEMPLATE = MHERA_REPO / "assets" / "mhera" / "textures" / "items" / "bucket_contents" / "distilled_water.png"

PATH_RE = re.compile(r"^[a-z0-9/._-]+$")
UPPERCASE_MODID_RE = re.compile(r"\b(?:MHERA|AVERA|ECERA|TRERA|MNERA|CPERA|WIKIERA)\b")
MHERA_ID_RE = re.compile(r"mhera:[a-z0-9_]+")


def read_mhera_version() -> str:
    props = REPO_ROOT / "gradle.properties"
    if props.is_file():
        for raw in props.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if line.startswith("mhera_version="):
                return line.split("=", 1)[1].strip()
    return "4.1.0"


MHERA_VERSION = read_mhera_version()


def rects_overlap(a: Tuple[int, int, int, int], b: Tuple[int, int, int, int]) -> bool:
    ax, ay, aw, ah = a
    bx, by, bw, bh = b
    return ax < bx + bw and ax + aw > bx and ay < by + bh and ay + ah > by


class Verifier:
    def __init__(self) -> None:
        self.errors: List[str] = []
        self.stats: Dict[str, Any] = {}

    def fail(self, msg: str) -> None:
        self.errors.append(msg)

    def load_mhera_known_ids(self) -> Set[str]:
        ids: Set[str] = set()
        # 1. Try Machinera repo lang directly
        mhera_lang = MHERA_REPO / "assets" / "mhera" / "lang" / "en_us.json"
        if mhera_lang.is_file():
            data = json.loads(mhera_lang.read_text(encoding="utf-8"))
            for k in data:
                parts = k.split(".")
                if len(parts) == 3 and parts[0] in ("item", "block", "fluid_type", "fluid") and parts[1] == "mhera":
                    ids.add(f"mhera:{parts[2]}")
        # 2. Also check local mhera JAR fallback if Machinera repo isn't present
        if not ids:
            jar_name = f"mhera-neoforge-1.21.1-{MHERA_VERSION}.jar"
            jar_candidates = [
                REPO_ROOT.parent / ".mhera-libs" / jar_name,
                REPO_ROOT.parent / "Ecolera" / ".mhera-libs" / jar_name,
                REPO_ROOT.parent / "Transitera" / ".mhera-deps" / jar_name,
            ]
            for jc in jar_candidates:
                if jc.is_file():
                    with zipfile.ZipFile(jc) as z:
                        data = json.loads(z.read("assets/mhera/lang/en_us.json"))
                    for k in data:
                        parts = k.split(".")
                        if len(parts) == 3 and parts[0] in ("item", "block", "fluid_type", "fluid") and parts[1] == "mhera":
                            ids.add(f"mhera:{parts[2]}")
                    break
        if not ids:
            self.fail("Could not load verified Machinera IDs from ../Machinera or ../.mhera-libs")
        self.stats["mhera_known_ids"] = len(ids)
        return ids

    def _open_mhera_template(self, repo_path: Path, jar_entry: str) -> Image.Image | None:
        if repo_path.is_file():
            return Image.open(repo_path).convert("RGBA")
        jar_name = f"mhera-neoforge-1.21.1-{MHERA_VERSION}.jar"
        jar_candidates = [
            REPO_ROOT.parent / ".mhera-libs" / jar_name,
            REPO_ROOT.parent / "Ecolera" / ".mhera-libs" / jar_name,
            REPO_ROOT.parent / "Transitera" / ".mhera-deps" / jar_name,
        ]
        for jar in jar_candidates:
            if jar.is_file():
                with zipfile.ZipFile(jar) as z:
                    if jar_entry in z.namelist():
                        return Image.open(io.BytesIO(z.read(jar_entry))).convert("RGBA")
        return None

    def verify_cells_and_buckets(self) -> None:
        casing_ref = self._open_mhera_template(
            MHERA_CELL_TEMPLATE, "assets/mhera/textures/items/cell/fluid_cell.png"
        )
        win_ref = self._open_mhera_template(
            MHERA_WINDOW_TEMPLATE, "assets/mhera/textures/items/cell/fluid_cell_window.png"
        )
        bucket_ref = self._open_mhera_template(
            MHERA_BUCKET_TEMPLATE, "assets/mhera/textures/items/bucket_contents/distilled_water.png"
        )
        if casing_ref is None or win_ref is None:
            self.fail(f"Machinera cell templates missing: {MHERA_CELL_TEMPLATE}")
            return
        if bucket_ref is None:
            self.fail(f"Machinera bucket template missing: {MHERA_BUCKET_TEMPLATE}")
            return

        window_coords = {(x, y) for y in range(16) for x in range(16) if win_ref.getpixel((x, y))[3] > 0}
        casing_coords = {(x, y) for y in range(16) for x in range(16) if casing_ref.getpixel((x, y))[3] > 0} - window_coords
        bucket_mask = {(x, y) for y in range(16) for x in range(16) if bucket_ref.getpixel((x, y))[3] > 0}

        if len(casing_coords) != 140 or len(window_coords) != 40:
            self.fail(f"Unexpected Machinera cell template counts: casing={len(casing_coords)}, window={len(window_coords)}")
        if len(bucket_mask) != 24:
            self.fail(f"Unexpected Machinera bucket mask pixel count: {len(bucket_mask)}")

        cell_window_hashes: Set[bytes] = set()
        bucket_hashes: Set[bytes] = set()

        for fl in FLUIDS:
            # Verify cell
            cp = TEX_ROOT / "item" / f"{fl}_cell.png"
            if not cp.is_file():
                self.fail(f"Missing fluid cell texture: {cp}")
            else:
                im = Image.open(cp)
                if im.mode != "RGBA" or im.size != (16, 16):
                    self.fail(f"Fluid cell must be 16x16 RGBA: {cp}")
                else:
                    # All non-window pixels (including exact 140 casing pixels and transparent background) must match casing_ref byte-for-byte
                    for y in range(16):
                        for x in range(16):
                            if (x, y) not in window_coords:
                                if im.getpixel((x, y)) != casing_ref.getpixel((x, y)):
                                    self.fail(f"Fluid cell {fl}_cell.png modified non-window pixel ({x},{y})")
                                    break
                    win_pixels = [im.getpixel((x, y)) for (x, y) in sorted(window_coords)]
                    if any(p[3] != 255 for p in win_pixels):
                        self.fail(f"Fluid cell {fl}_cell.png has transparent pixel inside 40px window")
                    cell_window_hashes.add(bytes(b for p in win_pixels for b in p))

            # Verify bucket_contents
            bp = TEX_ROOT / "item" / "bucket_contents" / f"{fl}.png"
            if not bp.is_file():
                self.fail(f"Missing bucket contents texture: {bp}")
            else:
                im = Image.open(bp)
                if im.mode != "RGBA" or im.size != (16, 16):
                    self.fail(f"Bucket contents must be 16x16 RGBA: {bp}")
                else:
                    actual_mask = {(x, y) for y in range(16) for x in range(16) if im.getpixel((x, y))[3] > 0}
                    if actual_mask != bucket_mask:
                        self.fail(f"Bucket contents {fl}.png mask mismatch: got {len(actual_mask)} px vs expected 24 px")
                    bucket_hashes.add(im.tobytes())

        if len(cell_window_hashes) != len(FLUIDS):
            self.fail("Fluid cell windows are not distinct across all fluids")
        if len(bucket_hashes) != len(FLUIDS):
            self.fail("Bucket contents textures are not distinct across all fluids")

    def verify_textures(self) -> None:
        pngs = sorted(TEX_ROOT.rglob("*.png"))
        mcmetas = sorted(TEX_ROOT.rglob("*.mcmeta"))
        self.stats["png_count"] = len(pngs)
        self.stats["mcmeta_count"] = len(mcmetas)

        for p in pngs:
            rel = p.relative_to(TEX_ROOT).as_posix()
            if not PATH_RE.match(rel):
                self.fail(f"Illegal texture path: {rel}")
            with Image.open(p) as im:
                im.load()
                if im.mode != "RGBA":
                    self.fail(f"Texture not RGBA ({im.mode}): {rel}")

        # Fluid strips & .mcmeta
        for fl in FLUIDS:
            for suffix, expected_size in [("still", (16, 512)), ("flow", (32, 1024))]:
                fp = TEX_ROOT / "block" / "fluid" / f"{fl}_{suffix}.png"
                mp = Path(str(fp) + ".mcmeta")
                if not fp.is_file():
                    self.fail(f"Missing fluid strip: {fp}")
                else:
                    with Image.open(fp) as im:
                        if im.size != expected_size:
                            self.fail(f"Fluid strip {fp.name} size {im.size} != {expected_size}")
                if not mp.is_file():
                    self.fail(f"Missing fluid mcmeta: {mp}")
                else:
                    meta = json.loads(mp.read_text(encoding="utf-8"))
                    if "animation" not in meta:
                        self.fail(f"Invalid fluid mcmeta: {mp}")

        # Static inventory / idle faces and three synchronized work strips per machine.
        self.stats["machine_animations"] = 0
        for m in MACHINES:
            for face in ("front", "side", "top", "bottom", "front_lit", "side_lit", "top_lit"):
                bp = TEX_ROOT / "block" / f"{m}_{face}.png"
                mp = bp.with_suffix(".png.mcmeta")
                if not bp.is_file():
                    self.fail(f"Missing machine block texture: {bp}")
                    continue
                with Image.open(bp) as im:
                    if not face.endswith("_lit"):
                        if im.size != (16, 16) or mp.exists():
                            self.fail(f"Expected a static 16x16 face: {bp.name}")
                        continue
                    if im.size != (16, 16 * FRAMES) or im.getextrema()[-1] != (255, 255):
                        self.fail(f"Invalid work strip size or opacity: {bp.name}")
                        continue
                    if not mp.is_file() or json.loads(mp.read_text()) != {"animation": {"frametime": TICKS}}:
                        self.fail(f"Missing or out-of-sync work animation: {mp.name}")
                    # The upgrader's side and front UVs omit rows 0-3.
                    y0 = 4 if m == "mana_enchantment_upgrader" and face != "top_lit" else 0
                    frames = {im.crop((0, y + y0, 16, y + 16)).tobytes() for y in range(0, im.height, 16)}
                    if len(frames) < 3:
                        self.fail(f"Work strip has no visible motion: {bp.name}")
                    self.stats["machine_animations"] += 1

        # Standalone item textures (excluding cells & buckets checked separately)
        non_fluid_items = [x for x in STANDALONE_ITEMS if x not in NAMED_CELLS and x not in BUCKETS]
        non_fluid_items.remove("radiant_copper_gloves")  # Tinted by the game from the optional Aether pack.
        non_fluid_items.append("quantum_saber_active")
        for it in non_fluid_items:
            ip = TEX_ROOT / "item" / f"{it}.png"
            if not ip.is_file():
                self.fail(f"Missing item texture: {ip}")
            else:
                with Image.open(ip) as im:
                    if im.size != (16, 16):
                        self.fail(f"Item texture {ip.name} must be 16x16, got {im.size}")
                    opaque = sum(1 for y in range(16) for x in range(16) if im.getpixel((x, y))[3] > 0)
                    if opaque < 16:
                        self.fail(f"Item texture {ip.name} looks blank ({opaque} opaque pixels)")

        with Image.open(TEX_ROOT / "item/quantum_saber.png") as hilt, Image.open(TEX_ROOT / "item/quantum_saber_active.png") as blade:
            if hilt.getbbox()[1] < 6 or blade.getbbox()[1] != 0:
                self.fail("The inactive saber must show just the grip, and the active blade must reach the tip")
            if any(hilt.getpixel((x,y)) != blade.getpixel((x,y)) for x in range(16) for y in range(16)
                   if hilt.getpixel((x,y))[3]):
                self.fail("The saber hilt moved when activated")

        # Never let a highlight enlarge the silhouette or flash outside the corresponding metal.
        for item in GEAR:
            if not item.startswith("radiant_copper_") or item == "radiant_copper_gloves":
                continue
            icon = TEX_ROOT / "item" / f"{item}.png"
            strip = icon.parent / "glint" / icon.name
            meta = strip.with_suffix(".png.mcmeta")
            if not (icon.is_file() and strip.is_file() and meta.is_file()):
                self.fail(f"Missing highlight or base for {item}")
                continue
            with Image.open(icon) as base, Image.open(strip) as effect:
                frames = json.loads(meta.read_text())["animation"]["frames"]
                indices = [f["index"] if isinstance(f, dict) else f for f in frames]
                if effect.width != 16 or effect.height != 16 * len(frames) or indices != list(range(len(frames))):
                    self.fail(f"Bad highlight timing or frame count for {item}")
                elif not effect.getbbox() or any(effect.getpixel((x, y))[3] and not base.getpixel((x, y%16))[3]
                                                 for y in range(effect.height) for x in range(16)):
                    self.fail(f"Highlight is empty or extends beyond {item}")

        # 10 GUI PNGs
        for m in MACHINES:
            gp = TEX_ROOT / "gui" / f"{m}.png"
            if not gp.is_file():
                self.fail(f"Missing GUI texture: {gp}")
            else:
                with Image.open(gp) as im:
                    if im.size != (256, 256):
                        self.fail(f"GUI {gp.name} must be 256x256, got {im.size}")

    def verify_gui_coordinates(self) -> None:
        if not GUI_COORDS_PATH.is_file():
            self.fail(f"Missing gui_coordinates.json: {GUI_COORDS_PATH}")
            return
        coords = json.loads(GUI_COORDS_PATH.read_text(encoding="utf-8"))
        self.stats["gui_count"] = len(coords)

        for m in MACHINES:
            if m not in coords:
                self.fail(f"Machine {m} missing from gui_coordinates.json")
                continue
            spec = coords[m]
            px0, py0, pw, ph = spec["panel"]
            expected_panel = [0, 0, 176, 192] if m == "mana_enchantment_upgrader" else [0, 0, 176, 166]
            if spec["panel"] != expected_panel:
                self.fail(f"GUI {m} panel {spec['panel']} != expected {expected_panel}")

            # Collect all panel-resident widget rectangles for bounds & pairwise overlap check
            panel_widgets: List[Tuple[str, Tuple[int, int, int, int]]] = []
            for bname, bar in spec.get("bars", {}).items():
                panel_widgets.append((f"bar:{bname}", tuple(bar["frame"])))
            for tname, tank in spec.get("tanks", {}).items():
                panel_widgets.append((f"tank:{tname}", tuple(tank["frame"])))
            for sname, sdata in spec.get("slots", {}).items():
                if isinstance(sdata, list):
                    for idx, entry in enumerate(sdata):
                        panel_widgets.append((f"slot:{sname}[{idx}]", tuple(entry["frame"])))
                else:
                    panel_widgets.append((f"slot:{sname}", tuple(sdata["frame"])))
            for bname, rect in spec.get("buttons", {}).items():
                panel_widgets.append((f"btn:{bname}", tuple(rect)))
            for iname, rect in spec.get("indicators", {}).items():
                if iname == "resonance_icon":
                    # Intentionally centered inside resonance_lcd
                    continue
                panel_widgets.append((f"ind:{iname}", tuple(rect)))
            if "list" in spec:
                panel_widgets.append(("list:enchant_list_area", tuple(spec["list"]["enchant_list_area"])))
                panel_widgets.append(("list:scroll_track", tuple(spec["list"]["scroll_track"])))
            inv = spec["player_inventory"]
            panel_widgets.append(("player_inventory", tuple(inv["bezel"])))

            # Bounds check
            for wname, (x, y, w, h) in panel_widgets:
                if x < px0 or y < py0 or x + w > px0 + pw or y + h > py0 + ph or w <= 0 or h <= 0:
                    self.fail(f"GUI {m} widget {wname} {(x, y, w, h)} out of panel bounds {spec['panel']}")

            # Pairwise overlap check
            for i in range(len(panel_widgets)):
                n1, r1 = panel_widgets[i]
                for j in range(i + 1, len(panel_widgets)):
                    n2, r2 = panel_widgets[j]
                    if rects_overlap(r1, r2):
                        self.fail(f"GUI {m} overlapping widgets: {n1} {r1} vs {n2} {r2}")

            # Sprite bounds, panel non-overlap, and sprite-vs-sprite non-overlap
            sprites = [(k, tuple(v)) for k, v in spec.get("sprites", {}).items()]
            for spname, (sx, sy, sw, sh) in sprites:
                if sx < 0 or sy < 0 or sx + sw > 256 or sy + sh > 256 or sw <= 0 or sh <= 0:
                    self.fail(f"GUI {m} sprite {spname} {(sx, sy, sw, sh)} out of 256x256 bounds")
                if rects_overlap((sx, sy, sw, sh), (px0, py0, pw, ph)):
                    self.fail(f"GUI {m} sprite {spname} {(sx, sy, sw, sh)} overlaps panel {spec['panel']}")
            for i in range(len(sprites)):
                n1, r1 = sprites[i]
                for j in range(i + 1, len(sprites)):
                    n2, r2 = sprites[j]
                    if rects_overlap(r1, r2):
                        self.fail(f"GUI {m} overlapping sprites: {n1} {r1} vs {n2} {r2}")

    def verify_sources_md(self) -> None:
        if not SOURCES_MD_PATH.is_file():
            self.fail("Missing assets/SOURCES.md")
            return
        registered: Set[str] = set()
        for line in SOURCES_MD_PATH.read_text(encoding="utf-8").splitlines():
            cells = [c.strip().strip("`") for c in line.split("|") if c.strip()]
            if len(cells) >= 2 and cells[1] == "new":
                registered.add(cells[0])

        actual: Set[str] = set()
        for p in ASSETS_ROOT.rglob("*"):
            if p.is_file() and not p.name.startswith(".") and p.suffix not in (".md", ".csv"):
                actual.add(p.relative_to(REPO_ROOT).as_posix())

        self.stats["sources_registered"] = len(registered)
        self.stats["assets_actual"] = len(actual)

        for missing in sorted(actual - registered):
            self.fail(f"Asset missing from assets/SOURCES.md: {missing}")
        for stale in sorted(registered - actual):
            self.fail(f"Stale entry in assets/SOURCES.md (file missing): {stale}")

    def verify_wikiera(self, mhera_ids: Set[str]) -> None:
        book_path = WIKI_ROOT / "book.json"
        if not book_path.is_file():
            self.fail("Missing assets/avera/era_wiki/book.json")
            return
        book = json.loads(book_path.read_text(encoding="utf-8"))
        if book.get("id") != "avera" or book.get("order") != 60 or book.get("accent_color") != "#58C4E8":
            self.fail(f"book.json metadata mismatch: {book}")

        expected_cats = {
            "getting_started",
            "equipment",
            "converters_generators",
            "fabrication_machines",
            "combat_machines",
            "fluids",
            "molds_materials",
            "enchantments",
            "boss_seals",
            "twilight_seals",
            "aether_seals",
        }
        cat_files = {p.stem: p for p in sorted((WIKI_ROOT / "categories").glob("*.json"))}
        actual_cats = set(cat_files.keys())
        if actual_cats != expected_cats:
            self.fail(f"Wikiera categories mismatch: actual={actual_cats} expected={expected_cats}")
        for cid, cpath in cat_files.items():
            cdoc = json.loads(cpath.read_text(encoding="utf-8"))
            parent_id = cdoc.get("parent", "")
            if parent_id and parent_id not in expected_cats:
                self.fail(f"Wikiera category {cid} references unknown parent category: {parent_id}")

        zh_dir = WIKI_ROOT / "entries" / "zh_cn"
        en_dir = WIKI_ROOT / "entries" / "en_us"
        zh_files = {p.stem: p for p in sorted(zh_dir.glob("*.json"))}
        en_files = {p.stem: p for p in sorted(en_dir.glob("*.json"))}
        self.stats["wiki_categories"] = len(actual_cats)
        self.stats["wiki_entries_zh"] = len(zh_files)
        self.stats["wiki_entries_en"] = len(en_files)

        if len(zh_files) != 40 or set(zh_files.keys()) != set(en_files.keys()):
            self.fail(f"Wikiera entries must be 40 symmetric zh_cn/en_us pairs; got zh={len(zh_files)}, en={len(en_files)}")
            return

        valid_anchors: Set[str] = set()
        entry_bound_items: Set[str] = set()
        link_re = re.compile(r"§<link;([^;>]+);[^>]+>")

        for eid in sorted(zh_files.keys()):
            zh_text = zh_files[eid].read_text(encoding="utf-8")
            en_text = en_files[eid].read_text(encoding="utf-8")
            for lang, txt in [("zh_cn", zh_text), ("en_us", en_text)]:
                if UPPERCASE_MODID_RE.search(txt):
                    self.fail(f"Wikiera {lang}/{eid}.json contains forbidden uppercase mod ID")
                for mid in MHERA_ID_RE.findall(txt):
                    if mid not in mhera_ids:
                        self.fail(f"Wikiera {lang}/{eid}.json references unknown Machinera ID: {mid}")

            zd = json.loads(zh_text)
            ed = json.loads(en_text)
            if zd.get("id") != eid or ed.get("id") != eid:
                self.fail(f"Wikiera entry {eid} mismatched id field")
            if zd.get("category") != ed.get("category") or zd.get("category") not in expected_cats:
                self.fail(f"Wikiera entry {eid} category mismatch/invalid")
            if zd.get("order") != ed.get("order") or zd.get("icon") != ed.get("icon"):
                self.fail(f"Wikiera entry {eid} order/icon asymmetric between zh_cn and en_us")
            if zd.get("item_bindings") != ed.get("item_bindings"):
                self.fail(f"Wikiera entry {eid} item_bindings asymmetric between zh_cn and en_us")
            entry_bound_items.update(zd.get("item_bindings", []))

            z_secs = [s["id"] for s in zd.get("sections", [])]
            e_secs = [s["id"] for s in ed.get("sections", [])]
            if z_secs != e_secs or not z_secs:
                self.fail(f"Wikiera entry {eid} section anchors asymmetric: zh={z_secs} vs en={e_secs}")
            elif z_secs[0] != "overview":
                self.fail(f"Wikiera entry {eid} first section must be 'overview', got {z_secs[0]!r}")
            for sec_id in z_secs:
                valid_anchors.add(f"avera:{eid}#{sec_id}")

        for eid in sorted(zh_files.keys()):
            for lang, fpath in [("zh_cn", zh_files[eid]), ("en_us", en_files[eid])]:
                for target in link_re.findall(fpath.read_text(encoding="utf-8")):
                    if target.startswith("avera:") and target not in valid_anchors:
                        self.fail(f"Wikiera {lang}/{eid}.json broken internal link anchor: {target}")
                    elif target.startswith("mhera:") and not target.endswith("#overview"):
                        self.fail(f"Wikiera {lang}/{eid}.json cross-mod mhera link must target #overview: {target}")

        # Verify book.json item_bindings resolve to valid anchors and cover all key Advera items
        required_bound = (
            {f"avera:{m}" for m in MACHINES}
            | {f"avera:{fl}" for fl in FLUIDS}
            | {f"avera:{c}" for c in NAMED_CELLS}
            | {f"avera:{b}" for b in BUCKETS}
            | {f"avera:{m}" for m in MOLDS}
            | {
                "avera:divine_crystal_dust",
                "avera:anti_gravity_shard",
                "avera:unstable_mana_bomb",
                "avera:healing_spring_bomb",
                "avera:mana_coolant_cell_60k",
            }
            | {f"avera:{it}" for it in GEAR}
            | {f"avera:{s}" for s in ALL_SEALS}
        )
        book_bindings = book.get("item_bindings", {})
        for item_id in sorted(required_bound):
            if item_id not in book_bindings:
                self.fail(f"book.json item_bindings missing: {item_id}")
            elif book_bindings[item_id] not in valid_anchors:
                self.fail(f"book.json item_bindings target invalid anchor: {item_id} -> {book_bindings[item_id]}")
            if item_id not in entry_bound_items:
                self.fail(f"Wikiera entries item_bindings missing: {item_id}")

    def verify_target_datagen(self, target: str, out_dir: Path, mhera_ids: Set[str]) -> None:
        cfg = TargetConfig(target)
        generate_target(target, out_dir)
        assets_dir = out_dir / "assets" / "avera"
        data_dir = out_dir / "data" / "avera"

        # Parse all JSONs & verify lowercase paths + Machinera IDs
        for jp in sorted(out_dir.rglob("*.json")):
            rel = jp.relative_to(out_dir).as_posix()
            if not PATH_RE.match(rel):
                self.fail(f"[{target}] Illegal JSON path: {rel}")
            raw = jp.read_text(encoding="utf-8")
            try:
                json.loads(raw)
            except Exception as exc:
                self.fail(f"[{target}] Invalid JSON {rel}: {exc}")
                continue
            for mid in MHERA_ID_RE.findall(raw):
                if mid not in mhera_ids:
                    self.fail(f"[{target}] {rel} references unknown Machinera ID: {mid}")

        # Lang symmetry & coverage
        zh = json.loads((assets_dir / "lang" / "zh_cn.json").read_text(encoding="utf-8"))
        en = json.loads((assets_dir / "lang" / "en_us.json").read_text(encoding="utf-8"))
        if set(zh.keys()) != set(en.keys()):
            self.fail(f"[{target}] Lang key mismatch: zh-en={set(zh)-set(en)} en-zh={set(en)-set(zh)}")
        for lname, tbl in [("zh_cn", zh), ("en_us", en)]:
            for k, v in tbl.items():
                if not isinstance(v, str) or not v.strip():
                    self.fail(f"[{target}] Empty lang value in {lname}: {k}")
                if UPPERCASE_MODID_RE.search(v):
                    self.fail(f"[{target}] Uppercase mod ID in {lname}[{k}]: {v}")
        for m in MACHINES:
            for prefix in ("block.avera.", "container.avera."):
                if f"{prefix}{m}" not in en:
                    self.fail(f"[{target}] Missing lang key: {prefix}{m}")
        for fl in FLUIDS:
            for prefix in ("block.avera.", "fluid_type.avera.", "fluid.avera."):
                if f"{prefix}{fl}" not in en:
                    self.fail(f"[{target}] Missing lang key: {prefix}{fl}")
        for it in STANDALONE_ITEMS:
            if f"item.avera.{it}" not in en:
                self.fail(f"[{target}] Missing lang key: item.avera.{it}")
        for ench in ("arcane_strike", "decay"):
            if f"enchantment.avera.{ench}" not in en:
                self.fail(f"[{target}] Missing enchantment lang key: {ench}")

        # Blockstates & models -> texture resolution
        for machine in MACHINES:
            def model_json(kind: str, suffix: str = "") -> Dict[str, Any]:
                return json.loads((assets_dir / "models" / kind / f"{machine}{suffix}.json").read_text())

            base = f"avera:block/{machine}"
            if model_json("item").get("parent") != base:
                self.fail(f"[{target}] Machine item should use the idle model: {machine}")
            variants = json.loads((assets_dir / "blockstates" / f"{machine}.json").read_text())["variants"]
            for lit, suffix in (("false", ""), ("true", "_lit")):
                for i, side in enumerate(("north", "east", "south", "west")):
                    variant = variants.get(f"facing={side},lit={lit}", {})
                    if variant.get("model") != base + suffix or variant.get("y", 0) != i * 90:
                        self.fail(f"[{target}] Incorrect model for {machine}, facing={side},lit={lit}")
                textures = model_json("block", suffix)["textures"]
                for face, sprite in (("north", "front"), ("up", "top"), ("east", "side"), ("west", "side"), ("south", "side")):
                    if textures.get(face) != f"{base}_{sprite}{suffix}":
                        self.fail(f"[{target}] Wrong {face} texture on {machine}{suffix}")
                if textures.get("particle") != f"{base}_side" or textures.get("down") != f"{base}_bottom":
                    self.fail(f"[{target}] Expected static bottom and particle for {machine}{suffix}")

        for bs in sorted((assets_dir / "blockstates").glob("*.json")):
            doc = json.loads(bs.read_text(encoding="utf-8"))
            for state_key, entry in doc.get("variants", {}).items():
                m = entry.get("model", "")
                if m.startswith("avera:"):
                    mp = assets_dir / "models" / f"{m.split(':', 1)[1]}.json"
                    if not mp.is_file():
                        self.fail(f"[{target}] Blockstate {bs.name} ({state_key}) references missing model {m}")
        for mp in sorted((assets_dir / "models").rglob("*.json")):
            doc = json.loads(mp.read_text(encoding="utf-8"))
            parent = doc.get("parent", "")
            if parent.startswith("avera:"):
                pp = assets_dir / "models" / f"{parent.split(':', 1)[1]}.json"
                if not pp.is_file():
                    self.fail(f"[{target}] Model {mp.name} references missing parent {parent}")
            for _, tval in doc.get("textures", {}).items():
                if tval.startswith("avera:"):
                    tp = TEX_ROOT / f"{tval.split(':', 1)[1]}.png"
                    if not tp.is_file():
                        self.fail(f"[{target}] Model {mp.name} references missing texture {tval}")

        glove = json.loads((assets_dir / "models/item/radiant_copper_gloves.json").read_text())
        if glove["textures"] != {"layer0": "aether:item/accessories/iron_gloves"}:
            self.fail(f"[{target}] Gloves must use the installed Aether iron glove model texture")
        idle = json.loads((assets_dir / "models/item/quantum_saber.json").read_text())
        active = json.loads((assets_dir / "models/item/quantum_saber_active.json").read_text())
        for name, obj in (("quantum_saber", idle), ("quantum_saber_active", active)):
            if obj.get("textures") != {"particle": f"avera:item/{name}"}:
                self.fail(f"[{target}] Unexpected particle texture for {name}")
            if not cfg.is_26x and obj.get("parent") != "builtin/entity":
                self.fail(f"[{target}] {name} must dispatch to the custom item renderer")
        for view in ("firstperson", "thirdperson"):
            display = idle.get("display", {})
            for hand in ("righthand", "lefthand"):
                key = f"{view}_{hand}"
                if key not in display or display[key] != active.get("display", {}).get(key):
                    self.fail(f"[{target}] Saber hilt moves on toggle in {key}")
            right = display.get(view + "_righthand", {})
            left = display.get(view + "_lefthand", {})
            angles = right.get("rotation", [])
            if (len(angles) != 3 or left.get("rotation") != [angles[0], -angles[1], -angles[2]]
                    or left.get("translation") != right.get("translation") or left.get("scale") != right.get("scale")):
                self.fail(f"[{target}] Saber {view} hand transforms must mirror each other")
        if cfg.is_26x:
            switch = json.loads((assets_dir / "items/quantum_saber.json").read_text())["model"]
            if (switch.get("type") != "minecraft:condition" or switch.get("component") != "avera:saber_active"
                    or switch.get("property") != "minecraft:has_component"):
                self.fail(f"[{target}] Incorrect saber component switch")
            for key, name in (("on_true", "quantum_saber_active"), ("on_false", "quantum_saber")):
                if switch.get(key) != {"type": "minecraft:special", "base": f"avera:item/{name}",
                                       "model": {"type": "avera:quantum_saber"}}:
                    self.fail(f"[{target}] Incorrect saber special model for {key}")
        elif idle.get("overrides") != [{"predicate": {"avera:saber_active": 1}, "model": "avera:item/quantum_saber_active"}]:
            self.fail(f"[{target}] Incorrect saber model switch")

        # Bucket 2-layer & Cell 1-layer model contracts
        for fl in FLUIDS:
            bdoc = json.loads((assets_dir / "models" / "item" / f"{fl}_bucket.json").read_text(encoding="utf-8"))
            if bdoc.get("textures") != {"layer0": "minecraft:item/bucket", "layer1": f"avera:item/bucket_contents/{fl}"}:
                self.fail(f"[{target}] Bucket model {fl}_bucket.json invalid layers: {bdoc.get('textures')}")
            cdoc = json.loads((assets_dir / "models" / "item" / f"{fl}_cell.json").read_text(encoding="utf-8"))
            if cdoc.get("textures") != {"layer0": f"avera:item/{fl}_cell"}:
                self.fail(f"[{target}] Cell model {fl}_cell.json invalid layers: {cdoc.get('textures')}")

        # 26.x items/*.json check
        items_dir = assets_dir / "items"
        if cfg.is_26x:
            actual_defs = {p.stem for p in items_dir.glob("*.json")} if items_dir.is_dir() else set()
            expected_defs = set(ALL_ITEMS)
            if actual_defs != expected_defs:
                self.fail(f"[{target}] 26.x assets/avera/items mismatch: missing={expected_defs - actual_defs}")
        else:
            if items_dir.exists():
                self.fail(f"[{target}] Non-26.x target must not emit assets/avera/items/")

        # Strict Forge (1.19.2 & 1.20.1) vs NeoForge directory isolation!
        if cfg.is_forge:
            must_exist = [
                data_dir / "recipes",
                data_dir / "loot_tables" / "blocks",
                data_dir / "tags" / "items" / "enchantable" / "quench_weapon.json",
                data_dir / "tags" / "fluids" / "inorganic_mana.json",
                data_dir / "tags" / "entity_types" / "organic_mobs.json",
                data_dir / "tags" / "enchantments" / "upgrade_forbidden_enchantments.json",
                out_dir / "data" / "forge" / "tags" / "fluids" / "inorganic_mana.json",
                out_dir / "data" / "forge" / "tags" / "items" / "buckets" / "inorganic_mana.json",
            ]
            must_not_exist = [
                out_dir / "data" / "c",
                out_dir / "data" / "neoforge",
                data_dir / "recipe",
                data_dir / "loot_table",
                data_dir / "enchantment",
                data_dir / "tags" / "item",
                data_dir / "tags" / "block",
                data_dir / "tags" / "fluid",
                data_dir / "tags" / "entity_type",
                data_dir / "tags" / "enchantment",
            ]
            if cfg.use_data_damage_types:
                must_exist.extend([
                    out_dir / "data" / "minecraft" / "tags" / "damage_type" / "bypasses_armor.json",
                    out_dir / "data" / "minecraft" / "tags" / "damage_type" / "no_knockback.json",
                    data_dir / "damage_type" / "arcane_strike.json",
                    data_dir / "damage_type" / "unstable_mana_burn.json",
                    data_dir / "damage_type" / "unstable_mana_explosion.json",
                ])
            else:
                must_not_exist.extend([
                    data_dir / "damage_type",
                    out_dir / "data" / "minecraft" / "tags" / "damage_type",
                ])
        else:
            must_exist = [
                data_dir / "recipe",
                data_dir / "loot_table" / "blocks",
                data_dir / "tags" / "item" / "enchantable" / "quench_weapon.json",
                data_dir / "tags" / "fluid" / "inorganic_mana.json",
                data_dir / "tags" / "entity_type" / "organic_mobs.json",
                data_dir / "tags" / "enchantment" / "upgrade_forbidden_enchantments.json",
                out_dir / "data" / "c" / "tags" / "fluid" / "inorganic_mana.json",
                out_dir / "data" / "minecraft" / "tags" / "damage_type" / "bypasses_armor.json",
                data_dir / "damage_type" / "arcane_strike.json",
                data_dir / "damage_type" / "unstable_mana_burn.json",
                data_dir / "damage_type" / "unstable_mana_explosion.json",
                data_dir / "enchantment" / "arcane_strike.json",
                data_dir / "enchantment" / "decay.json",
            ]
            must_not_exist = [
                out_dir / "data" / "forge",
                data_dir / "recipes",
                data_dir / "loot_tables",
                data_dir / "tags" / "items",
                data_dir / "tags" / "blocks",
                data_dir / "tags" / "fluids",
                data_dir / "tags" / "entity_types",
                data_dir / "tags" / "enchantments",
            ]

        for p in must_exist:
            if not p.exists():
                self.fail(f"[{target}] Required path missing: {p.relative_to(out_dir)}")
        for p in must_not_exist:
            if p.exists():
                self.fail(f"[{target}] Forbidden cross-version path leaked: {p.relative_to(out_dir)}")

        # Guard against 1.20.4+ vanilla weapon tags in MC 1.19.2 & 1.20.1 quench_weapon tag
        if not cfg.has_121_items:
            qw_path = data_dir / "tags" / "items" / "enchantable" / "quench_weapon.json"
            if qw_path.is_file():
                qw_vals = json.loads(qw_path.read_text(encoding="utf-8")).get("values", [])
                for bad_tag in ("#minecraft:swords", "#minecraft:axes", "minecraft:mace"):
                    if bad_tag in qw_vals:
                        self.fail(f"[{target}] quench_weapon.json must not reference post-1.20.1 entry {bad_tag}")
                for required_item in ("minecraft:diamond_sword", "minecraft:diamond_axe", "minecraft:trident"):
                    if required_item not in qw_vals:
                        self.fail(f"[{target}] quench_weapon.json missing vanilla pre-1.21 weapon {required_item}")

        # Verify WIP blacklist never leaks into conversions, mold_rules, or fabricator_recipes
        avera_data = data_dir / "avera_data"
        for sub in ("mana_conversions", "mold_rules", "fabricator_recipes"):
            for jp in sorted((avera_data / sub).glob("*.json")):
                raw = jp.read_text(encoding="utf-8")
                for wip in WIP_BLACKLIST:
                    if wip in raw:
                        self.fail(f"[{target}] WIP blacklisted item {wip} leaked into {sub}/{jp.name}")

        # Verify critical avera_data files exist (including scute vs turtle_scute guard)
        expected_scute = "minecraft_turtle_scute.json" if cfg.has_121_items else "minecraft_scute.json"
        if not (avera_data / "mana_conversions" / expected_scute).is_file():
            self.fail(f"[{target}] Expected version-guarded scute conversion missing: {expected_scute}")
        if not (avera_data / "mhera_injections" / "mac_aether_ambrosium_shard.json").is_file():
            self.fail(f"[{target}] Missing macerator injection for aether:ambrosium_shard")
        self.verify_gravitite(out_dir, cfg)
        upgrade = json.loads((data_dir / cfg.recipe_dir / "radiant_copper_upgrade.json").read_text())
        if upgrade.get("type") != "avera:radiant_copper_upgrade":
            self.fail(f"[{target}] Missing component-preserving upgrade")
        copper = json.loads((avera_data / "chemical_reaction/radiant_copper_solution.json").read_text())
        if (copper["heat_tier"] != "medium" or copper["item_inputs"] != [{"item": "minecraft:copper_block", "count": 1}]
                or copper["fluid_inputs"] != [{"fluid": k, "amount": 200} for k in ("mhera:sulfuric_acid", "avera:unstable_mana")]
                or copper["fluid_outputs"] != [{"fluid": "avera:radiant_copper_solution", "amount": 100}]):
            self.fail(f"[{target}] Copper solution recipe does not match the reaction pool")
        dust = json.loads((avera_data / "mhera_injections/mac_radiant_copper.json").read_text())
        if (dust["machine"] != "macerator" or dust["input"] != {"item": "avera:radiant_copper_ingot", "count": 1}
                or dust["outputs"] != [{"item": "avera:radiant_copper_dust", "count": 1}]):
            self.fail(f"[{target}] Radiant copper macerator recipe is missing or incorrect")
        if not (avera_data / "chemical_reaction" / "unstable_mana.json").is_file():
            self.fail(f"[{target}] Missing chemical_reaction/unstable_mana.json")
        if not (avera_data / "chemical_reaction" / "healing_hot_spring.json").is_file():
            self.fail(f"[{target}] Missing chemical_reaction/healing_hot_spring.json")
        if not (avera_data / "generator_fuels" / "organic_natural_gas_resonance.json").is_file():
            self.fail(f"[{target}] Missing generator_fuels/organic_natural_gas_resonance.json")
        if not (avera_data / "generator_fuels" / "inorganic_natural_gas_resonance.json").is_file():
            self.fail(f"[{target}] Missing generator_fuels/inorganic_natural_gas_resonance.json")
        if not (avera_data / "fabricator_recipes" / "mana_coolant_cell_60k.json").is_file():
            self.fail(f"[{target}] Missing fabricator_recipes/mana_coolant_cell_60k.json")

    def verify_gravitite(self, out_dir: Path, cfg: TargetConfig) -> None:
        """Check both processing steps and the optional Aether tag members on every target."""
        data = out_dir / "data"
        catalog = data / "avera" / "avera_data"
        tags = data / cfg.common_ns / "tags" / cfg.tag_item_dir
        expected = {
            "ores/gravitite": [
                {"id": "aether:gravitite_ore", "required": False},
                {"id": "#aether:ores/gravitite", "required": False},
            ],
            "shards/anti_gravity": ["avera:anti_gravity_shard"],
            "dusts/ambrosium": ["avera:divine_crystal_dust"],
        }
        for path, values in expected.items():
            tag = json.loads((tags / f"{path}.json").read_text(encoding="utf-8"))
            if tag.get("replace") or tag.get("values") != values:
                self.fail(f"[{cfg.target}] Incorrect or non-optional Gravitite ingredient tag: {path}")
        mac = json.loads((catalog / "mhera_injections/mac_aether_gravitite_ore.json").read_text(encoding="utf-8"))
        pool = json.loads((catalog / "chemical_reaction/enchanted_gravitite.json").read_text(encoding="utf-8"))
        if mac.get("required_mod") != "aether" or pool.get("required_mod") != "aether":
            self.fail(f"[{cfg.target}] Gravitite recipes must require The Aether")
        if (mac["machine"] != "macerator"
                or mac["input"] != {"tag": f"{cfg.common_ns}:ores/gravitite", "count": 1}
                or mac["outputs"] != [{"item": "avera:anti_gravity_shard", "count": 1}]):
            self.fail(f"[{cfg.target}] Incorrect Gravitite Ore maceration")
        if (pool["item_inputs"] != [{"tag": f"{cfg.common_ns}:{p}", "count": 1}
                                    for p in ("shards/anti_gravity", "dusts/ambrosium")]
                or pool["fluid_inputs"] != [{"fluid": "mhera:sodium_hydroxide", "amount": 1000}]
                or pool["item_outputs"] != [{"item": "aether:enchanted_gravitite", "count": 2}]
                or pool["fluid_outputs"] or pool["heat_tier"] != "none"
                or pool["duration"] != 160 or pool["fe_per_tick"] != 64):
            self.fail(f"[{cfg.target}] Incorrect Enchanted Gravitite reaction")

    def run_all(self) -> int:
        mhera_ids = self.load_mhera_known_ids()
        self.verify_cells_and_buckets()
        self.verify_textures()
        self.verify_gui_coordinates()
        self.verify_sources_md()
        self.verify_wikiera(mhera_ids)

        with tempfile.TemporaryDirectory(prefix="avera_verify_") as tmp:
            tmp_root = Path(tmp)
            for target in TARGETS:
                self.verify_target_datagen(target, tmp_root / target, mhera_ids)

        if self.errors:
            print(f"[verify_assets] FAILED with {len(self.errors)} error(s):")
            for err in self.errors:
                print(f"  - {err}")
            return 1

        print(f"[verify_assets] PASSED all checks! stats={json.dumps(self.stats, sort_keys=True)}")
        return 0


if __name__ == "__main__":
    sys.exit(Verifier().run_all())
