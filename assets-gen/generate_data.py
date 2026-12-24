#!/usr/bin/env python3
"""Multi-version resource & data pack generator for Advera (avera).

CLI:
  python3 assets-gen/generate_data.py --target <target> --output <dir>

Targets:
  - forge-1.19.2
  - forge-1.20.1
  - neoforge-1.21.1
  - neoforge-26.1.2
  - neoforge-26.2
"""

from __future__ import annotations

import gear_data

import argparse
import json
import shutil
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

TARGETS = (
    "forge-1.19.2",
    "forge-1.20.1",
    "neoforge-1.21.1",
    "neoforge-26.1.2",
    "neoforge-26.2",
)
MOD_ID = "avera"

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

FLUIDS = [
    "inorganic_mana",
    "organic_mana",
    "unstable_mana",
    "healing_hot_spring",
    "radiant_copper_solution",
]

NAMED_CELLS = [f"{fl}_cell" for fl in FLUIDS]
BUCKETS = [f"{fl}_bucket" for fl in FLUIDS]

MOLDS = [
    "casting_mold",
    "assembly_mold",
    "fragile_casting_mold",
    "fragile_assembly_mold",
]

TF_SEALS = [
    "tf_naga_seal",
    "tf_lich_seal",
    "tf_minoshroom_seal",
    "tf_hydra_seal",
    "tf_knight_phantom_seal",
    "tf_ur_ghast_seal",
    "tf_alpha_yeti_seal",
    "tf_snow_queen_seal",
]

AETHER_SEALS = [
    "aether_slider_seal",
    "aether_valkyrie_queen_seal",
    "aether_sun_spirit_seal",
]

ALL_SEALS = TF_SEALS + AETHER_SEALS

STANDALONE_ITEMS = (
    [
        "divine_crystal_dust",
        "anti_gravity_shard",
        "unstable_mana_bomb",
        "healing_spring_bomb",
        "mana_coolant_cell_60k",
    ]
    + MOLDS
    + ALL_SEALS
    + NAMED_CELLS
    + BUCKETS
    + gear_data.GEAR
)

ALL_ITEMS = MACHINES + STANDALONE_ITEMS

WIP_BLACKLIST = [
    "twilightforest:cube_of_annihilation",
    "twilightforest:harbinger_cube",
    "twilightforest:roving_cube",
    "twilightforest:adherent",
    "iceandfire:dread_queen",
    "iceandfire:black_frost",
]


class TargetConfig:
    def __init__(self, target: str) -> None:
        if target not in TARGETS:
            raise ValueError(f"Unsupported target {target!r}; expected one of {TARGETS}")
        self.target = target
        self.is_1192 = target == "forge-1.19.2"
        self.is_1201 = target == "forge-1.20.1"
        self.is_forge = target.startswith("forge-")
        self.is_1211 = target == "neoforge-1.21.1"
        self.is_26x = target in ("neoforge-26.1.2", "neoforge-26.2")

        # Version-separated capability flags (1.20.1 is hybrid: data-driven damage_type, Java enchantments)
        self.use_plural_dirs = self.is_forge
        self.use_data_damage_types = not self.is_1192
        self.use_data_enchantments = not self.is_forge
        self.has_120_items = not self.is_1192
        self.has_121_items = not self.is_forge

        self.recipe_dir = "recipes" if self.use_plural_dirs else "recipe"
        self.loot_dir = "loot_tables" if self.use_plural_dirs else "loot_table"
        self.tag_block_dir = "blocks" if self.use_plural_dirs else "block"
        self.tag_item_dir = "items" if self.use_plural_dirs else "item"
        self.tag_fluid_dir = "fluids" if self.use_plural_dirs else "fluid"
        self.tag_entity_dir = "entity_types" if self.use_plural_dirs else "entity_type"
        self.common_ns = "forge" if self.use_plural_dirs else "c"
        self.cond_key = "conditions" if self.use_plural_dirs else "neoforge:conditions"
        self.cond_mod = "forge:mod_loaded" if self.use_plural_dirs else "neoforge:mod_loaded"
        self.cond_item = "forge:item_exists" if self.use_plural_dirs else "neoforge:item_exists"

    def glass_tag(self) -> str:
        return "#forge:glass" if self.use_plural_dirs else "#c:glass_blocks"

    def sulfur_dust_tag(self) -> str:
        return "#forge:dusts/sulfur" if self.use_plural_dirs else "#c:dusts/sulfur"

    def ingredient(self, spec: str) -> Any:
        is_tag = spec.startswith("#")
        raw = spec[1:] if is_tag else spec
        if self.is_26x:
            return f"#{raw}" if is_tag else raw
        return {"tag": raw} if is_tag else {"item": raw}

    def result(self, item_id: str, count: int = 1) -> Dict[str, Any]:
        if self.use_plural_dirs:
            return {"item": item_id, "count": count}
        return {"id": item_id, "count": count}


def write_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# =============================================================================
# 1. ASSETS: BLOCKSTATES, BLOCK/ITEM MODELS, 26.x ITEMS, BILINGUAL LANG
# =============================================================================

def h4_lit_variants(model_off: str, model_on: str) -> Dict[str, Any]:
    dirs = [("north", 0), ("east", 90), ("south", 180), ("west", 270)]
    out: Dict[str, Any] = {}
    for lit_val, model in [("false", model_off), ("true", model_on)]:
        for d, rot in dirs:
            entry: Dict[str, Any] = {"model": model}
            if rot:
                entry["y"] = rot
            out[f"facing={d},lit={lit_val}"] = entry
    return {"variants": out}


def pedestal_12px_model(textures: Dict[str, str]) -> Dict[str, Any]:
    """12px-tall pedestal matching VoxelShape(0, 0, 0, 16, 12, 16)."""
    return {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": [
            {
                "from": [0, 0, 0],
                "to": [16, 12, 16],
                "faces": {
                    "down": {"uv": [0, 0, 16, 16], "texture": "#down", "cullface": "down"},
                    "up": {"uv": [0, 0, 16, 16], "texture": "#up"},
                    "north": {"uv": [0, 4, 16, 16], "texture": "#north", "cullface": "north"},
                    "south": {"uv": [0, 4, 16, 16], "texture": "#south", "cullface": "south"},
                    "west": {"uv": [0, 4, 16, 16], "texture": "#west", "cullface": "west"},
                    "east": {"uv": [0, 4, 16, 16], "texture": "#east", "cullface": "east"},
                },
            }
        ],
    }


def generate_assets(out_root: Path, cfg: TargetConfig) -> int:
    count = 0
    assets = out_root / "assets" / MOD_ID

    def emit(rel: str, obj: Any) -> None:
        nonlocal count
        write_json(assets / rel, obj)
        count += 1

    # 10 Machines
    for m in MACHINES:
        emit(f"blockstates/{m}.json", h4_lit_variants(f"{MOD_ID}:block/{m}", f"{MOD_ID}:block/{m}_lit"))
        base = f"{MOD_ID}:block/{m}"
        for suffix in ("", "_lit"):
            side = f"{base}_side{suffix}"
            textures = {
                "up": f"{base}_top{suffix}",
                "down": f"{base}_bottom",
                "north": f"{base}_front{suffix}",
                "south": side, "east": side, "west": side,
                "particle": f"{base}_side",
            }
            if m == "mana_enchantment_upgrader":
                model = pedestal_12px_model(textures)
            else:
                model = {"parent": "minecraft:block/cube", "textures": textures}
            emit(f"models/block/{m}{suffix}.json", model)
        emit(f"models/item/{m}.json", {"parent": f"{MOD_ID}:block/{m}"})

    # 4 Fluid blocks
    for fl in FLUIDS:
        emit(f"blockstates/{fl}.json", {"variants": {"": {"model": f"{MOD_ID}:block/{fl}"}}})
        emit(
            f"models/block/{fl}.json",
            {"parent": "minecraft:block/block", "textures": {"particle": f"{MOD_ID}:block/fluid/{fl}_still"}},
        )

    # Standalone items (cells, buckets, wafer/dust/bomb, molds, seals)
    gear_data.equipment_models(emit, cfg)
    for item_id in STANDALONE_ITEMS:
        if item_id in gear_data.GEAR:
            continue
        if item_id in BUCKETS:
            fl = item_id[: -len("_bucket")]
            layers = {
                "layer0": "minecraft:item/bucket",
                "layer1": f"{MOD_ID}:item/bucket_contents/{fl}",
            }
        else:
            layers = {"layer0": f"{MOD_ID}:item/{item_id}"}
        emit(f"models/item/{item_id}.json", {"parent": "minecraft:item/generated", "textures": layers})

    # NeoForge 26.1.2 / 26.2 item model definitions (assets/avera/items/*.json)
    if cfg.is_26x:
        for all_id in ALL_ITEMS:
            if all_id in gear_data.GEAR:
                continue
            emit(
                f"items/{all_id}.json",
                {"model": {"type": "minecraft:model", "model": f"{MOD_ID}:item/{all_id}"}},
            )

    # Bilingual lang files
    zh, en = build_lang_tables()
    emit("lang/zh_cn.json", zh)
    emit("lang/en_us.json", en)

    return count


