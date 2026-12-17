<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Advera (冒险纪元)</h1>

[简体中文](README.md) · **English**

![Advera (冒险纪元) project cover](assets/brand/cover.png)

> `main` tracks 4.x. The `Legacy` branch preserves 3.9.9. Use Machinera 4.x on the same Minecraft version and loader. Back up older worlds and migrate only a copy.

Advera (`avera`) is an exploration and combat industrial addon for [Machinera](https://github.com/spectrum527/Machinera) in the Era tech mod ecosystem. It turns monster drops and hostile mobs into mana fluids that run resonant FE generators, hot-spring healing pools, mold-based gear replication, boss rematch seals, automated mob execution, melee weapon quenching, block-safe mana bombs, and overcapped enchantments.

Machinera (`mhera` 4.x) is the only required dependency. Support for The Twilight Forest, The Aether, L_Ender's Cataclysm, and Ice and Fire runs on conditional datapacks and runtime registry pruning. Without any adventure mods installed, Advera starts cleanly with plain Vanilla mobs and Machinera and keeps every machine and progression loop playable.

## Gallery

Click an image to view it at full size.

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/01-machine-wall.png"><img src="docs/gallery/01-machine-wall.png" alt="Machine wall" width="260"></a><br>
      Machine wall
    </td>
    <td align="center">
      <a href="docs/gallery/en/02-gui-mana-caster.png"><img src="docs/gallery/en/02-gui-mana-caster.png" alt="Mana Caster" width="260"></a><br>
      Mana Caster
    </td>
    <td align="center">
      <a href="docs/gallery/en/03-gui-solar-mana-converter.png"><img src="docs/gallery/en/03-gui-solar-mana-converter.png" alt="Solar Mana Converter" width="260"></a><br>
      Solar Mana Converter
    </td>
  </tr>
</table>

## Download and install

Install [Machinera](https://github.com/spectrum527/Machinera) (`mhera` 4.x) for your Minecraft version first, then put the matching `avera` JAR into your instance's `mods/` folder. Multiplayer requires the mod on both the client and the dedicated server.

[3.9.9 legacy release](https://github.com/spectrum527/Advera/releases/tag/v3.9.9) · [Design specification](spec/DESIGN.md) · [Registry and API contracts](spec/CONTRACTS.md)

| Minecraft | Loader | Java | Release file |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `avera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `avera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `avera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `avera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `avera-neoforge-26.2-4.1.0.jar` |

Every companion mod is optional. Uninstalled mods, version-specific items, and unfinished WIP items are skipped silently at runtime.

| Optional mod | Namespace | Integration scope and version notes |
| --- | --- | --- |
| The Twilight Forest | `twilightforest` | All five targets; drop conversion, armor/weapon/scepter replication, fragile artifact molds, and 8 boss rematch seals |
| The Aether | `aether` | 1.19.2, 1.20.1, and 1.21.1 (silently skipped on 26.x); gear and accessory replication, Victory Medal casting, and 3 dungeon boss rematch seals |
| L_Ender's Cataclysm | `cataclysm` | 1.19.2, 1.20.1, and 1.21.1 (with per-item guards for version additions); boss weapon/gauntlet replication, locator eyes, and altar offerings |
| Ice and Fire (Official / CE) | `iceandfire` | 1.19.2 / 1.20.1 official releases and 1.21.1 community port; forge-free Dragonsteel smelting, Dragon Blood bottling from scales, and dragon gear |
| [Wikiera](https://github.com/spectrum527/Wikiera) | `wikiera` | Built-in bilingual handbook (`assets/avera/era_wiki/`) and live `EraRecipeProvider` recipe/usage lookup |
| Recipe, HUD, and slot mods | `compat/` | Isolated optional support for JEI, EMI, Jade, WTHIT, The One Probe, and Curios |

## Gameplay and machines

### Mana fluids and chemical synthesis

Advera adds four fluids. None of them can form `2×2` infinite sources, and each has a bucket plus a `64`-stackable Machinera Universal Fluid Cell.

| Fluid | ID | Source | Properties and uses |
| --- | --- | --- | --- |
| Inorganic Mana Fluid | `avera:inorganic_mana` | Mana converters or High-Voltage Executioner on inorganic/hybrid mobs | Base inorganic mana for power generation, casting, assembly, weapon quenching, and chemical synthesis |
| Organic Mana Fluid | `avera:organic_mana` | Mana converters or High-Voltage Executioner on organic/hybrid mobs | Base organic mana for power generation, casting, assembly, weapon quenching, and chemical synthesis |
| Unstable Mana Fluid | `avera:unstable_mana` | Machinera Chemical Reaction Pool (`500 mB` inorganic + `500 mB` organic + `500 mB` lava into `1,000 mB`) | Deals `2.0` mana burn damage every `20` ticks on world contact; cannot fuel generators; feeds the Mana Bomb Maker and Mana Enchantment Upgrader |
| Healing Hot Spring Water | `avera:healing_hot_spring` | Machinera Chemical Reaction Pool (`1,000 mB` hot water + `2` sulfur dust + `1` Ambrosium Shard Dust into `1,000 mB`) | Heals players and friendly or tamed mobs (`2.0 HP` every `20` ticks plus Regeneration II, and clears Poison and Wither); never heals hostile mobs |

Early on, the Solar Mana Converter (`avera:solar_mana_converter`) converts mob drops such as rotten flesh, bones, and blaze rods under daylight with no FE input at `1.0×` base yield. Once you build Machinera heat generators, the Thermal Mana Converter (`avera:thermal_mana_converter`) pulls up to `100 HU/t` from adjacent heat sources (`1,200 HU` per operation, as fast as `12` ticks) and multiplies fluid output by material tier from `1.0×` (T1) up to `2.0×` (T5). Both converters pause when an output tank lacks room for the full batch, so items and fluids are never lost.

Unstable Mana and Healing Hot Spring Water register directly into Machinera's Chemical Reaction Pool through the public `ChemicalReactionRecipes.registerAddon` API. To make Ambrosium Shard Dust (`avera:divine_crystal_dust`) for hot spring water, crush The Aether's Ambrosium Shards (`aether:ambrosium_shard`) in a Machinera Macerator (1→2) when The Aether is installed, or synthesize 4 dust directly in the Mana Caster without a mold. Advera also adds monster-drop recipes to Machinera's Extractor, Macerator, Compressor, and Thermal Centrifuge so mob-farm byproducts can be processed into rubber, carbon fibre, sulfur dust, silicon dioxide dust, and iridium shards.

With The Aether installed, process 1 Gravitite Ore in the Macerator to get 1 **Anti-Gravity Shard** (`avera:anti_gravity_shard`). Combine the shard with 1 Ambrosium Shard Dust and 1,000 mB of Sodium Hydroxide Solution in a standard Chemical Reaction Pool. After 8 seconds, the pool produces 2 Enchanted Gravitite (`aether:enchanted_gravitite`).

### Dual-fluid power and mob harvesting

The Mana Fluid Generator (`avera:mana_fluid_generator`) has a shared base output limit of `2,048 FE/t` with a `2,000,000 FE` buffer, two `16,000 mB` fluid tanks, and an item charging slot. Its operating mode changes automatically based on tank contents.

| Mode | Condition | Consumption | Output | Energy density |
| --- | --- | --- | ---: | ---: |
| Inorganic Burst | Inorganic Mana only | `2 mB/t` inorganic | `640 FE/t` | `320 FE/mB` |
| Organic Endurance | Organic Mana only | `1 mB/t` organic | `400 FE/t` | `400 FE/mB` |
| Dual Resonance | Both fluids present | `2 mB/t` inorganic + `1 mB/t` organic | `1,440 FE/t` | `480 FE/mB` |
| Organic blend | Requires Ecolera | 1 mB/t organic mana + 4 mB/t natural gas | 800 FE/t | 160 FE/mB |
| Inorganic blend | Requires Ecolera | 2 mB/t inorganic mana + 4 mB/t natural gas | 1,120 FE/t | About 186.67 FE/mB |

Running both fluids together raises power output and energy per millibucket by `38.5%` compared with burning each fluid on its own.

The High-Voltage Executioner (`avera:high_voltage_executioner`) is a harvester that shocks hostile mobs inside the `3×3×2` space directly above it (up to `8` targets every `10` ticks at `8.0` base damage). It spares players, tamed or owned pets, armor stands, and blacklisted peaceful mobs, and applies standard entity damage so native boss shields, Slider pickaxe rules, and Cataclysm damage caps stay intact. A button in the GUI switches between two harvest modes:

- Loot Mode has a `0` to `3` Looting slider costing `256 / 512 / 1,024 / 2,048 FE` per target per strike and collects drops into `9` internal output slots.
- Fluid Mode charges a flat `256 FE` per target per strike, suppresses item and XP drops, and pays out mana fluid once on kill from a nonlinear curve based on `maxHealth` (`216 mB` at `20 HP`, capped at `2,500 mB`).

### Mold pressing, fabrication, and boss rematches

Once you obtain a piece of adventure gear through exploration, the Mold Press, Mana Caster, and Mana Assembler let you replicate clean copies from Machinera industrial parts and craft boss rematch items.

| Machine | ID | Tier | Role |
| --- | --- | --- | --- |
| Mold Press | `avera:mold_press` | 64,000 FE | Presses clay balls against a reference item without consuming it, and strips enchantments, damage, custom names, and NBT / Data Components |
| Mana Caster | `avera:mana_caster` | 512,000 FE | Casts armor, shields, greatswords, hammers, and baubles from molds, plus moldless Ambrosium Shard Dust and Dragonsteel ingots |
| Mana Assembler | `avera:mana_assembler` | 512,000 FE | Combines Machinera plates, motors, coils, and circuits into multi-part weapons, scepters, consumables, Dragon Blood bottles, and boss rematch items |

Standard gear takes `4` clay balls to imprint a reusable mold. Rare single-use artifacts (Totem of Undying, Enchanted Golden Apple, Heavy Core, Glass Sword, Ore Magnet, Life Shard, Gorgon Head, and similar items) take `16` clay balls to imprint a limited-use fragile mold (`fragile_*_mold`) that cannot be repaired or enchanted with Unbreaking. For boss rematches and progression bottlenecks, the Mana Caster and Mana Assembler also craft moldless rematch seals (`8` for The Twilight Forest and `3` for The Aether, crafted from trophies or drops from that stage), Aether Victory Medals, Cataclysm locator eyes and altar offerings, and Ice and Fire Dragonsteel ingots without needing a live captive dragon.

### Weapon quenching, mana bombs, and enchantment upgrades

The Mana Quencher (`avera:mana_quencher`) upgrades melee weapons one level at a time (from `0` to `1`, `2`, and `3`) with two exclusive enchantments that coexist on the same weapon and stack with Sharpness or Smite. Arcane Strike (`avera:arcane_strike`) adds `20% / 50% / 100%` armor-bypassing magic damage on melee attacks, including sweep hits, with guards against recursion and invulnerability-frame loss. Decay (`avera:decay`) applies `4` seconds of Wither `I / II / IV`. Neither enchantment appears in enchanting tables, loot chests, or villager trades.

For ranged area damage, the Mana Bomb Maker (`avera:mana_bomb_maker`) condenses `10 mB` of Unstable Mana and `800 FE` into an Unstable Mana Bomb (`avera:unstable_mana_bomb`). Thrown bombs detonate on impact across a `4`-block radius, dealing `30` magic damage at the center down to `6` at the edge. Explosions leave blocks and tamed pets untouched and do not start fires, though the thrower can still take self-damage up close.

In the Mana Enchantment Upgrader (`avera:mana_enchantment_upgrader`), you can feed Unstable Mana through fluid pipes, right-clicked buckets or cells, or the GUI fluid slot. Insert an enchanted item or enchanted book, choose an enchantment from the scrollable list, and spend Unstable Mana, Lapis Dust, and FE to push multi-level enchantments past vanilla limits (`+3` levels above the vanilla cap by default, up to a global cap of `10`). Arcane Strike, Decay, and single-level enchantments such as Mending or Silk Touch are excluded.

## Advancements

Obtain an Advera machine or collect mana or healing spring water in a bucket or cell to reveal the Advera tab. Its 12 advancements cover conversion, molds, casting and cooling. You can collect the two types of mana separately and finish the entire tree without any optional adventure mods.

## Migrating to 4.x

Machinera 4.0.0 automatically backs up and migrates a copy of a 3.2.5 or 3.9.9 world when you first open it. The generator stores its buffer, prepaid generation and batch rate separately in `fe`, `pending_fe` and `pending_max_fe_per_tick`. The fuel identity and mode survive a restart. Electrical amounts and rates scale by four once. Heat, fluid volumes and operation times stay unchanged.

Custom recipes use `fe_per_tick` and quenching uses `per_level_fe_costs`. Charging and external output share the generator’s throughput allowance. Up to four I/O upgrades count towards that limit.

## Build from source

The repository uses a unified root Gradle 9.2.1 + ModDevGradle (`moddev` + `legacyforge`) build for `:common`, `:test`, both Forge targets (`1.19.2`, `1.20.1`), and all three NeoForge targets (`1.21.1`, `26.1.2`, `26.2`). All five targets share pure Java 17 domain logic in `src/common` and the Python asset and datagen scripts in `assets-gen/`, with shared Forge code in `src/forge/shared` and shared NeoForge code in `src/neoforge/shared`.

### Requirements and Machinera JARs

- JDK 17 for Forge 1.19.2 and Forge 1.20.1, JDK 21 for `:common` unit tests and NeoForge 1.21.1, and JDK 25 for NeoForge 26.1.2 and 26.2.
- Python 3 with Pillow for multi-version datagen, texture and GUI verification, and JAR bytecode audits.
- External [Machinera 4.1.0](https://github.com/spectrum527/Machinera) JARs placed in the read-only sibling folder `../.mhera-libs/` (you can also set `-Pmhera_libs_dir=<path>` or `AVERA_MHERA_LIBS_DIR`, and the build falls back to `../Ecolera/.mhera-libs` and `../Transitera/.mhera-deps` if needed).

```text
../.mhera-libs/
├── mhera-forge-1.19.2-4.1.0.jar
├── mhera-forge-1.20.1-4.1.0.jar
├── mhera-neoforge-1.21.1-4.1.0.jar
├── mhera-neoforge-26.1.2-4.1.0.jar
└── mhera-neoforge-26.2-4.1.0.jar
```

### Build and verification commands

Run these commands from the repository root (on Windows, replace `./gradlew` with `gradlew.bat`):

```bash
# Validate pixel masks, GUI coordinates, localization keys, Wikiera symmetry, and 5-target datagen
python3 assets-gen/verify_assets.py

# Format Java sources, check zero-platform imports and asset registration, run unit tests, and build all 5 JARs
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# Audit workspace cleanliness and verify bytecode isolation, version boundaries, and metadata across all 5 JARs
python3 tools/ci/audit_jars.py
```

The build writes the five release JARs to:

- `src/forge/1.19.2/build/libs/avera-forge-1.19.2-4.1.0.jar`
- `src/forge/1.20.1/build/libs/avera-forge-1.20.1-4.1.0.jar`
- `src/neoforge/1.21.1/build/libs/avera-neoforge-1.21.1-4.1.0.jar`
- `src/neoforge/26.1.2/build/libs/avera-neoforge-26.1.2-4.1.0.jar`
- `src/neoforge/26.2/build/libs/avera-neoforge-26.2-4.1.0.jar`

## License and notice

Advera is an independent open-source community project with no commercial or official affiliation with the rights holders of any optional adventure mods. This repository contains no decompiled third-party code, bundled binaries, or proprietary assets.

- Source code: `LGPL-3.0-only` ([LICENSE](LICENSE) · [COPYING](COPYING))
- Game artwork (original textures and Machinera `CC BY-SA 4.0` template derivatives): `CC BY-SA 4.0` ([LICENSE-ASSETS](LICENSE-ASSETS) · [assets/SOURCES.md](assets/SOURCES.md))
- Attribution and project notice: [NOTICE.md](NOTICE.md). All Era tech mod ecosystem repositories (hosted across `spectrum527`, `Alexme9125`, and `MongolslingoNavy` on GitHub) are authored and maintained by the same maintainer team (Alex9125 / Era Ecosystem).
