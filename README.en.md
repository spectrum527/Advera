<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Advera (冒险纪元)</h1>

[简体中文](README.md) · **English**

![Advera (冒险纪元) project cover](assets/brand/cover.png)

> `main` tracks 4.x, and the `Legacy` branch preserves 3.9.9. Pair 4.x with Machinera 4.x on the same Minecraft version and loader. Back up older worlds first and migrate only a copy.

Advera (`avera`) is an exploration and combat industrial addon for [Machinera](https://github.com/spectrum527/Machinera) in the Era tech mod ecosystem. It processes monster drops and hostile mobs into mana fluids for dual-fluid power generation, healing hot springs, mold-based gear replication, boss rematch seals, automated mob execution, melee weapon quenching, block-safe mana bombs, and overcapped enchantments.

Machinera (`mhera` 4.x) is the only required dependency. Integration with The Twilight Forest, The Aether, L_Ender's Cataclysm, and Ice and Fire uses conditional datapacks and runtime registry checks. Without any adventure mods installed, Advera runs with vanilla mobs and Machinera alone while keeping every machine and progression line functional.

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

| Minecraft | Loader | Java | Artifact |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `avera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `avera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `avera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `avera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `avera-neoforge-26.2-4.1.0.jar` |

All companion mods below are optional. Uninstalled mods and unfinished items are hidden automatically at runtime.

| Optional mod | Namespace | Integration scope and version notes |
| --- | --- | --- |
| The Twilight Forest | `twilightforest` | All five targets; drop conversion, gear and scepter replication, fragile artifact molds, and 8 boss rematch seals |
| The Aether | `aether` | 1.19.2, 1.20.1, and 1.21.1; gear and accessory replication, chemical Gravitite processing, Victory Medals, and 3 dungeon boss rematch seals |
| L_Ender's Cataclysm | `cataclysm` | 1.19.2, 1.20.1, and 1.21.1; boss weapon and gauntlet replication, locator eyes, and altar offerings |
| Ice and Fire (Official / CE) | `iceandfire` | 1.19.2 / 1.20.1 official builds and 1.21.1 community port; industrial Dragonsteel smelting, Dragon Blood bottling from scales, and dragon gear |
| [Wikiera](https://github.com/spectrum527/Wikiera) | `wikiera` | Built-in bilingual handbook entries and live machine recipe lookup |
| Recipe, HUD, and slot mods | — | Optional support for JEI, EMI, Jade, WTHIT, The One Probe, and Curios |

## Core gameplay and machines

1. Mana fluids and chemical processing: Adds Inorganic Mana (`avera:inorganic_mana`), Organic Mana (`avera:organic_mana`), Unstable Mana (`avera:unstable_mana`), and Healing Hot Spring Water (`avera:healing_hot_spring`), each with a bucket and stackable Universal Fluid Cell. Early setups convert monster drops under daylight in the Solar Mana Converter, while mid-game lines draw heat from Machinera heat generators in the Thermal Mana Converter for faster processing and higher yields, alongside new monster-byproduct recipes in Machinera's Chemical Reaction Pool, Macerator, Extractor, and Thermal Centrifuge.
2. Dual-fluid power and mob harvesting: The Mana Fluid Generator runs on either base mana fluid alone, combines both for higher resonant output, and supports natural-gas co-firing when Ecolera is installed. The High-Voltage Executioner shocks hostile mobs above it while sparing players and tamed pets and respecting native boss shields and damage caps, switching between item-drop harvesting (with adjustable Looting) and max-health mana-fluid extraction.
3. Mold pressing, gear fabrication, and boss rematches: The Mold Press imprints clay molds from a reference item without consuming the original and strips enchantments, wear, and custom data; regular gear produces reusable molds while rare single-use artifacts produce limited-use fragile molds. The Mana Caster and Mana Assembler then mass-produce gear with mana fluids and Machinera components, or synthesize moldless boss rematch seals, locator eyes, altar offerings, and Dragonsteel ingots.
4. Weapon quenching, mana bombs, and enchantment upgrades: The Mana Quencher adds two exclusive melee enchantments, Arcane Strike (armor-bypassing bonus magic damage) and Decay (Wither affliction). The Mana Bomb Maker condenses Unstable Mana into throwable bombs that deal area magic damage without breaking blocks, lighting fires, or harming tamed pets. The Mana Enchantment Upgrader spends Unstable Mana, Lapis Dust, and FE to raise standard multi-level enchantments above vanilla level caps.

Detailed machine specifications, fluid power ratios, and recipe tables are documented in [spec/DESIGN.md](spec/DESIGN.md) and in the in-game Wikiera handbook.

## Build from source

The repository uses a unified root Gradle 9.2.1 + ModDevGradle build covering `:common`, `:test`, Forge (`1.19.2`, `1.20.1`), and NeoForge (`1.21.1`, `26.1.2`, `26.2`), sharing pure Java 17 domain logic in `src/common`, platform layers in `src/forge/shared` and `src/neoforge/shared`, and resource generators in `assets-gen/`.

### Requirements and Machinera JARs

- JDK 17 for Forge 1.19.2 and 1.20.1, JDK 21 for `:common` tests and NeoForge 1.21.1, and JDK 25 for NeoForge 26.1.2 and 26.2.
- Python 3 with Pillow for multi-version datagen, asset and wiki checks, and release JAR audits.
- [Machinera 4.1.0](https://github.com/spectrum527/Machinera) JARs placed in the read-only sibling directory `../.mhera-libs/` (or configured via `-Pmhera_libs_dir=<path>` or `AVERA_MHERA_LIBS_DIR`).

```text
../.mhera-libs/
├── mhera-forge-1.19.2-4.1.0.jar
├── mhera-forge-1.20.1-4.1.0.jar
├── mhera-neoforge-1.21.1-4.1.0.jar
├── mhera-neoforge-26.1.2-4.1.0.jar
└── mhera-neoforge-26.2-4.1.0.jar
```

### Build and verification commands

Run these commands from the repository root (replace `./gradlew` with `gradlew.bat` on Windows). Built JARs are written to `build/libs/` under each target subproject.

```bash
# Verify textures, GUI coordinates, localization keys, Wikiera symmetry, and generated data
python3 assets-gen/verify_assets.py

# Format sources, run static checks and unit tests, and build all five release JARs
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# Audit workspace cleanliness, bytecode isolation, and target resource boundaries
python3 tools/ci/audit_jars.py
```

## License and notice

Advera is an independent open-source community project with no commercial or official affiliation with the rights holders of any optional adventure mods. This repository contains no decompiled third-party code, bundled binaries, or proprietary assets.

- Source code is licensed under `LGPL-3.0-only` ([LICENSE](LICENSE) · [COPYING](COPYING)).
- Original textures, GUI artwork, and derivatives of Machinera `CC BY-SA 4.0` templates are licensed under `CC BY-SA 4.0` ([LICENSE-ASSETS](LICENSE-ASSETS) · [assets/SOURCES.md](assets/SOURCES.md)).
- Attribution and project notices are in [NOTICE.md](NOTICE.md). All Era ecosystem repositories across the `spectrum527`, `Alexme9125`, and `MongolslingoNavy` GitHub accounts are developed and maintained by the same team (Alex9125 / Era Ecosystem).