def build_lang_tables() -> Tuple[Dict[str, str], Dict[str, str]]:
    pairs: List[Tuple[str, str, str]] = [
        # Creative Tab
        ("itemGroup.avera", "冒险纪元", "Advera"),
        ("itemGroup.avera.main", "冒险纪元", "Advera"),

        # 10 Machines (block + container)
        ("block.avera.solar_mana_converter", "太阳能怪物材料转化机", "Solar Mana Converter"),
        ("block.avera.thermal_mana_converter", "热能怪物材料转化机", "Thermal Mana Converter"),
        ("block.avera.mana_fluid_generator", "魔力流体发电机", "Mana Fluid Generator"),
        ("block.avera.mold_press", "模具机", "Mold Press"),
        ("block.avera.mana_caster", "熔铸机", "Mana Caster"),
        ("block.avera.mana_assembler", "组装机", "Mana Assembler"),
        ("block.avera.high_voltage_executioner", "高压处决台", "High-Voltage Executioner"),
        ("block.avera.mana_quencher", "淬火机", "Mana Quencher"),
        ("block.avera.mana_bomb_maker", "魔力炸药机", "Mana Bomb Maker"),
        ("block.avera.mana_enchantment_upgrader", "魔力升级台", "Mana Enchantment Upgrader"),

        ("container.avera.solar_mana_converter", "太阳能怪物材料转化机", "Solar Mana Converter"),
        ("container.avera.thermal_mana_converter", "热能怪物材料转化机", "Thermal Mana Converter"),
        ("container.avera.mana_fluid_generator", "魔力流体发电机", "Mana Fluid Generator"),
        ("container.avera.mold_press", "模具机", "Mold Press"),
        ("container.avera.mana_caster", "熔铸机", "Mana Caster"),
        ("container.avera.mana_assembler", "组装机", "Mana Assembler"),
        ("container.avera.high_voltage_executioner", "高压处决台", "High-Voltage Executioner"),
        ("container.avera.mana_quencher", "淬火机", "Mana Quencher"),
        ("container.avera.mana_bomb_maker", "魔力炸药机", "Mana Bomb Maker"),
        ("container.avera.mana_enchantment_upgrader", "魔力升级台", "Mana Enchantment Upgrader"),

        # 4 Fluids (block, fluid_type, fluid, cell, bucket)
        ("block.avera.inorganic_mana", "无机魔力流体", "Inorganic Mana Fluid"),
        ("block.avera.organic_mana", "有机魔力流体", "Organic Mana Fluid"),
        ("block.avera.unstable_mana", "不稳定魔力流体", "Unstable Mana Fluid"),
        ("block.avera.healing_hot_spring", "治愈温泉水", "Healing Hot Spring Water"),

        ("fluid_type.avera.inorganic_mana", "无机魔力流体", "Inorganic Mana Fluid"),
        ("fluid_type.avera.organic_mana", "有机魔力流体", "Organic Mana Fluid"),
        ("fluid_type.avera.unstable_mana", "不稳定魔力流体", "Unstable Mana Fluid"),
        ("fluid_type.avera.healing_hot_spring", "治愈温泉水", "Healing Hot Spring Water"),

        ("fluid.avera.inorganic_mana", "无机魔力流体", "Inorganic Mana Fluid"),
        ("fluid.avera.organic_mana", "有机魔力流体", "Organic Mana Fluid"),
        ("fluid.avera.unstable_mana", "不稳定魔力流体", "Unstable Mana Fluid"),
        ("fluid.avera.healing_hot_spring", "治愈温泉水", "Healing Hot Spring Water"),

        ("item.avera.inorganic_mana_cell", "无机魔力流体单元", "Inorganic Mana Cell"),
        ("item.avera.organic_mana_cell", "有机魔力流体单元", "Organic Mana Cell"),
        ("item.avera.unstable_mana_cell", "不稳定魔力流体单元", "Unstable Mana Cell"),
        ("item.avera.healing_hot_spring_cell", "治愈温泉水单元", "Healing Hot Spring Cell"),

        ("item.avera.inorganic_mana_bucket", "无机魔力流体桶", "Inorganic Mana Bucket"),
        ("item.avera.organic_mana_bucket", "有机魔力流体桶", "Organic Mana Bucket"),
        ("item.avera.unstable_mana_bucket", "不稳定魔力流体桶", "Unstable Mana Bucket"),
        ("item.avera.healing_hot_spring_bucket", "治愈温泉水桶", "Healing Hot Spring Bucket"),

        # Alchemy, Bomb, Reactor & Molds
        ("item.avera.divine_crystal_dust", "神能晶片粉", "Ambrosium Shard Dust"),
        ("item.avera.anti_gravity_shard", "反重力碎片", "Anti-Gravity Shard"),
        ("item.avera.unstable_mana_bomb", "不稳定魔力炸弹", "Unstable Mana Bomb"),
        ("item.avera.healing_spring_bomb", "温泉净愈弹", "Healing Spring Bomb"),
        ("item.avera.mana_coolant_cell_60k", "魔导温泉冷却单元（60k）", "Mana Spring Coolant Cell (60k)"),
        ("item.avera.casting_mold", "熔铸模具", "Casting Mold"),
        ("item.avera.assembly_mold", "组装模具", "Assembly Mold"),
        ("item.avera.fragile_casting_mold", "易碎熔铸模具", "Fragile Casting Mold"),
        ("item.avera.fragile_assembly_mold", "易碎组装模具", "Fragile Assembly Mold"),

        # 11 BOSS Rematch Seals
        ("item.avera.tf_naga_seal", "娜迦重战印记", "Naga Rematch Seal"),
        ("item.avera.tf_lich_seal", "巫妖重战印记", "Lich Rematch Seal"),
        ("item.avera.tf_minoshroom_seal", "米诺菇重战印记", "Minoshroom Rematch Seal"),
        ("item.avera.tf_hydra_seal", "九头蛇重战印记", "Hydra Rematch Seal"),
        ("item.avera.tf_knight_phantom_seal", "幻影骑士重战印记", "Knight Phantom Rematch Seal"),
        ("item.avera.tf_ur_ghast_seal", "暮初恶魂重战印记", "Ur-Ghast Rematch Seal"),
        ("item.avera.tf_alpha_yeti_seal", "雪怪首领重战印记", "Alpha Yeti Rematch Seal"),
        ("item.avera.tf_snow_queen_seal", "冰雪女王重战印记", "Snow Queen Rematch Seal"),
        ("item.avera.aether_slider_seal", "滑行魔石重战印记", "Slider Rematch Seal"),
        ("item.avera.aether_valkyrie_queen_seal", "武神女王重战印记", "Valkyrie Queen Rematch Seal"),
        ("item.avera.aether_sun_spirit_seal", "烈阳巨灵重战印记", "Sun Spirit Rematch Seal"),

        # Entities
        ("entity.avera.unstable_mana_bomb", "不稳定魔力炸弹", "Unstable Mana Bomb"),
        ("entity.avera.healing_spring_bomb", "温泉净愈弹", "Healing Spring Bomb"),

        # Exclusive Enchantments
        ("enchantment.avera.arcane_strike", "附术", "Arcane Strike"),
        ("enchantment.avera.arcane_strike.desc", "近战攻击额外造成原伤害 20%/50%/100% 的穿透护甲法术伤害。", "Melee hits deal an extra 20%/50%/100% armor-bypassing magic damage."),
        ("enchantment.avera.decay", "衰变", "Decay"),
        ("enchantment.avera.decay.desc", "近战攻击施加 4 秒凋零 I / II / IV 效果。", "Melee hits inflict 4 seconds of Wither I / II / IV."),

        # Damage Types
        ("death.attack.avera.arcane_strike", "%1$s 被奥术魔力击穿了灵魂", "%1$s was pierced by arcane mana"),
        ("death.attack.avera.arcane_strike.player", "%1$s 在与 %2$s 的战斗中被附术魔力击穿", "%1$s was pierced by %2$s's Arcane Strike"),
        ("death.attack.avera.unstable_mana_burn", "%1$s 溶解在不稳定魔力流体中", "%1$s dissolved in Unstable Mana Fluid"),
        ("death.attack.avera.unstable_mana_burn.player", "%1$s 在逃离 %2$s 时坠入不稳定魔力流体", "%1$s fell into Unstable Mana Fluid while escaping %2$s"),
        ("death.attack.avera.unstable_mana_explosion", "%1$s 被不稳定魔力炸弹震碎", "%1$s was shattered by an Unstable Mana Bomb"),
        ("death.attack.avera.unstable_mana_explosion.player", "%1$s 被 %2$s 投掷的不稳定魔力炸弹震碎", "%1$s was shattered by %2$s's Unstable Mana Bomb"),

        # GUI & Status Strings
        ("gui.avera.energy", "能量：%1$s / %2$s FE", "Energy: %1$s / %2$s FE"),
        ("gui.avera.heat", "热量：%1$s / %2$s HU", "Heat: %1$s / %2$s HU"),
        ("gui.avera.heat_rate", "吸热速率：%1$s HU/t", "Heat Intake: %1$s HU/t"),
        ("gui.avera.fluid", "%1$s：%2$s / %3$s mB", "%1$s: %2$s / %3$s mB"),
        ("gui.avera.fluid.empty", "空槽（%1$s mB）", "Empty (%1$s mB)"),
        ("gui.avera.sun.lit", "日照充足（运行中）", "Sunlight Active"),
        ("gui.avera.sun.blocked", "天空受阻或非白昼", "Sky Blocked or Night"),
        ("gui.avera.routing.face", "%1$s · %2$s", "%1$s · %2$s"),
        ("gui.avera.routing.relative.up", "顶", "Top"),
        ("gui.avera.routing.relative.down", "底", "Bottom"),
        ("gui.avera.routing.relative.left", "左", "Left"),
        ("gui.avera.routing.relative.right", "右", "Right"),
        ("gui.avera.routing.relative.front", "前", "Front"),
        ("gui.avera.routing.relative.back", "后", "Back"),
        ("gui.avera.routing.short.up", "上", "U"),
        ("gui.avera.routing.short.down", "下", "D"),
        ("gui.avera.routing.short.left", "左", "L"),
        ("gui.avera.routing.short.right", "右", "R"),
        ("gui.avera.routing.short.front", "前", "F"),
        ("gui.avera.routing.short.back", "后", "B"),
        ("gui.avera.routing.world.up", "上", "Up"),
        ("gui.avera.routing.world.down", "下", "Down"),
        ("gui.avera.routing.world.north", "北", "North"),
        ("gui.avera.routing.world.south", "南", "South"),
        ("gui.avera.routing.world.west", "西", "West"),
        ("gui.avera.routing.world.east", "东", "East"),
        ("gui.avera.routing.mode_line", "流体输出：%1$s", "Fluid output: %1$s"),
        ("gui.avera.routing.mode.both", "双流体（全部）", "Both Fluids"),
        ("gui.avera.routing.mode.inorganic", "仅无机魔力", "Inorganic Mana Only"),
        ("gui.avera.routing.mode.organic", "仅有机魔力", "Organic Mana Only"),
        ("gui.avera.routing.mode.none", "关闭（禁用）", "Disabled"),
        ("gui.avera.routing.hint_cycle", "左键/右键：切换该面流体输出", "Left/Right-click: Cycle face fluid output"),
        ("gui.avera.routing.reset", "重置六面流体输出", "Reset 6-Face Fluid Output"),
        ("gui.avera.routing.reset_hint", "恢复默认：六面均输出双流体", "Restore defaults: All faces output both fluids"),
        ("gui.avera.generator.idle", "待机（0 FE/t）", "Idle (0 FE/t)"),
        ("gui.avera.generator.inorganic", "无机模式（640 FE/t）", "Inorganic Mode (640 FE/t)"),
        ("gui.avera.generator.organic", "有机模式（400 FE/t）", "Organic Mode (400 FE/t)"),
        ("gui.avera.generator.resonance", "双流共振（1,440 FE/t）", "Dual Resonance (1,440 FE/t)"),
        ("gui.avera.generator.mode.inorganic_burst", "无机模式（640 FE/t）", "Inorganic Mode (640 FE/t)"),
        ("gui.avera.generator.mode.organic_endurance", "有机模式（400 FE/t）", "Organic Mode (400 FE/t)"),
        ("gui.avera.generator.mode.dual_resonance", "双流共振（1,440 FE/t）", "Dual Resonance (1,440 FE/t)"),
        ("gui.avera.generator.mode.organic_natural_gas_resonance", "有机—天然气混燃（800 FE/t）", "Organic-Natural Gas Resonance (800 FE/t)"),
        ("gui.avera.generator.mode.inorganic_natural_gas_resonance", "无机—天然气混燃（1,120 FE/t）", "Inorganic-Natural Gas Resonance (1,120 FE/t)"),
        ("gui.avera.generator.custom_fuel", "%1$s（%2$s FE/t）", "%1$s (%2$s FE/t)"),
        ("gui.avera.executioner.mode.loot", "掉落物模式", "Loot Mode"),
        ("gui.avera.executioner.mode.fluid", "流体模式", "Fluid Mode"),
        ("gui.avera.executioner.looting", "抢夺 %1$s（%2$s FE/目标）", "Looting %1$s (%2$s FE/target)"),
        ("gui.avera.quencher.target", "目标：%1$s", "Target: %1$s"),
        ("gui.avera.quencher.target.arcane_strike", "目标：附术", "Target: Arcane Strike"),
        ("gui.avera.quencher.target.decay", "目标：衰变", "Target: Decay"),
        ("gui.avera.upgrader.confirm", "开始升级", "Upgrade"),
        ("gui.avera.upgrader.no_enchants", "放入已附魔物品或附魔书", "Insert enchanted item or book"),
        ("gui.avera.upgrader.cost", "消耗：%1$s mB + %2$s 青金石粉 + %3$s FE", "Cost: %1$s mB + %2$s Lapis Dust + %3$s FE"),
        ("gui.avera.upgrader.deny.forbidden", "该附魔不可在此机器升级", "Cannot upgrade this enchantment"),
        ("gui.avera.upgrader.deny.single_level", "单级附魔不可升级", "Single-level enchantment cannot be upgraded"),
        ("gui.avera.upgrader.deny.cap_reached", "已达等级上限", "Level limit reached"),
        ("gui.avera.upgrader.deny.insufficient", "流体、青金石粉或能量不足", "Insufficient fluid, lapis dust, or FE"),

        # Tooltips
        ("tooltip.avera.electrical.machine", "储能 %1$s FE  基础传输 %2$s FE/t", "Storage %1$s FE  Base transfer %2$s FE/t"),
        ("tooltip.avera.mold.blank", "空白模具，放入模具机压印蓝图", "Blank mold; imprint a blueprint in the Mold Press"),
        ("tooltip.avera.mold.target", "目标：%1$s", "Target: %1$s"),
        ("tooltip.avera.mold.infinite", "可重复使用（产物不含附魔与耐久损耗）", "Reusable (produces an unenchanted item at full durability)"),
        ("tooltip.avera.mold.fragile", "易碎模具：剩余 %1$s / %2$s 次", "Fragile Mold: %1$s / %2$s uses left"),
        ("tooltip.avera.bomb.desc", "右键投掷；不破坏方块，半径 4 格内造成 30~6 点无视护甲法伤，不伤害驯服宠物", "Throw to detonate; no block damage, 30->6 armor-bypassing magic damage within 4 blocks, spares tamed pets"),
        ("tooltip.avera.healing_bomb.desc", "右键投掷；不破坏方块，半径 4 格内灭火、清除中毒与凋零、瞬回 4 点生命并赋予 3 秒生命恢复 II，绝不治疗敌对生物", "Throw to cleanse; no block damage, extinguishes fire, clears Poison/Wither, heals 4 HP and grants 3s Regeneration II within 4 blocks, never heals hostiles"),
        ("tooltip.avera.coolant_cell.heat", "已蓄热：%1$s / %2$s HU", "Stored Heat: %1$s / %2$s HU"),
        ("tooltip.avera.coolant_cell.desc", "核反应堆冷却单元（60,000 HU 热容），可由相邻散热片持续降温", "Nuclear reactor coolant cell (60,000 HU capacity), cooled by adjacent heat vents"),
        ("tooltip.avera.seal.use", "右键地面消耗印记召唤对应首领", "Right-click ground to consume and summon the boss"),
        ("tooltip.avera.seal.mod_missing", "需要安装对应可选模组", "Requires the corresponding optional mod"),
        ("tooltip.avera.fluid.no_infinite", "无法形成 2×2 无限水源", "Cannot form a 2x2 infinite source"),
        ("tooltip.avera.fluid.healing", "浸入恢复生命并清除中毒与凋零，对敌对生物无效", "Restores health and clears Poison/Wither; does not heal hostiles"),
        ("tooltip.avera.fluid.unstable", "不可用于发电；接触造成无视护甲的持续伤害", "Not usable as generator fuel; deals armor-bypassing damage on contact"),

        # JEI / EMI / Wikiera Recipe Categories
        ("jei.avera.mana_conversion", "怪物材料魔力转化", "Mob Material Mana Conversion"),
        ("jei.avera.mana_fluid_generator", "魔力流体共振发电", "Mana Fluid Resonance Generation"),
        ("jei.avera.mold_press", "模具压印", "Mold Imprinting"),
        ("jei.avera.mana_caster", "魔力熔铸", "Mana Casting"),
        ("jei.avera.mana_assembler", "魔力组装", "Mana Assembling"),
        ("jei.avera.mana_quencher", "武器淬火", "Weapon Quenching"),
        ("jei.avera.quench.level", "Lv.%1$s", "Lv.%1$s"),
        ("jei.avera.quench.weapons", "支持武器：#avera:enchantable/quench_weapon", "Eligible: #avera:enchantable/quench_weapon"),
        ("jei.avera.mana_bomb_maker", "魔力炸药成型", "Mana Bomb Making"),
        ("jei.avera.mana_enchantment_upgrader", "附魔升级", "Enchantment Upgrading"),

        # Mana advancements
        ("advancements.avera.mana.root.title", "冒险纪元", "Advera"),
        ("advancements.avera.mana.root.description", "取得一台冒险纪元机器，或用桶、流体单元收集魔力流体或治愈温泉水。", "Obtain an Advera machine or collect mana or healing spring water in a bucket or cell."),
        ("advancements.avera.mana.converters.title", "日光与炉火", "Sunlight and Fire"),
        ("advancements.avera.mana.converters.description", "分别放置太阳能和热能怪物材料转化机。", "Place both a Solar Mana Converter and a Thermal Mana Converter."),
        ("advancements.avera.mana.two_streams.title", "两股魔力", "Twin Streams"),
        ("advancements.avera.mana.two_streams.description", "用桶或流体单元分别收集有机和无机魔力流体。", "Collect both Organic Mana and Inorganic Mana in buckets or cells."),
        ("advancements.avera.mana.resonance.title", "就等共振", "Ready for Resonance"),
        ("advancements.avera.mana.resonance.description", "放置一台魔力流体发电机。", "Place a Mana Fluid Generator."),
        ("advancements.avera.mana.unstable.title", "小心轻放", "Handle with Care"),
        ("advancements.avera.mana.unstable.description", "用桶或流体单元收集不稳定魔力流体。", "Collect Unstable Mana in a bucket or cell."),
        ("advancements.avera.mana.enchantment.title", "再升一级", "One Level Higher"),
        ("advancements.avera.mana.enchantment.description", "放置一台魔力升级台。", "Place a Mana Enchantment Upgrader."),
        ("advancements.avera.mana.press.title", "原件留好", "Keep the Original"),
        ("advancements.avera.mana.press.description", "放置一台模具机。", "Place a Mold Press."),
        ("advancements.avera.mana.imprint.title", "留下印记", "Making an Impression"),
        ("advancements.avera.mana.imprint.description", "取得任意一种熔铸模具或组装模具。", "Obtain a casting or assembly mold of any kind."),
        ("advancements.avera.mana.workshop.title", "铸件与零件", "Cast and Assemble"),
        ("advancements.avera.mana.workshop.description", "分别放置熔铸机和组装机。", "Place both a Mana Caster and a Mana Assembler."),
        ("advancements.avera.mana.dust.title", "晶片成粉", "Crystal Dust"),
        ("advancements.avera.mana.dust.description", "取得神能晶片粉。", "Obtain Ambrosium Shard Dust."),
        ("advancements.avera.mana.spring.title", "随身温泉", "Pocket Spa"),
        ("advancements.avera.mana.spring.description", "用桶或流体单元收集治愈温泉水。", "Collect Healing Hot Spring Water in a bucket or cell."),
        ("advancements.avera.mana.coolant.title", "用温泉降温", "Cooling with Hot Springs"),
        ("advancements.avera.mana.coolant.description", "取得一个魔导温泉冷却单元（60k）。", "Obtain a Mana Spring Coolant Cell (60k)."),
    ]
    zh: Dict[str, str] = {}
    en: Dict[str, str] = {}
    pairs.extend(gear_data.translations())
    for k, z, e in pairs:
        zh[k] = z
        en[k] = e
    return zh, en


# =============================================================================
# 2. MACHINE CRAFTING RECIPES (DESIGN.md 9.1 EXACT 3x3 GRIDS) & LOOT TABLES
# =============================================================================

