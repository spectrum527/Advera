<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Advera (冒险纪元)</h1>

[简体中文](README.md) | **English**

![Advera (冒险纪元) project cover](assets/brand/cover.png)

An adventure and combat industrial expansion for the **Era Tech Mod Ecosystem** (Mod ID: `avera`, sole required mod dependency: **Machinera (`mhera`) v2.2.0+**).

Centered around **Inorganic Mana Fluid (`avera:inorganic_mana`)**, **Organic Mana Fluid (`avera:organic_mana`)**, and two **Machinera** Chemical Reaction Pool derivatives—**Unstable Mana Fluid (`avera:unstable_mana`)** and **Healing Hot Spring Water (`avera:healing_hot_spring`)**—Advera integrates vanilla monster drops and four optional adventure mods (**The Twilight Forest**, **The Aether**, **L_Ender's Cataclysm**, and **Ice and Fire**) into the Machinera industrial progression. All adventure mod integrations are strictly optional and data-driven; Advera runs cleanly with vanilla mobs and Machinera alone.

## Key Features

1. **Mana Fluids, Chemical Synthesis & Dual-Fluid Resonance Power**
   - Four non-infinite fluids with 64-stackable named Machinera Universal Fluid Cells and buckets: Inorganic Mana, Organic Mana, Unstable Mana, and Healing Hot Spring Water (heals players and friendly/tamed entities only, cleansing Poison and Wither).
   - **Solar Mana Converter (`avera:solar_mana_converter`)** and **Thermal Mana Converter (`avera:thermal_mana_converter`)**: convert vanilla and adventure-mod monster drops into mana fluids; the Thermal variant draws Machinera HU heat for rapid processing and tiered yield bonuses up to 2.0× at Tier 5.
   - **Mana Fluid Generator (`avera:mana_fluid_generator`)**: HV generator supporting Inorganic Burst (`160 EU/t`), Organic Endurance (`100 EU/t`), and Dual-Fluid Resonance (`360 EU/t`, +38.5% output and energy density).
   - Registers Unstable Mana and Healing Hot Spring Water recipes via Machinera's public `ChemicalReactionRecipes.registerAddon` API and injects monster-material processing chains into Machinera's Extractor, Macerator, Compressor, and Thermal Centrifuge.
2. **Mold Pressing, Mana Fabrication & Boss Re-Fight Progression**
   - **Mold Press (`avera:mold_press`)**: imprints clean templates using clay balls **without consuming the original item**, stripping all enchantments, durability damage, and custom NBT/Data Components. Rare artifacts imprint limited-use fragile molds (`fragile_*_mold`).
   - **Mana Caster (`avera:mana_caster`)** and **Mana Assembler (`avera:mana_assembler`)**: reuse 100% Machinera industrial components for artifact replication, moldless Divine Crystal Wafer (`avera:divine_crystal_wafer`) casting, industrial Dragonsteel & Dragon Blood automation, and boss re-fight summoning seals for The Twilight Forest (8 bosses) and The Aether (3 dungeon bosses).
3. **High-Voltage Executioner (`avera:high_voltage_executioner`)**
   - HV `3×3×2` mob harvester that exempts players, tamed/owned entities, and blacklisted peaceful mobs while respecting boss shields and damage caps.
   - Toggleable **Loot Drop Mode** (`0–3` power-scaled Looting slider) and **Fluid Harvest Mode** (nonlinear fluid yield calculated once at kill time from `maxHealth`).
4. **Mana Quencher & Exclusive Weapon Enchantments**
   - EV **Mana Quencher (`avera:mana_quencher`)** progressively quenches melee weapons (`0 → 1 → 2 → 3`) with coexisting exclusive enchantments **Arcane Strike (`avera:arcane_strike`, +20%/+50%/+100% independent magic damage)** and **Decay (`avera:decay`, 4 s Wither I/II/IV)**.
5. **Unstable Mana Line: Mana Bomb Maker & Mana Enchantment Upgrader**
   - **Mana Bomb Maker (`avera:mana_bomb_maker`)**: produces non-terrain-griefing, pet-safe magic-damage **Unstable Mana Bombs (`avera:unstable_mana_bomb`)**.
   - **Mana Enchantment Upgrader (`avera:mana_enchantment_upgrader`)**: consumes Unstable Mana, Lapis Dust, and EU via an interactive enchantment list to push standard multi-level enchantments past vanilla caps (permanently excluding Arcane Strike, Decay, and single-level enchantments).
6. **Ecosystem & Tool Compatibility**
   - Ships built-in bilingual **Wikiera** documentation (`assets/avera/era_wiki/`) and an `EraRecipeProvider` Java SPI.
   - Isolated optional `compat/` support for JEI, EMI, Jade, WTHIT, The One Probe, and Curios.

## Supported Platforms & Building

> Place the four external **Machinera (`mhera`) `2.2.0`** JARs in the read-only sibling directory `../.mhera-libs/` (or override via `-Pmhera_libs_dir=<path>` / `AVERA_MHERA_LIBS_DIR`; falls back cleanly to `../Ecolera/.mhera-libs` and `../Transitera/.mhera-deps`).

| Minecraft | Loader | Java | Build Command |
| --- | --- | ---: | --- |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` |
| 1.19.2 | Forge 43.5.0 | 17 | `cd forge-1.19.2 && ./gradlew build reobfJar` |

Verification commands:

```bash
# Static validation for textures, GUI coordinates, localization, Wikiera symmetry, and 4-target datagen
python3 assets-gen/verify_assets.py

# Formatting, common-module import guard, asset isolation check, unit tests, and NeoForge builds
./gradlew spotlessApply check build

# Forge 1.19.2 build and SRG reobfuscation
cd forge-1.19.2 && ./gradlew build reobfJar

# Cleanroom and 4-JAR bytecode/resource/version-boundary audit
python3 tools/ci/audit_jars.py
```

## License

- Source code: `LGPL-3.0-only` (see [LICENSE](LICENSE) and [COPYING](COPYING))
- Original and Machinera-template-derived game artwork: `CC BY-SA 4.0` (see [LICENSE-ASSETS](LICENSE-ASSETS) and [assets/SOURCES.md](assets/SOURCES.md))
- Attribution and project notice: see [NOTICE.md](NOTICE.md)
