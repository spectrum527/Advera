<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 冒险纪元 (Advera)</h1>

**简体中文** | [English](README.en.md)

![冒险纪元 (Advera) 项目封面](assets/brand/cover.png)

面向 **纪元（Era）科技模组生态** 的探索与战斗工业联动扩展模组（Mod ID: `avera`，唯一硬前置 **机电纪元 / Machinera `mhera` v2.2.0+**）。

本模组以 **无机魔力流体（`avera:inorganic_mana`）**、**有机魔力流体（`avera:organic_mana`）** 及经机电纪元化学反应池合成的 **不稳定魔力流体（`avera:unstable_mana`）** 与 **治愈温泉水（`avera:healing_hot_spring`）** 为核心，将原版怪物及四大可选冒险模组（暮色森林 `twilightforest`、天境 `aether`、灾变 `cataclysm`、冰与火 `iceandfire`）的掉落生态、神器量产与 BOSS 重战流程无缝纳入机电纪元工业体系。未安装任何冒险模组时，纯靠原版生物与机电纪元即可零报错启动并完整游玩全部核心循环。

## 核心内容

1. **魔力流体、化学反应池与双流体共振发电**
   - 四种核心流体（均禁用 2×2 无限水，配套 64 堆叠通用命名流体单元与桶）：无机魔力流体、有机魔力流体、不稳定魔力流体、治愈温泉水（仅治疗玩家与友方/驯服生物，清除中毒与凋零）。
   - **太阳能怪物材料转化机（`avera:solar_mana_converter`）** 与 **热能怪物材料转化机（`avera:thermal_mana_converter`）**：将原版与冒险模组怪物材料转化为魔力流体；热能版接入机电纪元 HU 热源，最高提供 T5 档 2.0× 产率加成与高速处理。
   - **魔力流体发电机（`avera:mana_fluid_generator`）**：HV 级发电机，支持无机爆发（`160 EU/t`）、有机续航（`100 EU/t`）与双流体混合共振（`360 EU/t`，功率与能量密度双提升 +38.5%）。
   - 通过 `Machinera >= 2.2.0` 官方 `ChemicalReactionRecipes.registerAddon` API 注册不稳定魔力流体与治愈温泉水化学反应配方，并动态扩展机电纪元提取机、粉碎机、压缩机与热力离心机的怪物材料工业配方。
2. **模具压印、魔力熔铸/组装量产与 BOSS 重战闭环**
   - **模具机（`avera:mold_press`）**：消耗黏土球压印白板模具，**绝不消耗原物品**，强制剥离附魔、损伤与自定义 NBT/Data Components；极稀有神器产出限次易碎模具（`fragile_*_mold`）维持探索价值。
   - **魔力熔铸机（`avera:mana_caster`）** 与 **魔力组装机（`avera:mana_assembler`）**：100% 复用机电纪元工业零件实现神器白板复刻、无模具直造神能晶片（`avera:divine_crystal_wafer`）、三系龙钢与龙血瓶自动化，以及暮色森林 8 大 BOSS 与天境 3 大地牢 BOSS 重战召唤印记。
3. **高压处决台（`avera:high_voltage_executioner`）**
   - HV 级 `3×3×2` 区域生物收割设备，豁免玩家、驯服生物与黑名单友好生物，严格尊重 BOSS 原生护盾与伤限。
   - 一键切换 **掉落物模式（`0–3` 级耗电抢夺滑条）** 与 **流体模式（按击杀瞬间最大生命值非线性产液）**。
4. **终局淬火机与双专属附魔**
   - EV 级 **淬火机（`avera:mana_quencher`）** 逐级（`0 → 1 → 2 → 3`）为近战武器淬炼可共存的专属附魔 **附术（`avera:arcane_strike`，+20%/+50%/+100% 独立法伤）** 与 **衰变（`avera:decay`，4 秒凋零 I/II/IV）**。
5. **不稳定魔力产线：魔力炸药机与魔力升级台**
   - **魔力炸药机（`avera:mana_bomb_maker`）**：批量凝结不破方块、豁免驯服宠物的高额法伤 **不稳定魔力炸弹（`avera:unstable_mana_bomb`）**。
   - **魔力升级台（`avera:mana_enchantment_upgrader`）**：消耗不稳定魔力流体、青金石粉与电能，在交互列表中将常规多级附魔突破原版上限（恒禁附术、衰变及单级无增益附魔）。
6. **多生态与工具联动**
   - 内置双语 **百科纪元（Wikiera）** 工程手册（`assets/avera/era_wiki/`）与 `EraRecipeProvider` SPI。
   - 可选隔离兼容 JEI、EMI、Jade、WTHIT、The One Probe 与 Curios。

## 支持平台与构建

> 外部前置 **机电纪元 / Machinera (`mhera`) `2.2.0`** 四端 JAR 需置于仓外只读目录 `../.mhera-libs/`（亦支持通过 `-Pmhera_libs_dir=<path>` 或环境变量 `AVERA_MHERA_LIBS_DIR` 指定，未找到时自动回退检索 `../Ecolera/.mhera-libs` 与 `../Transitera/.mhera-deps`）。

| Minecraft | 加载器 | Java | 构建命令 |
| --- | --- | ---: | --- |
| 1.21.1 | NeoForge 21.1.265 | 21 | `./gradlew :neoforge:1.21.1:jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `./gradlew :neoforge:26.1.2:jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `./gradlew :neoforge:26.2:jar` |
| 1.19.2 | Forge 43.5.0 | 17 | `cd forge-1.19.2 && ./gradlew build reobfJar` |

常用校验命令：

```bash
# 美术、GUI 坐标、双语、Wikiera 对称性与四端 Datagen 静态校验
python3 assets-gen/verify_assets.py

# 代码格式化、零平台导入门禁、资产登记校验、纯 Java 单元测试与 NeoForge 三端打包
./gradlew spotlessApply check build

# Forge 1.19.2 构建与 SRG 重混淆
cd forge-1.19.2 && ./gradlew build reobfJar

# 仓内洁净与四端生产 JAR 字节码/资源/版本边界审计
python3 tools/ci/audit_jars.py
```

## 授权

- 源代码：`LGPL-3.0-only`（见 [LICENSE](LICENSE) 与 [COPYING](COPYING)）
- 原创及基于机电纪元模板改绘的游戏美术：`CC BY-SA 4.0`（见 [LICENSE-ASSETS](LICENSE-ASSETS) 与 [assets/SOURCES.md](assets/SOURCES.md)）
- 项目声明与署名：见 [NOTICE.md](NOTICE.md)