def shaped(cfg: TargetConfig, pattern: List[str], key: Dict[str, str], result_id: str, count: int = 1) -> Dict[str, Any]:
    return {
        "type": "minecraft:crafting_shaped",
        "pattern": pattern,
        "key": {k: cfg.ingredient(v) for k, v in key.items()},
        "result": cfg.result(result_id, count),
    }


def generate_machine_recipes_and_loot(out_root: Path, cfg: TargetConfig) -> int:
    count = 0
    rdir = out_root / "data" / MOD_ID / cfg.recipe_dir
    ldir = out_root / "data" / MOD_ID / cfg.loot_dir / "blocks"

    recipes = {
        "solar_mana_converter": shaped(
            cfg,
            ["GSG", "PMP", "CTC"],
            {
                "G": cfg.glass_tag(),
                "S": "mhera:solar_generator",
                "P": "mhera:tin_plate",
                "M": "mhera:machine",
                "C": "mhera:circuit",
                "T": "mhera:tank",
            },
            f"{MOD_ID}:solar_mana_converter",
        ),
        "thermal_mana_converter": shaped(
            cfg,
            ["HCH", "BMB", "ETE"],
            {
                "H": "mhera:heat_conductor",
                "C": "mhera:copper_boiler",
                "B": "mhera:bronze_plate",
                "M": "mhera:machine",
                "E": "mhera:circuit",
                "T": "mhera:bronze_tank",
            },
            f"{MOD_ID}:thermal_mana_converter",
        ),
        "mana_fluid_generator": shaped(
            cfg,
            ["AGA", "TMT", "CEC"],
            {
                "A": "mhera:alloy",
                "G": "mhera:semifluid_generator",
                "T": "mhera:iron_tank",
                "M": "mhera:advanced_machine",
                "C": "mhera:advanced_circuit",
                "E": "mhera:energy_crystal",
            },
            f"{MOD_ID}:mana_fluid_generator",
        ),
        "mold_press": shaped(
            cfg,
            ["PKP", "SMS", "PCP"],
            {
                "P": "mhera:steel_plate",
                "K": "mhera:compressor",
                "S": "mhera:steel_shaft",
                "M": "mhera:machine",
                "C": "mhera:circuit",
            },
            f"{MOD_ID}:mold_press",
        ),
        "mana_caster": shaped(
            cfg,
            ["AFA", "TMT", "CHC"],
            {
                "A": "mhera:alloy",
                "F": "mhera:induction_furnace",
                "T": "mhera:steel_tank",
                "M": "mhera:advanced_machine",
                "C": "mhera:advanced_circuit",
                "H": "mhera:heat_conductor",
            },
            f"{MOD_ID}:mana_caster",
        ),
        "mana_assembler": shaped(
            cfg,
            ["PFP", "EME", "CTC"],
            {
                "P": "mhera:carbon_plate",
                "F": "mhera:metal_former",
                "E": "mhera:electric_motor",
                "M": "mhera:advanced_machine",
                "C": "mhera:advanced_circuit",
                "T": "mhera:steel_tank",
            },
            f"{MOD_ID}:mana_assembler",
        ),
        "high_voltage_executioner": shaped(
            cfg,
            ["TCT", "PMP", "AEA"],
            {
                "T": "mhera:tesla_coil",
                "C": "mhera:coil",
                "P": "mhera:dense_steel_plate",
                "M": "mhera:advanced_machine",
                "A": "mhera:advanced_circuit",
                "E": "mhera:mfe",
            },
            f"{MOD_ID}:high_voltage_executioner",
        ),
        "mana_quencher": shaped(
            cfg,
            ["ILI", "TMT", "AEA"],
            {
                "I": "mhera:iridium",
                "L": "mhera:lapotron_crystal",
                "T": "mhera:steel_tank",
                "M": "mhera:advanced_machine",
                "A": "mhera:advanced_circuit",
                "E": "mhera:mfe",
            },
            f"{MOD_ID}:mana_quencher",
        ),
        "mana_bomb_maker": shaped(
            cfg,
            ["PTP", "CMC", "PGP"],
            {
                "P": "mhera:tin_plate",
                "T": "mhera:tank",
                "C": "mhera:circuit",
                "M": "mhera:machine",
                "G": "minecraft:gunpowder",
            },
            f"{MOD_ID}:mana_bomb_maker",
        ),
        "mana_enchantment_upgrader": shaped(
            cfg,
            ["DED", "LML", "ATA"],
            {
                "D": "mhera:industrial_diamond",
                "E": "minecraft:enchanting_table",
                "L": "mhera:lapis_plate",
                "M": "mhera:advanced_machine",
                "A": "mhera:advanced_circuit",
                "T": "mhera:steel_tank",
            },
            f"{MOD_ID}:mana_enchantment_upgrader",
        ),
    }

    recipes["radiant_copper_upgrade"] = {"type": "avera:radiant_copper_upgrade", "category": "equipment"}
    recipes["quantum_saber"] = shaped(cfg, [" C ", "ISI"], {
        "C": "mhera:lapotron_crystal", "I": "avera:radiant_copper_ingot", "S": "mhera:nano_saber"
    }, "avera:quantum_saber")
    for name, doc in recipes.items():
        write_json(rdir / f"{name}.json", doc)
        count += 1

    # Self-drop loot tables for all 10 machines
    for m in MACHINES:
        loot = {
            "type": "minecraft:block",
            "pools": [
                {
                    "rolls": 1,
                    "entries": [{"type": "minecraft:item", "name": f"{MOD_ID}:{m}"}],
                    "conditions": [{"condition": "minecraft:survives_explosion"}],
                }
            ],
        }
        write_json(ldir / f"{m}.json", loot)
        count += 1

    return count


# =============================================================================
# 3. TAGS, DAMAGE TYPES (1.21+/26.x), AND ENCHANTMENTS (1.21+/26.x)
# =============================================================================

def opt(entry_id: str) -> Dict[str, Any]:
    return {"id": entry_id, "required": False}


def generate_tags_and_modern_registries(out_root: Path, cfg: TargetConfig) -> int:
    count = 0

    def emit(rel: str, obj: Any) -> None:
        nonlocal count
        write_json(out_root / "data" / rel, obj)
        count += 1

    gear_data.equipment_tags(emit, cfg)
    # Block mineable tags
    emit(
        f"minecraft/tags/{cfg.tag_block_dir}/mineable/pickaxe.json",
        {"replace": False, "values": [f"{MOD_ID}:{m}" for m in MACHINES]},
    )
    emit(
        f"minecraft/tags/{cfg.tag_block_dir}/needs_iron_tool.json",
        {"replace": False, "values": [f"{MOD_ID}:{m}" for m in MACHINES]},
    )

    # Fluid tags (avera + common namespace forge / c) and bucket tags
    for fl in FLUIDS:
        fl_vals = [f"{MOD_ID}:{fl}", f"{MOD_ID}:flowing_{fl}"]
        emit(f"{MOD_ID}/tags/{cfg.tag_fluid_dir}/{fl}.json", {"replace": False, "values": fl_vals})
        emit(f"{cfg.common_ns}/tags/{cfg.tag_fluid_dir}/{fl}.json", {"replace": False, "values": fl_vals})
        emit(f"{cfg.common_ns}/tags/{cfg.tag_item_dir}/buckets/{fl}.json", {"replace": False, "values": [f"{MOD_ID}:{fl}_bucket"]})

    # Item tags
    # Older Aether versions only put Gravitite Ore in the generic ores tag.
    common_items = f"{cfg.common_ns}/tags/{cfg.tag_item_dir}"
    emit(
        f"{common_items}/ores/gravitite.json",
        {"replace": False, "values": [opt("aether:gravitite_ore"), opt("#aether:ores/gravitite")]},
    )
    emit(f"{common_items}/shards/anti_gravity.json", {"replace": False, "values": [f"{MOD_ID}:anti_gravity_shard"]})
    emit(f"{common_items}/dusts/ambrosium.json", {"replace": False, "values": [f"{MOD_ID}:divine_crystal_dust"]})

    if not cfg.has_121_items:
        # MC 1.19.2 and 1.20.1 predate #minecraft:swords / #minecraft:axes (added in 1.20.4) and minecraft:mace (1.21)
        quench_weapons: List[Any] = [
            "minecraft:wooden_sword",
            "minecraft:stone_sword",
            "minecraft:iron_sword",
            "minecraft:golden_sword",
            "minecraft:diamond_sword",
            "minecraft:netherite_sword",
            "minecraft:wooden_axe",
            "minecraft:stone_axe",
            "minecraft:iron_axe",
            "minecraft:golden_axe",
            "minecraft:diamond_axe",
            "minecraft:netherite_axe",
            "minecraft:trident",
            opt("#forge:tools/swords"),
            opt("#forge:tools/axes"),
        ]
    else:
        quench_weapons = [
            "#minecraft:swords",
            "#minecraft:axes",
            "minecraft:trident",
            "minecraft:mace",
        ]
    if cfg.is_26x:
        quench_weapons.append(opt("#minecraft:spears"))
    quench_weapons.extend(["avera:quantum_saber", "avera:radiant_copper_sword", "avera:radiant_copper_axe", "avera:radiant_copper_trident"])
    quench_weapons.extend([
        opt("mhera:nano_saber"),
        opt("twilightforest:giant_sword"),
        opt("twilightforest:ice_sword"),
        opt("twilightforest:glass_sword"),
        opt("twilightforest:minotaur_axe"),
        opt("twilightforest:minotaur_axe_gold"),
        opt("twilightforest:mazebreaker_pickaxe"),
        opt("twilightforest:block_and_chain"),
        opt("aether:valkyrie_lance"),
        opt("aether:hammer_of_kingbdogz"),
        opt("aether:flaming_sword"),
        opt("aether:lightning_sword"),
        opt("aether:holy_sword"),
        opt("aether:vampire_blade"),
        opt("aether:pig_slayer"),
        opt("aether:candy_cane_sword"),
        opt("cataclysm:the_incinerator"),
        opt("cataclysm:soul_render"),
        opt("cataclysm:the_annihilator"),
        opt("cataclysm:infernal_forge"),
        opt("cataclysm:void_forge"),
        opt("cataclysm:tidal_claws"),
        opt("cataclysm:ceraunus"),
        opt("cataclysm:astrape"),
        opt("cataclysm:gauntlet_of_guard"),
        opt("cataclysm:gauntlet_of_bulwark"),
        opt("cataclysm:gauntlet_of_maelstrom"),
        opt("cataclysm:meat_shredder"),
        opt("iceandfire:dragonbone_sword"),
        opt("iceandfire:dragonbone_sword_fire"),
        opt("iceandfire:dragonbone_sword_ice"),
        opt("iceandfire:dragonbone_sword_lightning"),
        opt("iceandfire:dragonsteel_fire_sword"),
        opt("iceandfire:dragonsteel_ice_sword"),
        opt("iceandfire:dragonsteel_lightning_sword"),
        opt("iceandfire:dragonsteel_fire_axe"),
        opt("iceandfire:dragonsteel_ice_axe"),
        opt("iceandfire:dragonsteel_lightning_axe"),
        opt("iceandfire:ghost_sword"),
        opt("iceandfire:tide_trident"),
    ])
    emit(f"{MOD_ID}/tags/{cfg.tag_item_dir}/enchantable/quench_weapon.json", {"replace": False, "values": quench_weapons})
    emit(f"{MOD_ID}/tags/{cfg.tag_item_dir}/mold_blacklist.json", {"replace": False, "values": [opt(x) for x in WIP_BLACKLIST]})

    dragon_scale_colors = [
        "red", "green", "bronze", "gray",
        "blue", "white", "sapphire", "silver",
        "electric", "amethyst", "copper", "black",
    ]
    emit(
        f"{MOD_ID}/tags/{cfg.tag_item_dir}/iaf_dragon_scales.json",
        {"replace": False, "values": [opt(f"iceandfire:dragonscales_{c}") for c in dragon_scale_colors]},
    )
    serpent_colors = ["blue", "bronze", "deepblue", "green", "purple", "red", "teal"]
    emit(
        f"{MOD_ID}/tags/{cfg.tag_item_dir}/iaf_sea_serpent_scales.json",
        {"replace": False, "values": [opt(f"iceandfire:sea_serpent_scales_{c}") for c in serpent_colors]},
    )

    # Entity type tags (Organic / Inorganic / Hybrid / Executioner Blacklist)
    organic_mobs: List[Any] = [
        "minecraft:creeper", "minecraft:spider", "minecraft:cave_spider", "minecraft:silverfish",
        "minecraft:slime", "minecraft:piglin", "minecraft:piglin_brute", "minecraft:hoglin",
        "minecraft:pillager", "minecraft:vindicator", "minecraft:evoker", "minecraft:ravager",
        "minecraft:witch", "minecraft:guardian", "minecraft:elder_guardian", "minecraft:warden",
        "minecraft:ender_dragon", "minecraft:cow", "minecraft:pig", "minecraft:sheep", "minecraft:chicken",
        "minecraft:rabbit", "minecraft:squid", "minecraft:glow_squid", "minecraft:goat",
        opt("twilightforest:naga"), opt("twilightforest:minotaur"), opt("twilightforest:minoshroom"),
        opt("twilightforest:hydra"), opt("twilightforest:alpha_yeti"), opt("twilightforest:yeti"),
        opt("twilightforest:redcap"), opt("twilightforest:kobold"), opt("twilightforest:slime_beetle"),
        opt("twilightforest:pinch_beetle"), opt("twilightforest:fire_beetle"), opt("twilightforest:helmet_crab"),
        opt("aether:aechor_plant"), opt("aether:cockatrice"), opt("aether:blue_swet"), opt("aether:golden_swet"),
        opt("aether:zephyr"), opt("aether:phyg"), opt("aether:flying_cow"), opt("aether:sheepuff"),
        opt("cataclysm:the_leviathan"), opt("cataclysm:deepling"), opt("cataclysm:deepling_brute"),
        opt("cataclysm:deepling_angler"), opt("cataclysm:deepling_priest"), opt("cataclysm:deepling_warlock"),
        opt("cataclysm:lionfish"), opt("cataclysm:clawdian"),
        opt("iceandfire:fire_dragon"), opt("iceandfire:ice_dragon"), opt("iceandfire:lightning_dragon"),
        opt("iceandfire:sea_serpent"), opt("iceandfire:hydra"), opt("iceandfire:cyclops"),
        opt("iceandfire:gorgon"), opt("iceandfire:troll"), opt("iceandfire:deathworm"),
        opt("iceandfire:cockatrice"), opt("iceandfire:siren"),
        opt("iceandfire:myrmex_worker"), opt("iceandfire:myrmex_soldier"), opt("iceandfire:myrmex_sentinel"),
        opt("iceandfire:myrmex_royal"), opt("iceandfire:myrmex_queen"),
    ]

    inorganic_mobs: List[Any] = [
        "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:blaze", "minecraft:magma_cube",
        "minecraft:shulker",
        opt("minecraft:breeze"), opt("minecraft:creaking"),
        opt("twilightforest:carminite_golem"), opt("twilightforest:stable_ice_core"),
        opt("twilightforest:unstable_ice_core"), opt("twilightforest:snow_guardian"),
        opt("aether:sentry"), opt("aether:slider"), opt("aether:sun_spirit"), opt("aether:fire_minion"),
        opt("cataclysm:netherite_monstrosity"), opt("cataclysm:the_harbinger"), opt("cataclysm:the_prowler"),
        opt("cataclysm:the_watcher"), opt("cataclysm:ender_guardian"), opt("cataclysm:ender_golem"),
        opt("cataclysm:coral_golem"),
    ]

    hybrid_mobs: List[Any] = [
        "minecraft:zombie", "minecraft:husk", "minecraft:drowned", "minecraft:zombie_villager",
        "minecraft:zombified_piglin", "minecraft:zoglin", "minecraft:skeleton", "minecraft:stray",
        "minecraft:wither_skeleton", "minecraft:phantom", "minecraft:wither", "minecraft:enderman",
        "minecraft:endermite", "minecraft:ghast", "minecraft:vex",
        opt("minecraft:bogged"),
        opt("twilightforest:skeleton_druid"), opt("twilightforest:lich"), opt("twilightforest:knight_phantom"),
        opt("twilightforest:ur_ghast"), opt("twilightforest:snow_queen"), opt("twilightforest:death_tome"),
        opt("twilightforest:wraith"),
        opt("aether:mimic"), opt("aether:valkyrie"), opt("aether:valkyrie_queen"),
        opt("cataclysm:ignis"), opt("cataclysm:ignited_revenant"), opt("cataclysm:ignited_berserker"),
        opt("cataclysm:ancient_remnant"), opt("cataclysm:koboleton"), opt("cataclysm:kobolediator"),
        opt("cataclysm:wadjet"), opt("cataclysm:maledictus"), opt("cataclysm:draugr"),
        opt("cataclysm:royal_draugr"), opt("cataclysm:elite_draugr"), opt("cataclysm:aptrgangr"),
        opt("cataclysm:scylla"), opt("cataclysm:coralssus"), opt("cataclysm:amethyst_crab"),
        opt("iceandfire:ghost"), opt("iceandfire:stymphalian_bird"), opt("iceandfire:pixie"),
        opt("iceandfire:dread_thrall"), opt("iceandfire:dread_ghoul"), opt("iceandfire:dread_beast"),
        opt("iceandfire:dread_scuttler"), opt("iceandfire:dread_lich"), opt("iceandfire:dread_knight"),
    ]

    exec_blacklist: List[Any] = [
        "minecraft:villager",
        "minecraft:wandering_trader",
        "minecraft:allay",
        "minecraft:armor_stand",
        opt("twilightforest:quest_ram"),
        opt("twilightforest:loyal_zombie"),
        opt("aether:whirlwind"),
        opt("aether:evil_whirlwind"),
    ]

    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/organic_mobs.json", {"replace": False, "values": organic_mobs})
    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/inorganic_mobs.json", {"replace": False, "values": inorganic_mobs})
    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/hybrid_mobs.json", {"replace": False, "values": hybrid_mobs})
    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/executioner_blacklist.json", {"replace": False, "values": exec_blacklist})
    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/bomb_immune.json", {"replace": False, "values": []})
    emit(f"{MOD_ID}/tags/{cfg.tag_entity_dir}/healing_spring_blacklist.json", {"replace": False, "values": []})

    # Data-driven Damage Types (MC 1.19.4+: Forge 1.20.1, NeoForge 1.21.1 / 26.x; omitted on Forge 1.19.2)
    if cfg.use_data_damage_types:
        for dtype in ("arcane_strike", "unstable_mana_burn", "unstable_mana_explosion"):
            emit(
                f"{MOD_ID}/damage_type/{dtype}.json",
                {
                    "exhaustion": 0.1,
                    "message_id": f"{MOD_ID}.{dtype}",
                    "scaling": "when_caused_by_living_non_player",
                },
            )
        emit(
            "minecraft/tags/damage_type/bypasses_armor.json",
            {
                "replace": False,
                "values": [
                    f"{MOD_ID}:arcane_strike",
                    f"{MOD_ID}:unstable_mana_burn",
                    f"{MOD_ID}:unstable_mana_explosion",
                ],
            },
        )
        emit(
            "minecraft/tags/damage_type/no_knockback.json",
            {
                "replace": False,
                "values": [
                    f"{MOD_ID}:unstable_mana_burn",
                ],
            },
        )

    # Enchantments: Java subclasses + plural tags/enchantments/ on Forge 1.19.2 & 1.20.1;
    # data-driven enchantment/ + singular tags/enchantment/ on NeoForge 1.21.1 / 26.x.
    if cfg.use_data_enchantments:
        for ench in ("arcane_strike", "decay"):
            emit(
                f"{MOD_ID}/enchantment/{ench}.json",
                {
                    "description": {"translate": f"enchantment.{MOD_ID}.{ench}"},
                    "supported_items": f"#{MOD_ID}:enchantable/quench_weapon",
                    "weight": 1,
                    "max_level": 3,
                    "min_cost": {"base": 25, "per_level_above_first": 15},
                    "max_cost": {"base": 65, "per_level_above_first": 15},
                    "anvil_cost": 8,
                    "slots": ["mainhand"],
                    "exclusive_set": [],
                },
            )
        emit(
            f"{MOD_ID}/tags/enchantment/upgrade_forbidden_enchantments.json",
            {
                "replace": False,
                "values": [
                    f"{MOD_ID}:arcane_strike",
                    f"{MOD_ID}:decay",
                ],
            },
        )
    else:
        emit(
            f"{MOD_ID}/tags/enchantments/upgrade_forbidden_enchantments.json",
            {
                "replace": False,
                "values": [
                    f"{MOD_ID}:arcane_strike",
                    f"{MOD_ID}:decay",
                ],
            },
        )

    return count


# =============================================================================
# 4. UNIFIED DATA-DRIVEN CATALOGS (data/avera/avera_data/*, IDENTICAL ON 4 TARGETS)
# =============================================================================

TIER_MULT = {1: 1.0, 2: 1.2, 3: 1.35, 4: 1.6, 5: 2.0}
TIER_TICKS = {1: 200, 2: 240, 3: 280, 4: 320, 5: 400}


def slug(item_id: str) -> str:
    return item_id.lstrip("#").replace(":", "_").replace("/", "_")


def generate_avera_data(out_root: Path, cfg: TargetConfig) -> int:
    count = 0
    base = out_root / "data" / MOD_ID / "avera_data"
    manifest: Dict[str, List[str]] = {}

    def emit(sub: str, name: str, obj: Any) -> None:
        nonlocal count
        write_json(base / sub / f"{name}.json", obj)
        if sub != "chemical_reaction":
            manifest.setdefault(sub, []).append(name)
        count += 1

    # 4.1 creature_categories/*.json
    creature_overrides = [
        ("minecraft:wither", "hybrid", 0.5, 0.5, None),
        ("minecraft:ender_dragon", "organic", 0.0, 1.0, None),
        ("minecraft:iron_golem", "inorganic", 1.0, 0.0, None),
        ("minecraft:warden", "organic", 0.0, 1.0, None),
        ("twilightforest:lich", "hybrid", 0.55, 0.45, "twilightforest"),
        ("twilightforest:ur_ghast", "hybrid", 0.5, 0.5, "twilightforest"),
        ("twilightforest:snow_queen", "hybrid", 0.5, 0.5, "twilightforest"),
        ("twilightforest:hydra", "organic", 0.0, 1.0, "twilightforest"),
        ("aether:slider", "inorganic", 1.0, 0.0, "aether"),
        ("aether:valkyrie_queen", "hybrid", 0.5, 0.5, "aether"),
        ("aether:sun_spirit", "inorganic", 1.0, 0.0, "aether"),
        ("cataclysm:ignis", "hybrid", 0.65, 0.35, "cataclysm"),
        ("cataclysm:maledictus", "hybrid", 0.6, 0.4, "cataclysm"),
        ("cataclysm:ancient_remnant", "hybrid", 0.5, 0.5, "cataclysm"),
        ("cataclysm:the_harbinger", "inorganic", 1.0, 0.0, "cataclysm"),
        ("cataclysm:netherite_monstrosity", "inorganic", 1.0, 0.0, "cataclysm"),
        ("cataclysm:the_leviathan", "organic", 0.0, 1.0, "cataclysm"),
        ("cataclysm:scylla", "hybrid", 0.45, 0.55, "cataclysm"),
        ("iceandfire:fire_dragon", "organic", 0.0, 1.0, "iceandfire"),
        ("iceandfire:ice_dragon", "organic", 0.0, 1.0, "iceandfire"),
        ("iceandfire:lightning_dragon", "organic", 0.0, 1.0, "iceandfire"),
        ("iceandfire:stymphalian_bird", "hybrid", 0.6, 0.4, "iceandfire"),
    ]
    for ent, cat, iw, ow, req_mod in creature_overrides:
        doc: Dict[str, Any] = {
            "entity": ent,
            "category": cat,
            "inorganic_weight": iw,
            "organic_weight": ow,
        }
        if req_mod:
            doc["required_mod"] = req_mod
        emit("creature_categories", slug(ent), doc)

    # 4.2 mana_conversions/*.json (Complete DESIGN.md 4.4 table!)
    # Tuple: (item_or_tag, tier, inorg_mb, org_mb, remainder, required_mod)
    scute_id = "minecraft:turtle_scute" if cfg.has_121_items else "minecraft:scute"
    conversions: List[Tuple[str, int, int, int, Optional[str], Optional[str]]] = [
        # Vanilla T1
        ("minecraft:rotten_flesh", 1, 0, 50, None, None),
        ("minecraft:string", 1, 0, 50, None, None),
        ("minecraft:spider_eye", 1, 0, 50, None, None),
        ("minecraft:feather", 1, 0, 50, None, None),
        ("minecraft:leather", 1, 0, 50, None, None),
        ("minecraft:ink_sac", 1, 0, 50, None, None),
        ("minecraft:bone", 1, 30, 30, None, None),
        ("minecraft:gunpowder", 1, 30, 30, None, None),
        ("minecraft:slime_ball", 1, 0, 80, None, None),
        ("minecraft:glow_ink_sac", 1, 0, 80, None, None),
        ("minecraft:honeycomb", 1, 0, 80, None, None),
        # Vanilla T2
        ("minecraft:blaze_powder", 2, 100, 0, None, None),
        ("minecraft:magma_cream", 2, 100, 0, None, None),
        ("minecraft:prismarine_shard", 2, 100, 0, None, None),
        ("minecraft:prismarine_crystals", 2, 100, 0, None, None),
        ("minecraft:ender_pearl", 2, 60, 60, None, None),
        ("minecraft:phantom_membrane", 2, 60, 60, None, None),
        ("minecraft:rabbit_foot", 2, 60, 60, None, None),
        ("minecraft:blaze_rod", 2, 200, 0, None, None),
        # Vanilla T3
        ("minecraft:ghast_tear", 3, 0, 250, None, None),
        ("minecraft:nautilus_shell", 3, 0, 250, None, None),
        (scute_id, 3, 0, 250, None, None),
        ("minecraft:shulker_shell", 3, 280, 0, None, None),
        ("minecraft:wither_skeleton_skull", 3, 200, 200, None, None),
        ("minecraft:echo_shard", 3, 200, 200, None, None),
        # Vanilla T4
        ("minecraft:heart_of_the_sea", 4, 400, 400, None, None),
        ("minecraft:totem_of_undying", 4, 400, 400, None, None),
        # Vanilla T5
        ("minecraft:dragon_breath", 5, 200, 200, "minecraft:glass_bottle", None),
        ("minecraft:nether_star", 5, 1000, 1000, None, None),
    ]
    if cfg.has_121_items:
        conversions.extend([
            ("minecraft:armadillo_scute", 1, 0, 80, None, None),
            ("minecraft:breeze_rod", 2, 200, 0, None, None),
            ("minecraft:heavy_core", 4, 1200, 0, None, None),
        ])

    # Twilight Forest conversions
    conversions.extend([
        ("twilightforest:raw_venison", 1, 0, 80, None, "twilightforest"),
        ("twilightforest:raw_meef", 1, 0, 80, None, "twilightforest"),
        ("twilightforest:raven_feather", 1, 0, 80, None, "twilightforest"),
        ("twilightforest:liveroot", 1, 0, 80, None, "twilightforest"),
        ("twilightforest:torchberries", 1, 0, 80, None, "twilightforest"),
        ("twilightforest:borer_essence", 2, 0, 160, None, "twilightforest"),
        ("twilightforest:arctic_fur", 2, 0, 160, None, "twilightforest"),
        ("twilightforest:armor_shard", 2, 150, 0, None, "twilightforest"),
        ("twilightforest:ice_bomb", 2, 150, 0, None, "twilightforest"),
        ("twilightforest:steeleaf_ingot", 2, 100, 100, None, "twilightforest"),
        ("twilightforest:carminite", 2, 100, 100, None, "twilightforest"),
        ("twilightforest:knightmetal_ingot", 3, 320, 0, None, "twilightforest"),
        ("twilightforest:ironwood_ingot", 3, 320, 0, None, "twilightforest"),
        ("twilightforest:naga_scale", 3, 0, 400, None, "twilightforest"),
        ("twilightforest:alpha_yeti_fur", 3, 0, 400, None, "twilightforest"),
        ("twilightforest:hydra_chop", 3, 0, 400, None, "twilightforest"),
        ("twilightforest:fiery_blood", 4, 0, 750, None, "twilightforest"),
        ("twilightforest:fiery_tears", 4, 0, 750, None, "twilightforest"),
        ("twilightforest:fiery_ingot", 4, 750, 0, None, "twilightforest"),
        ("#twilightforest:trophies", 5, 750, 750, None, "twilightforest"),
    ])

    # The Aether conversions
    conversions.extend([
        ("aether:aechor_petal", 1, 0, 70, None, "aether"),
        ("aether:swet_ball", 1, 0, 70, None, "aether"),
        ("aether:blue_berry", 1, 0, 70, None, "aether"),
        ("aether:ambrosium_shard", 1, 80, 0, None, "aether"),
        ("aether:cold_aercloud", 1, 80, 0, None, "aether"),
        ("aether:zanite_gemstone", 2, 180, 0, None, "aether"),
        ("aether:blue_aercloud", 2, 180, 0, None, "aether"),
        ("aether:golden_aercloud", 2, 180, 0, None, "aether"),
        ("aether:white_apple", 2, 0, 180, None, "aether"),
        ("aether:blue_gummy_swet", 2, 0, 180, None, "aether"),
        ("aether:golden_gummy_swet", 2, 0, 180, None, "aether"),
        ("aether:enchanted_gravitite", 3, 420, 0, None, "aether"),
        ("aether:healing_stone", 3, 420, 0, None, "aether"),
        ("aether:victory_medal", 3, 200, 200, None, "aether"),
        ("aether:life_shard", 4, 0, 900, None, "aether"),
        ("aether:bronze_dungeon_key", 4, 800, 0, None, "aether"),
        ("aether:silver_dungeon_key", 4, 1000, 0, None, "aether"),
        ("aether:gold_dungeon_key", 4, 1200, 0, None, "aether"),
        ("aether:sun_altar", 5, 1800, 0, None, "aether"),
    ])

    # Cataclysm conversions
    conversions.extend([
        ("cataclysm:lionfish", 1, 0, 100, None, "cataclysm"),
        ("cataclysm:amethyst_crab_meat", 1, 0, 150, None, "cataclysm"),
        ("cataclysm:crystallized_coral_fragments", 1, 120, 0, None, "cataclysm"),
        ("cataclysm:koboleton_bone", 1, 60, 60, None, "cataclysm"),
        ("cataclysm:amethyst_crab_shell", 2, 120, 120, None, "cataclysm"),
        ("cataclysm:burning_ashes", 2, 180, 180, None, "cataclysm"),
        ("cataclysm:lacrima", 2, 200, 200, None, "cataclysm"),
        ("cataclysm:black_steel_ingot", 3, 320, 0, None, "cataclysm"),
        ("cataclysm:ancient_metal_ingot", 3, 400, 0, None, "cataclysm"),
        ("cataclysm:monstrous_horn", 4, 1200, 0, None, "cataclysm"),
        ("cataclysm:void_core", 4, 1200, 0, None, "cataclysm"),
        ("cataclysm:witherite_ingot", 4, 1200, 0, None, "cataclysm"),
        ("cataclysm:ignitium_ingot", 5, 1500, 500, None, "cataclysm"),
        ("cataclysm:cursium_ingot", 5, 1125, 675, None, "cataclysm"),
        ("cataclysm:essence_of_the_storm", 5, 900, 900, None, "cataclysm"),
        ("cataclysm:abyssal_egg", 5, 0, 1600, None, "cataclysm"),
    ])

    # Ice and Fire conversions
    conversions.extend([
        ("iceandfire:dragonbone", 1, 0, 140, None, "iceandfire"),
        ("iceandfire:troll_leather_forest", 1, 0, 120, None, "iceandfire"),
        ("iceandfire:troll_leather_frost", 1, 0, 120, None, "iceandfire"),
        ("iceandfire:troll_leather_mountain", 1, 0, 120, None, "iceandfire"),
        ("iceandfire:troll_tusk", 1, 0, 140, None, "iceandfire"),
        ("iceandfire:deathworm_chitin_yellow", 1, 0, 110, None, "iceandfire"),
        ("iceandfire:deathworm_chitin_white", 1, 0, 110, None, "iceandfire"),
        ("iceandfire:deathworm_chitin_red", 1, 0, 110, None, "iceandfire"),
        ("iceandfire:myrmex_desert_chitin", 1, 0, 100, None, "iceandfire"),
        ("iceandfire:myrmex_jungle_chitin", 1, 0, 100, None, "iceandfire"),
        ("iceandfire:witherbone", 1, 80, 80, None, "iceandfire"),
        ("iceandfire:ectoplasm", 1, 70, 70, None, "iceandfire"),
        ("iceandfire:stymphalian_bird_feather", 1, 90, 90, None, "iceandfire"),
        ("iceandfire:pixie_dust", 2, 200, 200, None, "iceandfire"),
        ("iceandfire:ghost_ingot", 2, 240, 240, None, "iceandfire"),
        ("iceandfire:dread_shard", 2, 320, 0, None, "iceandfire"),
        ("iceandfire:siren_tear", 2, 0, 320, None, "iceandfire"),
        ("iceandfire:cockatrice_eye", 2, 0, 400, None, "iceandfire"),
        ("#avera:iaf_dragon_scales", 3, 0, 240, None, "iceandfire"),
        ("#avera:iaf_sea_serpent_scales", 3, 0, 240, None, "iceandfire"),
        ("iceandfire:fire_dragon_blood", 3, 0, 600, "minecraft:glass_bottle", "iceandfire"),
        ("iceandfire:ice_dragon_blood", 3, 0, 600, "minecraft:glass_bottle", "iceandfire"),
        ("iceandfire:lightning_dragon_blood", 3, 0, 600, "minecraft:glass_bottle", "iceandfire"),
        ("iceandfire:cyclops_eye", 4, 0, 1000, None, "iceandfire"),
        ("iceandfire:hydra_heart", 4, 0, 1200, None, "iceandfire"),
        ("iceandfire:fire_dragon_heart", 5, 0, 1600, None, "iceandfire"),
        ("iceandfire:ice_dragon_heart", 5, 0, 1600, None, "iceandfire"),
        ("iceandfire:lightning_dragon_heart", 5, 0, 1600, None, "iceandfire"),
        ("iceandfire:dragonsteel_fire_ingot", 5, 1200, 800, None, "iceandfire"),
        ("iceandfire:dragonsteel_ice_ingot", 5, 1200, 800, None, "iceandfire"),
        ("iceandfire:dragonsteel_lightning_ingot", 5, 1200, 800, None, "iceandfire"),
    ])

    for item_id, tier, inorg, org, rem, req_mod in conversions:
        doc = {
            "input": item_id,
            "count": 1,
            "tier": tier,
            "inorganic_mb": inorg,
            "organic_mb": org,
            "base_ticks": TIER_TICKS[tier],
            "thermal_bonus_multiplier": TIER_MULT[tier],
            "remainder": rem,
        }
        if req_mod:
            doc["required_mod"] = req_mod
        emit("mana_conversions", slug(item_id), doc)

    # 4.3 mold_rules/*.json & 4.4 fabricator_recipes/*.json
    # Helper to register both a mold rule and its corresponding fabricator recipe
    def add_mold_line(
        target: str,
        category: str,
        durability_kind: str,
        max_uses: int,
        inputs: List[Tuple[str, int]],
        inorg_mb: int,
        org_mb: int,
        fe_t: int,
        ticks: int,
        req_mod: Optional[str] = None,
        out_count: int = 1,
        config_flag: Optional[str] = None,
    ) -> None:
        assert target not in WIP_BLACKLIST, f"WIP item forbidden: {target}"
        clay = 16 if durability_kind == "fragile_artifact" else 4
        mrule: Dict[str, Any] = {
            "target": target,
            "category": category,
            "durability_kind": durability_kind,
            "max_uses": max_uses,
            "clay_balls": clay,
        }
        if req_mod:
            mrule["required_mod"] = req_mod
        if config_flag:
            mrule["config_flag"] = config_flag
        emit("mold_rules", slug(target), mrule)

        fab: Dict[str, Any] = {
            "machine": "mana_caster" if category == "casting" else "mana_assembler",
            "requires_mold": True,
            "mold_target": target,
            "inputs": [{"item": i, "count": c} for i, c in inputs],
            "inorganic_mb": inorg_mb,
            "organic_mb": org_mb,
            "fe_per_tick": fe_t,
            "duration_ticks": ticks,
            "output": {"item": target, "count": out_count},
        }
        if req_mod:
            fab["required_mod"] = req_mod
        if config_flag:
            fab["config_flag"] = config_flag
        emit("fabricator_recipes", slug(target), fab)

    def add_moldless(
        name: str,
        machine: str,
        inputs: List[Tuple[str, int]],
        inorg_mb: int,
        org_mb: int,
        fe_t: int,
        ticks: int,
        output_id: str,
        out_count: int = 1,
        req_mod: Optional[str] = None,
        config_flag: Optional[str] = None,
        fluid_inputs: Optional[List[Tuple[str, int]]] = None,
    ) -> None:
        fab: Dict[str, Any] = {
            "machine": machine,
            "requires_mold": False,
            "mold_target": None,
            "inputs": [{"item": i, "count": c} for i, c in inputs],
            "inorganic_mb": inorg_mb,
            "organic_mb": org_mb,
            "fe_per_tick": fe_t,
            "duration_ticks": ticks,
            "output": {"item": output_id, "count": out_count},
        }
        if fluid_inputs:
            fab["fluid_inputs"] = [{"fluid": fl, "amount": amt} for fl, amt in fluid_inputs]
        if req_mod:
            fab["required_mod"] = req_mod
        if config_flag:
            fab["config_flag"] = config_flag
        emit("fabricator_recipes", name, fab)

    # --- A. Infinite Casting Molds (Vanilla + 4 Adventure Mods) ---
    # Vanilla
    for piece, plates in [("helmet", 5), ("chestplate", 8), ("leggings", 7), ("boots", 4)]:
        add_mold_line(
            f"minecraft:diamond_{piece}", "casting", "infinite", 0,
            [("mhera:industrial_diamond", plates), ("mhera:steel_plate", 2)],
            800, 400, 256, 400,
        )
        add_mold_line(
            f"minecraft:netherite_{piece}", "casting", "infinite", 0,
            [("minecraft:netherite_ingot", 1), ("mhera:dense_steel_plate", 2), ("mhera:obsidian_plate", 2)],
            1600, 800, 512, 600,
        )
    add_mold_line("minecraft:turtle_helmet", "casting", "infinite", 0, [(scute_id, 3), ("mhera:bronze_plate", 2)], 400, 800, 256, 300)
    if cfg.has_121_items:
        add_mold_line("minecraft:wolf_armor", "casting", "infinite", 0, [("minecraft:armadillo_scute", 4), ("mhera:iron_plate", 2)], 300, 600, 256, 300)
    if cfg.has_120_items:
        add_mold_line("minecraft:netherite_upgrade_smithing_template", "casting", "infinite", 0, [("mhera:industrial_diamond", 4), ("mhera:obsidian_plate", 2)], 1200, 400, 384, 400)

    # Twilight Forest Casting
    for piece in ("chestplate", "leggings"):
        add_mold_line(f"twilightforest:naga_{piece}", "casting", "infinite", 0, [("twilightforest:naga_scale", 4), ("mhera:iron_plate", 2)], 400, 800, 256, 400, "twilightforest")
    for mat, mat_item in [
        ("ironwood", "twilightforest:ironwood_ingot"),
        ("steeleaf", "twilightforest:steeleaf_ingot"),
        ("knightmetal", "twilightforest:knightmetal_ingot"),
        ("fiery", "twilightforest:fiery_ingot"),
        ("arctic", "twilightforest:arctic_fur"),
        ("yeti", "twilightforest:alpha_yeti_fur"),
    ]:
        for piece in ("helmet", "chestplate", "leggings", "boots"):
            add_mold_line(
                f"twilightforest:{mat}_{piece}", "casting", "infinite", 0,
                [(mat_item, 4), ("mhera:steel_plate", 2)],
                800, 800, 384, 500, "twilightforest",
            )
    add_mold_line("twilightforest:knightmetal_shield", "casting", "infinite", 0, [("twilightforest:knightmetal_ingot", 4), ("mhera:steel_plate", 2)], 800, 400, 384, 400, "twilightforest")
    add_mold_line("twilightforest:phantom_helmet", "casting", "infinite", 0, [("twilightforest:knightmetal_ingot", 4), ("mhera:carbon_plate", 2)], 1200, 1200, 512, 600, "twilightforest")
    add_mold_line("twilightforest:phantom_chestplate", "casting", "infinite", 0, [("twilightforest:knightmetal_ingot", 6), ("mhera:carbon_plate", 3)], 1600, 1600, 512, 700, "twilightforest")
    add_mold_line("twilightforest:charm_of_life_1", "casting", "infinite", 0, [("mhera:gold_plate", 4), ("mhera:circuit", 1)], 1000, 1000, 384, 400, "twilightforest")
    add_mold_line("twilightforest:charm_of_keeping_1", "casting", "infinite", 0, [("mhera:gold_plate", 4), ("mhera:lapis_plate", 2)], 1000, 1000, 384, 400, "twilightforest")

    # Aether Casting
    for mat, mat_item in [
        ("zanite", "aether:zanite_gemstone"),
        ("gravitite", "aether:enchanted_gravitite"),
        ("neptune", "mhera:lapis_plate"),
        ("phoenix", "mhera:heat_conductor"),
        ("obsidian", "mhera:dense_obsidian_plate"),
        ("valkyrie", "mhera:alloy"),
    ]:
        for piece in ("helmet", "chestplate", "leggings", "boots", "gloves"):
            add_mold_line(
                f"aether:{mat}_{piece}", "casting", "infinite", 0,
                [(mat_item, 3), ("mhera:steel_plate", 2)],
                1000, 600, 384, 500, "aether",
            )
    add_mold_line("aether:sentry_boots", "casting", "infinite", 0, [("mhera:steel_plate", 4), ("mhera:rubber", 4)], 1000, 400, 384, 400, "aether")
    add_mold_line("aether:shield_of_repulsion", "casting", "infinite", 0, [("mhera:alloy", 4), ("mhera:energy_crystal", 1)], 1600, 800, 512, 600, "aether")
    add_mold_line("aether:regeneration_stone", "casting", "infinite", 0, [("aether:healing_stone", 2), ("mhera:lapis_plate", 2)], 600, 1600, 384, 500, "aether")
    add_mold_line("aether:iron_bubble", "casting", "infinite", 0, [("mhera:iron_tank", 1), ("mhera:tin_plate", 4)], 1000, 600, 384, 400, "aether")
    add_mold_line("aether:invisibility_cloak", "casting", "infinite", 0, [("mhera:carbon_mesh", 4), ("mhera:advanced_circuit", 1)], 1200, 1200, 512, 600, "aether")
    add_mold_line("aether:golden_feather", "casting", "infinite", 0, [("mhera:gold_plate", 4), ("minecraft:feather", 4)], 800, 1000, 384, 400, "aether")
    add_mold_line("aether:valkyrie_cape", "casting", "infinite", 0, [("mhera:carbon_plate", 4), ("mhera:gold_plate", 2)], 1200, 1200, 512, 600, "aether")

    # Cataclysm Casting
    for piece in ("helmet", "chestplate", "leggings", "boots"):
        add_mold_line(f"cataclysm:ignitium_{piece}", "casting", "infinite", 0, [("cataclysm:ignitium_ingot", 2), ("mhera:alloy", 4)], 2000, 1000, 512, 800, "cataclysm")
        add_mold_line(f"cataclysm:cursium_{piece}", "casting", "infinite", 0, [("cataclysm:cursium_ingot", 2), ("mhera:alloy", 4)], 2000, 1200, 512, 800, "cataclysm")
        add_mold_line(f"cataclysm:bone_reptile_{piece}", "casting", "infinite", 0, [("cataclysm:ancient_metal_ingot", 3), ("mhera:steel_plate", 2)], 1200, 1200, 512, 600, "cataclysm")
    add_mold_line("cataclysm:the_incinerator", "casting", "infinite", 0, [("cataclysm:ignitium_ingot", 3), ("mhera:heat_conductor", 4), ("mhera:steel_shaft", 2)], 2400, 1200, 512, 900, "cataclysm")
    add_mold_line("cataclysm:soul_render", "casting", "infinite", 0, [("cataclysm:cursium_ingot", 3), ("mhera:dense_steel_plate", 2), ("mhera:steel_shaft", 2)], 2400, 1600, 512, 900, "cataclysm")
    add_mold_line("cataclysm:the_annihilator", "casting", "infinite", 0, [("cataclysm:cursium_ingot", 3), ("mhera:alloy", 4)], 2400, 1600, 512, 900, "cataclysm")
    add_mold_line("cataclysm:infernal_forge", "casting", "infinite", 0, [("cataclysm:monstrous_horn", 2), ("mhera:dense_steel_plate", 4)], 2000, 800, 512, 700, "cataclysm")
    add_mold_line("cataclysm:void_forge", "casting", "infinite", 0, [("cataclysm:void_core", 2), ("mhera:dense_obsidian_plate", 4)], 2000, 800, 512, 700, "cataclysm")
    add_mold_line("cataclysm:monstrous_helm", "casting", "infinite", 0, [("cataclysm:monstrous_horn", 2), ("mhera:dense_steel_plate", 3)], 1600, 800, 512, 600, "cataclysm")
    add_mold_line("cataclysm:tidal_claws", "casting", "infinite", 0, [("cataclysm:abyssal_egg", 1), ("mhera:alloy", 4)], 1600, 2000, 512, 800, "cataclysm")
    add_mold_line("cataclysm:ceraunus", "casting", "infinite", 0, [("cataclysm:essence_of_the_storm", 2), ("mhera:alloy", 4), ("mhera:steel_shaft", 2)], 2400, 2000, 512, 900, "cataclysm")

    # Ice and Fire Casting
    for elem in ("fire", "ice", "lightning"):
        for piece in ("helmet", "chestplate", "leggings", "boots"):
            add_mold_line(
                f"iceandfire:dragonsteel_{elem}_{piece}", "casting", "infinite", 0,
                [(f"iceandfire:dragonsteel_{elem}_ingot", 3), ("mhera:alloy", 2)],
                1800, 1200, 512, 700, "iceandfire",
            )
        for tool in ("sword", "pickaxe", "axe"):
            add_mold_line(
                f"iceandfire:dragonsteel_{elem}_{tool}", "casting", "infinite", 0,
                [(f"iceandfire:dragonsteel_{elem}_ingot", 2), ("mhera:steel_shaft", 1)],
                1400, 1000, 512, 600, "iceandfire",
            )
    add_mold_line("iceandfire:ghost_sword", "casting", "infinite", 0, [("iceandfire:ghost_ingot", 3), ("mhera:steel_shaft", 1)], 1200, 1200, 512, 500, "iceandfire")
    add_mold_line("iceandfire:tide_trident", "casting", "infinite", 0, [("iceandfire:dragonbone", 3), ("mhera:alloy", 2)], 1200, 1600, 512, 600, "iceandfire")
    add_mold_line("iceandfire:dragonbone_sword", "casting", "infinite", 0, [("iceandfire:dragonbone", 3), ("mhera:steel_plate", 2)], 800, 1000, 384, 400, "iceandfire")

    # --- B. Infinite Assembly Molds (100% Machinera Parts Reuse) ---
    add_mold_line("minecraft:trident", "assembling", "infinite", 0, [("mhera:alloy", 3), ("mhera:steel_shaft", 1), ("minecraft:prismarine_shard", 4)], 1200, 800, 384, 500)
    add_mold_line("minecraft:elytra", "assembling", "infinite", 0, [("mhera:carbon_plate", 4), ("minecraft:phantom_membrane", 4), ("mhera:electric_motor", 1)], 1200, 1600, 512, 600)
    if cfg.has_121_items:
        add_mold_line("minecraft:mace", "assembling", "infinite", 0, [("minecraft:heavy_core", 1), ("minecraft:breeze_rod", 2), ("mhera:dense_steel_plate", 2)], 1600, 800, 512, 600)

    # Twilight Forest Assembling
    add_mold_line("twilightforest:minotaur_axe", "assembling", "infinite", 0, [("mhera:industrial_diamond", 2), ("mhera:steel_shaft", 2), ("mhera:alloy", 2)], 1000, 1000, 384, 500, "twilightforest")
    add_mold_line("twilightforest:mazebreaker_pickaxe", "assembling", "infinite", 0, [("mhera:industrial_diamond", 3), ("mhera:advanced_circuit", 1), ("mhera:steel_shaft", 1)], 1600, 800, 512, 600, "twilightforest")
    add_mold_line("twilightforest:giant_sword", "assembling", "infinite", 0, [("mhera:dense_steel_plate", 4), ("mhera:steel_shaft", 2)], 1600, 800, 512, 600, "twilightforest")
    add_mold_line("twilightforest:giant_pickaxe", "assembling", "infinite", 0, [("mhera:dense_steel_plate", 4), ("mhera:steel_shaft", 2)], 1600, 800, 512, 600, "twilightforest")
    add_mold_line("twilightforest:ice_sword", "assembling", "infinite", 0, [("mhera:alloy", 2), ("mhera:steel_shaft", 1), ("minecraft:blue_ice", 4)], 1200, 800, 384, 500, "twilightforest")
    add_mold_line("twilightforest:block_and_chain", "assembling", "infinite", 0, [("twilightforest:knightmetal_ingot", 4), ("mhera:steel_casing", 2), ("mhera:coil", 2)], 1200, 800, 384, 500, "twilightforest")
    for bow in ("triple_bow", "seeker_bow", "ice_bow", "ender_bow"):
        add_mold_line(f"twilightforest:{bow}", "assembling", "infinite", 0, [("mhera:carbon_plate", 2), ("mhera:coil", 2), ("minecraft:string", 4)], 1000, 1000, 384, 500, "twilightforest")
    for scepter in ("twilight_scepter", "lifedrain_scepter", "zombie_scepter", "fortification_scepter"):
        add_mold_line(f"twilightforest:{scepter}", "assembling", "infinite", 0, [("mhera:energy_crystal", 1), ("mhera:gold_casing", 2), ("mhera:steel_shaft", 1)], 1400, 1400, 512, 600, "twilightforest")
    add_mold_line("twilightforest:lamp_of_cinders", "assembling", "infinite", 0, [("mhera:heat_conductor", 2), ("mhera:gold_casing", 2), ("mhera:energy_crystal", 1)], 1600, 800, 512, 600, "twilightforest")

    # Aether Assembling
    add_mold_line("aether:valkyrie_lance", "assembling", "infinite", 0, [("mhera:alloy", 3), ("mhera:steel_shaft", 2), ("mhera:gold_plate", 2)], 1400, 1000, 512, 600, "aether")
    for sword in ("flaming_sword", "lightning_sword", "holy_sword", "vampire_blade", "pig_slayer", "candy_cane_sword"):
        add_mold_line(f"aether:{sword}", "assembling", "infinite", 0, [("mhera:alloy", 2), ("mhera:steel_shaft", 1), ("mhera:gold_plate", 2)], 1200, 1000, 384, 500, "aether")
    add_mold_line("aether:hammer_of_kingbdogz", "assembling", "infinite", 0, [("mhera:dense_steel_plate", 2), ("mhera:steel_shaft", 2), ("mhera:energy_crystal", 1)], 1600, 800, 512, 600, "aether")
    add_mold_line("aether:phoenix_bow", "assembling", "infinite", 0, [("mhera:heat_conductor", 2), ("mhera:carbon_plate", 2), ("minecraft:string", 4)], 1200, 1000, 384, 500, "aether")
    add_mold_line("aether:cloud_staff", "assembling", "infinite", 0, [("mhera:steel_shaft", 1), ("mhera:coil", 2), ("aether:cold_aercloud", 4)], 1000, 1000, 384, 500, "aether")
    add_mold_line("aether:nature_staff", "assembling", "infinite", 0, [("mhera:steel_shaft", 1), ("mhera:bronze_casing", 2)], 600, 1200, 384, 500, "aether")
    add_mold_line("aether:lightning_knife", "assembling", "infinite", 0, [("mhera:steel_plate", 2), ("mhera:coil", 2)], 800, 400, 384, 400, "aether", out_count=4)

    # Cataclysm Assembling
    add_mold_line("cataclysm:wither_assault_shoulder_weapon", "assembling", "infinite", 0, [("cataclysm:witherite_ingot", 2), ("mhera:advanced_circuit", 2), ("mhera:electric_motor", 2), ("mhera:steel_casing", 2)], 2400, 1200, 512, 800, "cataclysm")
    add_mold_line("cataclysm:void_assault_shoulder_weapon", "assembling", "infinite", 0, [("cataclysm:void_core", 2), ("mhera:advanced_circuit", 2), ("mhera:electric_motor", 2), ("mhera:steel_casing", 2)], 2400, 1200, 512, 800, "cataclysm")
    add_mold_line("cataclysm:laser_gatling", "assembling", "infinite", 0, [("cataclysm:witherite_ingot", 2), ("mhera:energy_crystal", 2), ("mhera:electric_motor", 2), ("mhera:coil", 4)], 2800, 800, 512, 900, "cataclysm")
    add_mold_line("cataclysm:meat_shredder", "assembling", "infinite", 0, [("cataclysm:witherite_ingot", 2), ("mhera:electric_motor", 2), ("mhera:steel_shaft", 2), ("mhera:dense_steel_plate", 2)], 2000, 1200, 512, 800, "cataclysm")
    for gauntlet in ("gauntlet_of_guard", "gauntlet_of_bulwark", "gauntlet_of_maelstrom"):
        add_mold_line(f"cataclysm:{gauntlet}", "assembling", "infinite", 0, [("mhera:dense_steel_plate", 3), ("mhera:power_unit", 1), ("mhera:advanced_circuit", 1), ("mhera:coil", 2)], 2000, 1200, 512, 800, "cataclysm")
    add_mold_line("cataclysm:astrape", "assembling", "infinite", 0, [("cataclysm:essence_of_the_storm", 2), ("mhera:coil", 4), ("mhera:steel_shaft", 2), ("mhera:advanced_circuit", 1)], 2400, 1600, 512, 900, "cataclysm")
    add_mold_line("cataclysm:wrath_of_the_desert", "assembling", "infinite", 0, [("cataclysm:ancient_metal_ingot", 3), ("mhera:carbon_plate", 2), ("mhera:coil", 2), ("minecraft:string", 4)], 1800, 1200, 512, 700, "cataclysm")
    add_mold_line("cataclysm:mechanical_fusion_anvil", "assembling", "infinite", 0, [("mhera:dense_steel_plate", 4), ("mhera:advanced_machine", 1), ("mhera:electric_motor", 2), ("mhera:advanced_circuit", 2)], 2400, 800, 512, 800, "cataclysm")

    # Ice and Fire Assembling (clean stripped components!)
    add_mold_line("iceandfire:deathworm_gauntlet_yellow", "assembling", "infinite", 0, [("iceandfire:deathworm_chitin_yellow", 4), ("mhera:electric_motor", 1), ("mhera:bronze_casing", 2)], 800, 1200, 384, 500, "iceandfire")
    add_mold_line("iceandfire:pixie_wand", "assembling", "infinite", 0, [("iceandfire:pixie_dust", 4), ("mhera:steel_shaft", 1), ("mhera:energy_crystal", 1)], 1200, 1600, 512, 600, "iceandfire")
    add_mold_line("iceandfire:siren_flute", "assembling", "infinite", 0, [("iceandfire:siren_tear", 2), ("mhera:bronze_casing", 2), ("mhera:frequency_transmitter", 1)], 1000, 1400, 384, 500, "iceandfire")
    add_mold_line("iceandfire:lich_staff", "assembling", "infinite", 0, [("iceandfire:dread_shard", 4), ("mhera:steel_shaft", 1), ("mhera:energy_crystal", 1)], 1600, 1600, 512, 600, "iceandfire")
    add_mold_line("iceandfire:dragonbone_bow", "assembling", "infinite", 0, [("iceandfire:dragonbone", 4), ("mhera:carbon_plate", 2), ("minecraft:string", 4)], 800, 1200, 384, 500, "iceandfire")
    add_mold_line("iceandfire:dragon_horn", "assembling", "infinite", 0, [("iceandfire:dragonbone", 4), ("mhera:bronze_casing", 2), ("mhera:frequency_transmitter", 1)], 800, 1200, 384, 500, "iceandfire")
    for elem in ("fire", "ice", "lightning"):
        add_mold_line(f"iceandfire:summoning_crystal_{elem}", "assembling", "infinite", 0, [("mhera:energy_crystal", 1), ("mhera:frequency_transmitter", 1), (f"iceandfire:{elem}_dragon_blood", 1)], 1200, 1200, 512, 600, "iceandfire")

    # --- C. Fragile Artifact Molds (DESIGN.md 5.2 C exact table!) ---
    add_mold_line("minecraft:totem_of_undying", "casting", "fragile_artifact", 4, [("mhera:gold_plate", 4), ("mhera:emerald_dust", 4), ("mhera:advanced_circuit", 1)], 2500, 2500, 512, 1200)
    add_mold_line("minecraft:enchanted_golden_apple", "casting", "fragile_artifact", 3, [("mhera:dense_gold_plate", 2), ("mhera:iridium_shard", 2), ("minecraft:apple", 1)], 2000, 4000, 512, 1200)
    if cfg.has_121_items:
        add_mold_line("minecraft:heavy_core", "casting", "fragile_artifact", 3, [("mhera:dense_steel_plate", 4), ("mhera:dense_obsidian_plate", 2), ("mhera:iridium_shard", 3)], 4000, 0, 512, 1400)
    add_mold_line("twilightforest:glass_sword", "assembling", "fragile_artifact", 6, [("mhera:silicon_dioxide_dust", 6), ("mhera:industrial_diamond", 2), ("mhera:steel_shaft", 1)], 2400, 1200, 512, 1200, "twilightforest")
    add_mold_line("twilightforest:ore_magnet", "assembling", "fragile_artifact", 5, [("mhera:coil", 4), ("mhera:power_unit", 1), ("mhera:advanced_circuit", 1), ("mhera:steel_casing", 2)], 2800, 0, 512, 1200, "twilightforest")
    add_mold_line("twilightforest:peacock_feather_fan", "assembling", "fragile_artifact", 5, [("mhera:carbon_plate", 2), ("mhera:electric_motor", 1), ("mhera:gold_casing", 2)], 1200, 1800, 512, 1000, "twilightforest")
    add_mold_line("twilightforest:crumble_horn", "assembling", "fragile_artifact", 4, [("mhera:bronze_casing", 3), ("mhera:frequency_transmitter", 1), ("mhera:coil", 2)], 1500, 2000, 512, 1000, "twilightforest")
    add_mold_line("twilightforest:moonworm_queen", "assembling", "fragile_artifact", 6, [("mhera:small_power_unit", 1), ("mhera:rubber", 4), ("minecraft:glowstone_dust", 4)], 0, 2200, 512, 1000, "twilightforest")
    add_mold_line("twilightforest:charm_of_life_2", "casting", "fragile_artifact", 4, [("mhera:dense_gold_plate", 1), ("mhera:energy_crystal", 1), ("mhera:advanced_circuit", 1)], 3000, 3000, 512, 1200, "twilightforest")
    add_mold_line("twilightforest:charm_of_keeping_3", "casting", "fragile_artifact", 4, [("mhera:dense_gold_plate", 1), ("mhera:energy_crystal", 1), ("mhera:advanced_circuit", 1)], 3000, 3000, 512, 1200, "twilightforest")
    add_mold_line("aether:life_shard", "casting", "fragile_artifact", 5, [("mhera:iridium_shard", 2), ("mhera:lapis_plate", 4), ("mhera:energy_crystal", 1)], 1500, 4500, 512, 1400, "aether")
    add_mold_line("iceandfire:gorgon_head", "assembling", "fragile_artifact", 3, [("mhera:iridium", 1), ("mhera:advanced_circuit", 2), ("mhera:dense_obsidian_plate", 2)], 4000, 6000, 512, 1600, "iceandfire")
    add_mold_line("iceandfire:hydra_heart", "casting", "fragile_artifact", 4, [("mhera:lapotron_crystal", 1), ("mhera:alloy", 4), ("mhera:steel_plate", 4)], 0, 6000, 512, 1400, "iceandfire")
    add_mold_line("iceandfire:cyclops_eye", "casting", "fragile_artifact", 4, [("mhera:energy_crystal", 1), ("mhera:alloy", 2), ("mhera:steel_plate", 4)], 0, 4000, 512, 1200, "iceandfire")
    for egg_color in ("red", "blue", "electric"):
        add_mold_line(
            f"iceandfire:dragonegg_{egg_color}", "casting", "fragile_artifact", 2,
            [("mhera:iridium", 2), ("mhera:lapotron_crystal", 2), ("mhera:heat_conductor", 4)],
            4000, 8000, 512, 2000, "iceandfire", config_flag="enableDragonEggReplication",
        )

    # --- D. Moldless Recipes (Ambrosium Shard Dust fallback, 11 BOSS Seals, Aether/Cataclysm/IaF Relief, Supplies) ---
    # Industrial Ambrosium Shard Dust synthesis (zero adventure mod dependency when Aether is absent!)
    add_moldless(
        "divine_crystal_dust", "mana_caster",
        [("mhera:energy_crystal", 1), ("mhera:silicon_dioxide_dust", 2), ("mhera:gold_plate", 2)],
        500, 500, 256, 300, f"{MOD_ID}:divine_crystal_dust", out_count=4,
    )

    # Era Ecosystem industrial fabrication synergies (L0-11, L2-2, L2-3; 100% vanilla + mhera / optional ecera)
    add_moldless(
        "mana_coolant_cell_60k", "mana_caster",
        [("mhera:tin_plate", 6), ("mhera:copper_plate", 2), ("mhera:heat_conductor", 2)],
        0, 0, 512, 400, f"{MOD_ID}:mana_coolant_cell_60k", out_count=1,
        fluid_inputs=[(f"{MOD_ID}:healing_hot_spring", 4000), (f"{MOD_ID}:inorganic_mana", 2000)],
    )
    add_moldless(
        "carbon_rotor", "mana_assembler",
        [("mhera:carbon_plate", 4), ("mhera:steel_shaft", 1), ("minecraft:phantom_membrane", 4)],
        600, 600, 384, 400, "mhera:carbon_rotor", out_count=1,
    )
    add_moldless(
        "ecera_irradiant_reinforced_plate", "mana_assembler",
        [
            ("ecera:reinforced_iridium_iron_plate", 1),
            ("ecera:sunnarium_part", 1),
            (f"{MOD_ID}:divine_crystal_dust", 1),
            ("minecraft:redstone", 2),
        ],
        800, 400, 512, 300, "ecera:irradiant_reinforced_plate", out_count=1, req_mod="ecera",
    )
    add_moldless(
        "ecera_iridium_rotor", "mana_assembler",
        [
            ("ecera:iridium_ingot", 2),
            ("ecera:sunnarium_alloy", 1),
            ("mhera:carbon_rotor", 1),
            ("minecraft:shulker_shell", 4),
        ],
        1200, 800, 512, 400, "ecera:iridium_rotor", out_count=1, req_mod="ecera",
    )

    # Twilight Forest 8 BOSS Rematch Seals (progression-gated!)
    tf_seal_specs = [
        ("tf_naga_seal", [("twilightforest:naga_scale", 2), ("mhera:gold_plate", 2), ("mhera:circuit", 1)], 800, 1200),
        ("tf_lich_seal", [("twilightforest:naga_scale", 2), ("minecraft:ender_pearl", 4), ("mhera:gold_plate", 2), ("mhera:circuit", 1)], 1200, 1200),
        ("tf_minoshroom_seal", [("twilightforest:raw_meef", 4), ("minecraft:red_mushroom", 4), ("mhera:bronze_plate", 2), ("mhera:circuit", 1)], 1000, 1600),
        ("tf_hydra_seal", [("twilightforest:fiery_blood", 2), ("mhera:heat_conductor", 2), ("mhera:alloy", 2), ("mhera:advanced_circuit", 1)], 1600, 2000),
        ("tf_knight_phantom_seal", [("twilightforest:knightmetal_ingot", 2), ("mhera:steel_plate", 2), ("mhera:advanced_circuit", 1)], 1600, 1600),
        ("tf_ur_ghast_seal", [("twilightforest:carminite", 4), ("minecraft:ghast_tear", 2), ("mhera:alloy", 2), ("mhera:advanced_circuit", 1)], 2000, 2000),
        ("tf_alpha_yeti_seal", [("twilightforest:arctic_fur", 4), ("minecraft:blue_ice", 4), ("mhera:steel_plate", 2), ("mhera:advanced_circuit", 1)], 1400, 2200),
        ("tf_snow_queen_seal", [("twilightforest:alpha_yeti_fur", 2), ("twilightforest:ice_bomb", 4), ("mhera:energy_crystal", 1), ("mhera:advanced_circuit", 1)], 2400, 2000),
    ]
    for seal_id, inp, inorg, org in tf_seal_specs:
        add_moldless(seal_id, "mana_assembler", inp, inorg, org, 512, 600, f"{MOD_ID}:{seal_id}", 1, "twilightforest")

    # Aether Victory Medal, 3 Dungeon Boss Seals, and 3 Configurable Dungeon Keys
    add_moldless("aether_victory_medal", "mana_caster", [("aether:zanite_gemstone", 2), ("mhera:gold_plate", 2), ("mhera:silver_dust", 2)], 600, 600, 384, 400, "aether:victory_medal", 1, "aether")
    add_moldless("aether_slider_seal", "mana_assembler", [("aether:zanite_gemstone", 4), ("mhera:steel_plate", 2), ("mhera:circuit", 1)], 1600, 600, 512, 600, f"{MOD_ID}:aether_slider_seal", 1, "aether")
    add_moldless("aether_valkyrie_queen_seal", "mana_assembler", [("aether:victory_medal", 2), ("mhera:gold_plate", 4), ("mhera:advanced_circuit", 1)], 1800, 1400, 512, 600, f"{MOD_ID}:aether_valkyrie_queen_seal", 1, "aether")
    add_moldless("aether_sun_spirit_seal", "mana_assembler", [("aether:enchanted_gravitite", 2), ("mhera:heat_conductor", 4), ("mhera:energy_crystal", 1)], 2400, 1200, 512, 800, f"{MOD_ID}:aether_sun_spirit_seal", 1, "aether")
    for k_color, k_mat, inorg in [
        ("bronze", "mhera:bronze_plate", 1200),
        ("silver", "mhera:silver_dust", 1800),
        ("gold", "mhera:dense_gold_plate", 2400),
    ]:
        add_moldless(
            f"aether_{k_color}_dungeon_key", "mana_caster",
            [(k_mat, 4), ("aether:enchanted_gravitite", 1), ("mhera:advanced_circuit", 1)],
            inorg, 600, 512, 800, f"aether:{k_color}_dungeon_key", 1, "aether", config_flag="enableAetherKeyRecasting",
        )

    # Cataclysm 8 Locator Eyes + 4 Altar Summon Catalysts
    cat_eyes = [
        ("flame_eye", "minecraft:blaze_powder"),
        ("mech_eye", "mhera:advanced_circuit"),
        ("monstrous_eye", "mhera:obsidian_dust"),
        ("void_eye", "mhera:ender_pearl_dust"),
        ("abyss_eye", "minecraft:prismarine_crystals"),
        ("desert_eye", "minecraft:sandstone"),
        ("cursed_eye", "mhera:lapis_dust"),
        ("storm_eye", "mhera:coil"),
    ]
    for eye_id, cat_mat in cat_eyes:
        add_moldless(
            f"cataclysm_{eye_id}", "mana_assembler",
            [("minecraft:ender_eye", 1), (cat_mat, 4), ("mhera:gold_plate", 2)],
            800, 800, 384, 400, f"cataclysm:{eye_id}", 1, "cataclysm",
        )
    add_moldless("cataclysm_burning_ashes", "mana_assembler", [("minecraft:blaze_powder", 4), ("mhera:sulfur_dust", 4), ("mhera:coal_dust", 4)], 1000, 600, 384, 400, "cataclysm:burning_ashes", 1, "cataclysm")
    add_moldless("cataclysm_abyssal_sacrifice", "mana_assembler", [("minecraft:heart_of_the_sea", 1), ("cataclysm:crystallized_coral_fragments", 4), ("mhera:alloy", 2)], 1200, 1800, 512, 600, "cataclysm:abyssal_sacrifice", 1, "cataclysm")
    add_moldless("cataclysm_necklace_of_the_desert", "mana_assembler", [("cataclysm:ancient_metal_ingot", 2), ("mhera:gold_plate", 4), ("mhera:energy_crystal", 1)], 1600, 1200, 512, 600, "cataclysm:necklace_of_the_desert", 1, "cataclysm")
    add_moldless("cataclysm_strange_key", "mana_assembler", [("cataclysm:black_steel_ingot", 2), ("mhera:lapis_plate", 2), ("mhera:advanced_circuit", 1)], 1600, 1200, 512, 600, "cataclysm:strange_key", 1, "cataclysm")

    # Ice and Fire: Moldless Dragonsteel Smelting & Dragon Blood Synthesis
    for elem, catalyst in [
        ("fire", "mhera:heat_conductor"),
        ("ice", "mhera:lapis_plate"),
        ("lightning", "mhera:coil"),
    ]:
        add_moldless(
            f"iaf_dragonsteel_{elem}_ingot", "mana_caster",
            [("mhera:steel_ingot", 1), (f"iceandfire:{elem}_dragon_blood", 1), (catalyst, 1)],
            800, 600, 512, 400, f"iceandfire:dragonsteel_{elem}_ingot", 1, "iceandfire",
        )
        add_moldless(
            f"iaf_{elem}_dragon_blood", "mana_assembler",
            [("minecraft:glass_bottle", 1), ("#avera:iaf_dragon_scales", 2), (catalyst, 1)],
            0, 800, 384, 300, f"iceandfire:{elem}_dragon_blood", 1, "iceandfire",
        )

    # Specialty Adventure Supplies & Foods (Moldless)
    add_moldless("supply_golden_carrot", "mana_assembler", [("minecraft:carrot", 4), ("mhera:small_gold_dust", 4)], 100, 200, 256, 200, "minecraft:golden_carrot", 4)
    add_moldless("supply_golden_apple", "mana_assembler", [("minecraft:apple", 1), ("mhera:gold_plate", 2)], 200, 300, 256, 240, "minecraft:golden_apple", 1)
    add_moldless("supply_experience_bottle", "mana_assembler", [("minecraft:glass_bottle", 2), ("mhera:lapis_dust", 2)], 250, 250, 256, 200, "minecraft:experience_bottle", 2)
    if cfg.has_121_items:
        add_moldless("supply_trial_key", "mana_assembler", [("mhera:copper_boiler", 1), ("mhera:bronze_plate", 2), ("mhera:circuit", 1)], 800, 400, 384, 400, "minecraft:trial_key", 1)
    add_moldless("supply_tf_meef_stroganoff", "mana_assembler", [("twilightforest:raw_meef", 2), ("minecraft:bowl", 1), ("minecraft:brown_mushroom", 2)], 0, 300, 256, 200, "twilightforest:meef_stroganoff", 1, "twilightforest")
    add_moldless("supply_tf_hydra_chop", "mana_assembler", [("twilightforest:fiery_blood", 1), ("minecraft:cooked_beef", 2)], 0, 500, 256, 240, "twilightforest:hydra_chop", 2, "twilightforest")
    add_moldless("supply_tf_experiment_115", "mana_assembler", [("minecraft:redstone", 4), ("minecraft:sugar", 2), ("mhera:bio_chaff", 2)], 150, 250, 256, 200, "twilightforest:experiment_115", 2, "twilightforest")
    add_moldless("supply_tf_transformation_powder", "mana_assembler", [("twilightforest:borer_essence", 1), ("mhera:energium_dust", 1)], 300, 300, 256, 240, "twilightforest:transformation_powder", 2, "twilightforest")
    add_moldless("supply_aether_white_apple", "mana_assembler", [("minecraft:apple", 1), ("aether:ambrosium_shard", 2)], 150, 250, 256, 200, "aether:white_apple", 2, "aether")
    add_moldless("supply_aether_enchanted_berry", "mana_assembler", [("aether:blue_berry", 4), ("aether:ambrosium_shard", 1)], 200, 200, 256, 200, "aether:enchanted_berry", 4, "aether")
    add_moldless("supply_aether_healing_stone", "mana_assembler", [("aether:ambrosium_shard", 2), ("mhera:lapis_dust", 2)], 300, 300, 256, 240, "aether:healing_stone", 2, "aether")
    add_moldless("supply_cataclysm_blessed_crab_meat", "mana_assembler", [("cataclysm:amethyst_crab_meat", 2), ("mhera:gold_plate", 1)], 200, 400, 256, 240, "cataclysm:blessed_amethyst_crab_meat", 2, "cataclysm")
    add_moldless("supply_iaf_ambrosia", "mana_assembler", [("iceandfire:pixie_dust", 2), ("minecraft:bowl", 1), ("minecraft:sugar", 2)], 200, 600, 384, 300, "iceandfire:ambrosia", 1, "iceandfire")
    add_moldless("supply_iaf_dragon_meal", "mana_assembler", [("minecraft:bone", 4), ("minecraft:beef", 4)], 0, 300, 256, 200, "iceandfire:dragon_meal", 4, "iceandfire")
    add_moldless("supply_iaf_sickly_dragon_meal", "mana_assembler", [("iceandfire:dragon_meal", 1), ("minecraft:spider_eye", 2)], 100, 300, 256, 200, "iceandfire:sickly_dragon_meal", 2, "iceandfire")

    # 4.5 mhera_injections/*.json (DESIGN.md 4.5 complete table!)
    injections: List[Tuple[str, str, Tuple[str, int], List[Tuple[str, int]], Dict[str, Any], Optional[str]]] = [
        # Extractor
        ("ext_slime_ball", "extractor", ("minecraft:slime_ball", 1), [("mhera:rubber", 2)], {}, None),
        ("ext_rotten_flesh", "extractor", ("minecraft:rotten_flesh", 4), [("minecraft:leather", 1)], {}, None),
        ("ext_phantom_membrane", "extractor", ("minecraft:phantom_membrane", 1), [("mhera:carbon_fibre", 2)], {}, None),
        ("ext_ghast_tear", "extractor", ("minecraft:ghast_tear", 1), [("mhera:small_lithium_dust", 4)], {}, None),
        ("ext_tf_borer_essence", "extractor", ("twilightforest:borer_essence", 1), [("mhera:resin", 2)], {}, "twilightforest"),
        ("ext_tf_naga_scale", "extractor", ("twilightforest:naga_scale", 1), [("mhera:carbon_mesh", 1)], {}, "twilightforest"),
        ("ext_aether_swet_ball", "extractor", ("aether:swet_ball", 1), [("mhera:rubber", 2)], {}, "aether"),
        ("ext_aether_aechor_petal", "extractor", ("aether:aechor_petal", 1), [("mhera:organic_toxic_powder", 2)], {}, "aether"),
        ("ext_cat_burning_ashes", "extractor", ("cataclysm:burning_ashes", 1), [("mhera:sulfur_dust", 2)], {}, "cataclysm"),
        ("ext_iaf_pixie_dust", "extractor", ("iceandfire:pixie_dust", 1), [("mhera:energium_dust", 2)], {}, "iceandfire"),
        ("ext_iaf_myrmex_desert_resin", "extractor", ("iceandfire:myrmex_desert_resin", 1), [("mhera:rubber", 3)], {}, "iceandfire"),
        ("ext_iaf_myrmex_jungle_resin", "extractor", ("iceandfire:myrmex_jungle_resin", 1), [("mhera:rubber", 3)], {}, "iceandfire"),
        # Macerator (including aether:ambrosium_shard -> 2x divine_crystal_dust when Aether is loaded)
        ("mac_aether_ambrosium_shard", "macerator", ("aether:ambrosium_shard", 1), [(f"{MOD_ID}:divine_crystal_dust", 2)], {}, "aether"),
        ("mac_aether_gravitite_ore", "macerator", (f"#{cfg.common_ns}:ores/gravitite", 1), [(f"{MOD_ID}:anti_gravity_shard", 1)], {}, "aether"),
        ("mac_radiant_copper", "macerator", ("avera:radiant_copper_ingot", 1), [("avera:radiant_copper_dust", 1)], {}, None),
        ("mac_shulker_shell", "macerator", ("minecraft:shulker_shell", 1), [("mhera:obsidian_dust", 2)], {}, None),
        ("mac_prismarine_shard", "macerator", ("minecraft:prismarine_shard", 2), [("mhera:lapis_dust", 1)], {}, None),
        ("mac_echo_shard", "macerator", ("minecraft:echo_shard", 1), [("mhera:ender_pearl_dust", 2)], {}, None),
        ("mac_nautilus_shell", "macerator", ("minecraft:nautilus_shell", 1), [("mhera:clay_dust", 2)], {}, None),
        ("mac_tf_raw_ironwood", "macerator", ("twilightforest:raw_ironwood", 1), [("mhera:iron_dust", 2)], {}, "twilightforest"),
        ("mac_aether_zanite", "macerator", ("aether:zanite_gemstone", 1), [("mhera:lapis_dust", 1)], {}, "aether"),
        ("mac_cat_coral_fragments", "macerator", ("cataclysm:crystallized_coral_fragments", 1), [("mhera:silicon_dioxide_dust", 2)], {}, "cataclysm"),
        ("mac_cat_ancient_metal", "macerator", ("cataclysm:ancient_metal_ingot", 1), [("mhera:bronze_dust", 2)], {}, "cataclysm"),
        ("mac_iaf_dragonbone", "macerator", ("iceandfire:dragonbone", 1), [("minecraft:bone_meal", 6)], {}, "iceandfire"),
        ("mac_iaf_witherbone", "macerator", ("iceandfire:witherbone", 1), [("mhera:coal_dust", 2)], {}, "iceandfire"),
        # Compressor
        ("cmp_rotten_flesh", "compressor", ("minecraft:rotten_flesh", 8), [("mhera:plant_ball", 1)], {}, None),
        ("cmp_shulker_shell", "compressor", ("minecraft:shulker_shell", 4), [("mhera:obsidian_plate", 1)], {}, None),
        ("cmp_tf_arctic_fur", "compressor", ("twilightforest:arctic_fur", 4), [("mhera:carbon_plate", 1)], {}, "twilightforest"),
        ("cmp_aether_cold_aercloud", "compressor", ("aether:cold_aercloud", 4), [("mhera:cf_powder", 2)], {}, "aether"),
        ("cmp_iaf_stymphalian_feather", "compressor", ("iceandfire:stymphalian_bird_feather", 4), [("mhera:bronze_plate", 1)], {}, "iceandfire"),
        ("cmp_iaf_troll_leather_forest", "compressor", ("iceandfire:troll_leather_forest", 4), [("mhera:carbon_mesh", 1)], {}, "iceandfire"),
        ("cmp_iaf_troll_leather_frost", "compressor", ("iceandfire:troll_leather_frost", 4), [("mhera:carbon_mesh", 1)], {}, "iceandfire"),
        ("cmp_iaf_troll_leather_mountain", "compressor", ("iceandfire:troll_leather_mountain", 4), [("mhera:carbon_mesh", 1)], {}, "iceandfire"),
        ("cmp_cat_crab_meat", "compressor", ("cataclysm:amethyst_crab_meat", 4), [("mhera:bio_chaff", 1)], {}, "cataclysm"),
        # Thermal Centrifuge
        ("cen_magma_cream", "centrifuge", ("minecraft:magma_cream", 4), [("minecraft:blaze_powder", 2), ("mhera:sulfur_dust", 2), ("mhera:rubber", 2)], {"heat": 1000}, None),
        ("cen_wither_skull", "centrifuge", ("minecraft:wither_skeleton_skull", 1), [("mhera:coal_dust", 4), ("mhera:small_obsidian_dust", 4), ("mhera:small_sulfur_dust", 4)], {"heat": 2000}, None),
        ("cen_nether_star", "centrifuge", ("minecraft:nether_star", 1), [("mhera:iridium_shard", 4), ("mhera:energium_dust", 4), ("mhera:diamond_dust", 2)], {"heat": 4000}, None),
        ("cen_tf_carminite", "centrifuge", ("twilightforest:carminite", 4), [("minecraft:redstone", 4), ("mhera:sulfur_dust", 2), ("mhera:small_gold_dust", 3)], {"heat": 1500}, "twilightforest"),
        ("cen_aether_gravitite", "centrifuge", ("aether:enchanted_gravitite", 1), [("mhera:silver_dust", 2), ("mhera:energium_dust", 2), ("mhera:small_lithium_dust", 3)], {"heat": 3000}, "aether"),
        ("cen_iaf_dragon_scales", "centrifuge", ("#avera:iaf_dragon_scales", 4), [("mhera:bio_chaff", 2), ("mhera:small_diamond_dust", 1), ("mhera:ashes", 1)], {"heat": 2000}, "iceandfire"),
        ("cen_iaf_dread_shard", "centrifuge", ("iceandfire:dread_shard", 2), [("mhera:silver_dust", 1), ("mhera:small_lead_dust", 1), ("mhera:lapis_dust", 1)], {"heat": 2000}, "iceandfire"),
    ]
    if cfg.has_121_items:
        injections.append(("ext_breeze_rod", "extractor", ("minecraft:breeze_rod", 1), [("minecraft:wind_charge", 6)], {}, None))

    for name, mach, inp, outs, reqs, req_mod in injections:
        ingredient = {"tag": inp[0][1:]} if inp[0].startswith("#") else {"item": inp[0]}
        doc: Dict[str, Any] = {
            "machine": mach,
            "input": {**ingredient, "count": inp[1]},
            "outputs": [{"item": o, "count": c} for o, c in outs],
            "requirements": reqs,
        }
        if req_mod:
            doc["required_mod"] = req_mod
        emit("mhera_injections", name, doc)

    # 4.5b generator_fuels/*.json (L0-9: optional Ecolera natural gas hybrid resonance fuels)
    emit(
        "generator_fuels",
        "organic_natural_gas_resonance",
        {
            "id": f"{MOD_ID}:organic_natural_gas_resonance",
            "fluid_a": f"{MOD_ID}:organic_mana",
            "rate_a": 1,
            "fluid_b": "ecera:natural_gas",
            "rate_b": 4,
            "fe_per_tick": 800,
            "display_key": "gui.avera.generator.mode.organic_natural_gas_resonance",
            "required_mod": "ecera",
        },
    )
    emit(
        "generator_fuels",
        "inorganic_natural_gas_resonance",
        {
            "id": f"{MOD_ID}:inorganic_natural_gas_resonance",
            "fluid_a": f"{MOD_ID}:inorganic_mana",
            "rate_a": 2,
            "fluid_b": "ecera:natural_gas",
            "rate_b": 4,
            "fe_per_tick": 1_120,
            "display_key": "gui.avera.generator.mode.inorganic_natural_gas_resonance",
            "required_mod": "ecera",
        },
    )

    gear_data.reactions(emit)
    # 4.6 chemical_reaction/*.json (official API mirror for datapack overrides)
    emit(
        "chemical_reaction",
        "unstable_mana",
        {
            "id": f"{MOD_ID}:chemical_reaction/unstable_mana",
            "fluid_inputs": [
                {"fluid": f"{MOD_ID}:inorganic_mana", "amount": 500},
                {"fluid": f"{MOD_ID}:organic_mana", "amount": 500},
                {"fluid": "minecraft:lava", "amount": 500},
            ],
            "item_inputs": [],
            "fluid_outputs": [{"fluid": f"{MOD_ID}:unstable_mana", "amount": 1000}],
            "item_outputs": [],
            "fe_per_tick": 64,
            "duration_ticks": 160,
        },
    )
    emit(
        "chemical_reaction",
        "healing_hot_spring",
        {
            "id": f"{MOD_ID}:chemical_reaction/healing_hot_spring",
            "fluid_inputs": [{"fluid": "mhera:hot_water", "amount": 1000}],
            "item_inputs": [
                {"tag": cfg.sulfur_dust_tag().lstrip("#"), "count": 2},
                {"item": f"{MOD_ID}:divine_crystal_dust", "count": 1},
            ],
            "fluid_outputs": [{"fluid": f"{MOD_ID}:healing_hot_spring", "amount": 1000}],
            "item_outputs": [],
            "fe_per_tick": 48,
            "duration": 160,
            "duration_ticks": 160,
            "heat_tier": "low",
        },
    )
    emit(
        "chemical_reaction",
        "enchanted_gravitite",
        {
            "id": f"{MOD_ID}:chemical_reaction/enchanted_gravitite",
            "required_mod": "aether",
            "fluid_inputs": [{"fluid": "mhera:sodium_hydroxide", "amount": 1000}],
            "item_inputs": [
                {"tag": f"{cfg.common_ns}:shards/anti_gravity", "count": 1},
                {"tag": f"{cfg.common_ns}:dusts/ambrosium", "count": 1},
            ],
            "fluid_outputs": [],
            "item_outputs": [{"item": "aether:enchanted_gravitite", "count": 2}],
            "fe_per_tick": 64,
            "duration": 160,
            "duration_ticks": 160,
            "heat_tier": "none",
        },
    )

    write_json(
        out_root / "data" / MOD_ID / "avera_data_manifest.json",
        {k: sorted(v) for k, v in sorted(manifest.items())},
    )
    count += 1

    return count


def generate_advancements(target: str, write) -> int:
    """Emit the native mana tree. Separate criteria retain progress between visits."""
    forge = target.startswith("forge-")
    directory = "advancements" if forge else "advancement"
    background = ("minecraft:gui/advancements/backgrounds/adventure" if target.startswith("neoforge-26.")
                  else "minecraft:textures/gui/advancements/backgrounds/adventure.png")
    emitted = set()

    def inventory(*items):
        predicate = {"items": [f"{MOD_ID}:{item}" for item in items]}
        return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [predicate]}}

    def placed(block):
        block_id = f"{MOD_ID}:{block}"
        conditions = ({"block": block_id} if target == "forge-1.19.2" else
                      {"location": [{"condition": "minecraft:block_state_property", "block": block_id}]})
        return {"trigger": "minecraft:placed_block", "conditions": conditions}

    def add(name, parent, icon, frame="task", **criteria):
        if name in emitted or (parent is not None and parent not in emitted):
            raise ValueError(f"Invalid advancement or parent: {name} -> {parent}")
        emitted.add(name)
        key = f"advancements.{MOD_ID}.mana.{name}"
        display = {
            "icon": {"item" if forge else "id": f"{MOD_ID}:{icon}"},
            "title": {"translate": key + ".title"},
            "description": {"translate": key + ".description"},
            "frame": frame, "show_toast": parent is not None,
            "announce_to_chat": frame == "challenge", "hidden": False,
        }
        if not criteria:
            criteria = {"acquired": inventory(icon)}
        data = {"display": display, "criteria": criteria, "requirements": [[c] for c in criteria]}
        if parent:
            data["parent"] = f"{MOD_ID}:mana/{parent}"
            data["rewards"] = {"experience": {"task": 5, "goal": 15, "challenge": 35}[frame]}
        else:
            display["background"] = background
        write(f"{directory}/mana/{name}", data)

    add("root", None, "solar_mana_converter", equipment=inventory(*MACHINES, *NAMED_CELLS, *BUCKETS))
    add("converters", "root", "thermal_mana_converter", "goal",
        sunlight=placed("solar_mana_converter"), heat=placed("thermal_mana_converter"))
    add("two_streams", "root", "organic_mana_cell", "goal",
        organic=inventory("organic_mana_cell", "organic_mana_bucket"),
        inorganic=inventory("inorganic_mana_cell", "inorganic_mana_bucket"))
    add("resonance", "two_streams", "mana_fluid_generator", generator=placed("mana_fluid_generator"))
    add("unstable", "two_streams", "unstable_mana_cell",
        fluid=inventory("unstable_mana_cell", "unstable_mana_bucket"))
    add("enchantment", "unstable", "mana_enchantment_upgrader", "goal",
        station=placed("mana_enchantment_upgrader"))
    add("press", "root", "mold_press", press=placed("mold_press"))
    add("imprint", "press", "casting_mold", mold=inventory(*MOLDS))
    add("workshop", "imprint", "mana_assembler", "goal",
        casting=placed("mana_caster"), assembly=placed("mana_assembler"))
    add("dust", "workshop", "divine_crystal_dust")
    add("spring", "dust", "healing_hot_spring_bucket", "goal",
        water=inventory("healing_hot_spring_cell", "healing_hot_spring_bucket"))
    add("coolant", "spring", "mana_coolant_cell_60k", "challenge")
    return len(emitted)


def generate_target(target: str, output_dir: Path) -> Dict[str, int]:
    cfg = TargetConfig(target)
    if output_dir.exists():
        for sub in ("assets", "data"):
            p = output_dir / sub
            if p.exists():
                shutil.rmtree(p)
    output_dir.mkdir(parents=True, exist_ok=True)

    stats = {
        "assets": generate_assets(output_dir, cfg),
        "advancements": generate_advancements(
            target, lambda path, value: write_json(output_dir / "data" / MOD_ID / (path + ".json"), value)
        ),
        "machine_recipes_loot": generate_machine_recipes_and_loot(output_dir, cfg),
        "tags_registries": generate_tags_and_modern_registries(output_dir, cfg),
        "avera_data": generate_avera_data(output_dir, cfg),
    }
    (output_dir / ".avera-generated-output").write_text(f"{target}\n", encoding="utf-8")
    return stats


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate version-isolated Advera resources & datapack")
    parser.add_argument("--target", required=True, choices=TARGETS, help="Target platform")
    parser.add_argument("--output", required=True, type=Path, help="Output directory")
    args = parser.parse_args()

    stats = generate_target(args.target, args.output)
    total = sum(stats.values())
    print(f"[generate_data] target={args.target} files={total} breakdown={stats}")


if __name__ == "__main__":
    main()
