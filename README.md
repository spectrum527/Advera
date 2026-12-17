<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 冒险纪元 (Advera)</h1>

**简体中文** · [English](README.en.md)

![冒险纪元 (Advera) 项目封面](assets/brand/cover.png)

> `main` 仅维护 4.x，3.9.9 保留在 `Legacy` 分支。4.x 需要同一游戏版本和加载器的机电纪元 4.x。请先备份旧世界，只在副本上迁移。

**冒险纪元（`avera`）** 是 [机电纪元 (Machinera)](https://github.com/spectrum527/Machinera) 的探索与战斗工业扩展模组，属于 **纪元（Era）科技模组生态**。模组围绕魔力流体转化与化工反应搭建了完整的工业线，涵盖流体共振发电等冒险模组与科技模组的联动，支持无损模具复刻与首领重战，并提供刷怪塔友好的高压处决机、武器淬火以及魔力炸弹和附魔超限升级。

全模组唯一必需前置为机电纪元（`mhera` 4.x）。对暮色森林与天境、灾变与冰与火的支持全部采用条件数据包与运行时注册表裁剪，未安装任何冒险模组时，仅凭原版生物和机电纪元即可零报错启动并跑通全部机器与产线。

## 游戏画廊

中文界面截图启用了 Modern UI；点击图片可查看原图。

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/01-machine-wall.png"><img src="docs/gallery/01-machine-wall.png" alt="设备墙" width="260"></a><br>
      设备墙
    </td>
    <td align="center">
      <a href="docs/gallery/zh-cn/01-gui-mana-caster.png"><img src="docs/gallery/zh-cn/01-gui-mana-caster.png" alt="熔铸机（Modern UI）" width="260"></a><br>
      熔铸机（Modern UI）
    </td>
  </tr>
</table>

## 下载与安装

请先安装对应 Minecraft 版本的 [机电纪元](https://github.com/spectrum527/Machinera)（`mhera` 4.x），再将下表对应平台的 `avera` JAR 放入实例的 `mods/` 目录。多人联机需在客户端与服务端同时安装。

[3.9.9 历史版本](https://github.com/spectrum527/Advera/releases/tag/v3.9.9) · [设计规格文档](spec/DESIGN.md) · [数据与接口契约](spec/CONTRACTS.md)

| Minecraft | 加载器 | Java | 发行文件 |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `avera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `avera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `avera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `avera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `avera-neoforge-26.2-4.1.0.jar` |

下列联动模组均为按需可选安装，缺失条目与未实装 WIP 物品会自动静默隐藏。

| 可选模组 | 命名空间 | 联动内容与版本说明 |
| --- | --- | --- |
| 暮色森林 (The Twilight Forest) | `twilightforest` | 五端支持；材料转化与装备法杖复刻，含限次神器模具与 8 大首领重战印记 |
| 天境 (The Aether) | `aether` | 支持 1.19.2、1.20.1 与 1.21.1（26.x 自动静默跳过）；装备饰品复刻、胜利奖章量产与 3 大地牢首领重战印记 |
| 灾变 (L_Ender's Cataclysm) | `cataclysm` | 支持 1.19.2、1.20.1 与 1.21.1（按版本隔离新增物品）；重武器与护手复刻、寻路之眼与祭坛供品合成 |
| 冰与火 (Ice and Fire / CE) | `iceandfire` | 兼容 1.19.2 / 1.20.1 官方版与 1.21.1 社区版；免活龙吐息冶炼三系龙钢、龙鳞制取龙血瓶与龙族装备复刻 |
| [百科纪元 (Wikiera)](https://github.com/spectrum527/Wikiera) | `wikiera` | 内置中英双语图文手册（`assets/avera/era_wiki/`）与 `EraRecipeProvider` 动态配方查询 |
| 辅助与饰品模组 | — | 隔离兼容 JEI、EMI、Jade、WTHIT、The One Probe 与 Curios |

## 核心玩法与机器

### 魔力流体与反应池化工

模组引入四种核心流体，均禁用 `2×2` 无限水生成，配套对应的流体桶以及可 `64` 堆叠的机电纪元通用流体单元。

| 流体 | ID | 获取方式 | 特性与用途 |
| --- | --- | --- | --- |
| 无机魔力流体 | `avera:inorganic_mana` | 转化机处理无机掉落物，或处决台收割无机/混合生物 | 基础无机魔力源液，供发电与化工合成，以及熔铸、组装和淬火 |
| 有机魔力流体 | `avera:organic_mana` | 转化机处理有机掉落物，或处决台收割有机/混合生物 | 基础有机魔力源液，供发电与化工合成，以及熔铸、组装和淬火 |
| 不稳定魔力流体 | `avera:unstable_mana` | 机电纪元化学反应池（无机 `500 mB` + 有机 `500 mB` + 熔岩 `500 mB` → `1,000 mB`） | 落入世界每 `20 tick` 造成 `2.0` 点魔力灼伤；不可用于发电，专供炸药机与魔力升级台 |
| 治愈温泉水 | `avera:healing_hot_spring` | 机电纪元化学反应池（热水 `1,000 mB` + 硫粉 `×2` + 神能晶片粉 `×1` → `1,000 mB`） | 仅治疗玩家与友方/驯服生物，每 `20 tick` 直回 `2.0 HP`、赋予生命恢复 II 并清除中毒与凋零 |

前期可用免电的 **太阳能怪物材料转化机（`avera:solar_mana_converter`）** 在白昼日照下以 `1.0×` 基础产率转化腐肉、骨头与烈焰棒等掉落物。推进到热能阶段后，**热能怪物材料转化机（`avera:thermal_mana_converter`）** 可直接向相邻的机电纪元热发生机抽取热量（上限 `100 HU/t`，单次消耗 `1,200 HU`），最快 `12 tick` 完成一次转化，并按材料档位提供 `T1 1.0×` 至 `T5 2.0×` 的产率加成。输出液槽余量不足时机器会自动暂停，不会吞掉原料或溢出流体。

不稳定魔力流体与治愈温泉水通过机电纪元 `2.2.0` 公开接口 `ChemicalReactionRecipes.registerAddon` 直接注册进化学反应池。其中治愈温泉水所需的 **神能晶片粉（`avera:divine_crystal_dust`）**，在安装天境（The Aether）时可直接将天境的 **神能晶片（`aether:ambrosium_shard`）** 送入机电纪元粉碎机打粉制得（1→2）；未安装天境时也可在熔铸机留空模具槽直接工业合成（单次产出 4 份）。机电纪元的提取机与粉碎机、压缩机与热力离心机也同步扩展了多条怪物材料加工配方，在刷怪产线内就能制取橡胶与碳纤维，也能产出硫粉、二氧化硅粉乃至铱碎片。

安装天境后，将 1 个重力晶矿放入打粉机，得到 1 个**反重力碎片**（`avera:anti_gravity_shard`）。在普通化学反应池中加入这个碎片、1 份神能晶片粉和 1,000 mB 氢氧化钠溶液，8 秒后得到 2 个神炼重力晶块（`aether:enchanted_gravitite`）。

### 双流体共振发电与高压处决

**魔力流体发电机（`avera:mana_fluid_generator`）** 的基础输出上限为 `2,048 FE/t`，内置 `2,000,000 FE` 缓存、双 `16,000 mB` 储液槽与装备充电格，会根据槽内流体自动切换工作模式。

| 运行模式 | 触发条件 | 流体消耗 | 输出功率 | 能量密度 |
| --- | --- | --- | ---: | ---: |
| 无机爆发 | 仅存无机魔力流体 | 无机 `2 mB/t` | `640 FE/t` | `320 FE/mB` |
| 有机续航 | 仅存有机魔力流体 | 有机 `1 mB/t` | `400 FE/t` | `400 FE/mB` |
| 双流共振 | 无机与有机同时有余量 | 无机 `2 mB/t` + 有机 `1 mB/t` | `1,440 FE/t` | `480 FE/mB` |
| 有机混燃 | 安装环保纪元 | 有机魔力 1 mB/t + 天然气 4 mB/t | 800 FE/t | 160 FE/mB |
| 无机混燃 | 安装环保纪元 | 无机魔力 2 mB/t + 天然气 4 mB/t | 1,120 FE/t | 平均约 186.67 FE/mB |

双流共振模式下的输出功率与单位流体发电量均比单独燃烧高出 `38.5%`，适合作为中后期主力电源。

**高压处决台（`avera:high_voltage_executioner`）** 内置 800,000 FE 缓存，基础输入上限为 16,384 FE/t，通电后对正上方 `3×3×2` 区域内的敌对生物周期性释放电击（基础每 `10 tick` 锁定最多 `8` 个目标，每次 `8.0` 点伤害）。处决台豁免玩家与已驯服宠物，同时避开盔甲架及友好生物黑名单，并通过标准伤害流程结算，不会强行绕过巫妖护盾、滑行魔石镐伤限制或灾变首领的伤害上限。界面支持在两种模式间一键切换。

- **掉落物模式**：提供 `0` 至 `3` 级抢夺滑条，单目标每次电击耗电按 `256 / 512 / 1,024 / 2,048 FE` 递增，击杀战利品直接进入内置 `9` 格缓存槽。
- **流体模式**：固定按 `256 FE`/目标/次计费，取消常规掉落物与经验球，仅在击杀瞬间按目标最大生命值一次性非线性结算魔力流体（`20 HP` 产 `216 mB`，单次封顶 `2,500 mB`）。

### 模具压印、工业复刻与首领重战

拿到第一件稀有冒险装备后，可通过 **模具机 → 熔铸机 / 组装机** 产线搭配机电纪元工业零件批量生产，同时解决冒险模组首领无法重战与活龙锻造难以自动化的问题。

| 机器 | ID | 基础储能 | 功能分工 |
| --- | --- | --- | --- |
| 模具机 | `avera:mold_press` | 64,000 FE | 消耗黏土球压印模具，**绝不消耗原物品**，强制剥离附魔与损耗，同时清除重命名及自定义 NBT / Data Components |
| 熔铸机 | `avera:mana_caster` | 512,000 FE | 搭配双魔力流体与工业材料整体铸造盔甲与盾牌，以及大剑、锻锤和饰品，支持无模具合成神能晶片粉与三系龙钢锭 |
| 组装机 | `avera:mana_assembler` | 512,000 FE | 复用机电纪元板材与马达、线圈与电路板，组装分体武器与法杖、特色补给与龙血瓶及各大首领重战媒介 |

普通装备消耗 `4` 个黏土球压出无限耐久模具；不死图腾、附魔金苹果与重锤核心，或是玻璃剑与矿石磁铁、生命碎片与美杜莎头颅等强力一次性神器则消耗 `16` 个黏土球压出限次易碎模具（`fragile_*_mold`，不可修补或附魔耐久，用尽即碎）。针对首领重战，组装机与熔铸机无需模具即可用对应区域战利品合成暮色森林 `8` 大首领重战印记、天境 `3` 大地牢首领重战印记与胜利奖章，以及灾变的寻路之眼和祭坛供品。

### 武器淬火、魔力炸弹与附魔升级

终局阶段围绕高阶电网与不稳定魔力流体提供三台强化装备与战术输出的机器。

- **淬火机（`avera:mana_quencher`）**：消耗双魔力流体与高额电能，按 `0 → 1 → 2 → 3` 逐级为近战武器淬炼两项可共存的专属附魔。**附术（`avera:arcane_strike`）** 在近战命中（含横扫）时附加相当于原伤害 `20% / 50% / 100%` 的独立法术伤害，可穿透护甲并内置重入守卫与无敌帧保护；**衰变（`avera:decay`）** 命中时施加 `4` 秒凋零 `I / II / IV`。两项附魔仅能通过淬火机获得，并与锋利、亡灵杀手等常规伤害附魔兼容。
- **魔力炸药机（`avera:mana_bomb_maker`）**：每消耗 `10 mB` 不稳定魔力流体与 `800 FE` 即可凝结一颗 **不稳定魔力炸弹（`avera:unstable_mana_bomb`）**。投掷落地即爆，在 `4` 格半径内造成穿透护甲的法术伤害，由中心 `30` 点衰减至边缘 `6` 点，**绝不破坏任何方块、不引燃地形**，且豁免已驯服宠物（可误伤投掷者本人）。
- **魔力升级台（`avera:mana_enchantment_upgrader`）**：支持管道通入、手持桶或单元右键直倒、界面槽位三种方式注入不稳定魔力流体。放入已附魔的装备或附魔书后，可在右侧滚动列表中任选词条，消耗不稳定魔力流体、青金石粉与电能逐级突破原版等级上限（默认允许超出原版上限 `+3` 级，全局硬上限 `10` 级；固定屏蔽附术、衰变及精准采集、经验修补等单级无数值增益附魔）。

## 进度

取得一台冒险纪元机器，或用桶、流体单元收集魔力流体或治愈温泉水，即可打开冒险纪元进度页。12 项进度涵盖魔力转化、模具、熔铸和温泉冷却。两种魔力可以分次收集，整条路线不需要额外安装冒险模组。

## 4.x 数据迁移

机电纪元 4.0.0 首次打开 3.2.5 或 3.9.9 的世界副本时会自动备份并迁移。发电机将储能、当前批次的待发电量和功率分别保存为 `fe`、`pending_fe` 和 `pending_max_fe_per_tick`。已有燃料批次保留原模式与流体身份。旧电量和功率各乘 4 一次，热量、流体体积与工作时长保持不变。

自定义配方使用 `fe_per_tick`，分级淬火费用使用 `per_level_fe_costs`。发电机充电与外送共用整机额度，最多 4 片 I/O升级生效。

## 从源码构建

仓库采用根目录统一 Gradle 9.2.1 + ModDevGradle (`moddev` + `legacyforge`) 五端多模块工程，共用 `src/common` 纯 Java 17 领域逻辑、`src/forge/shared` Forge 共享层、`src/neoforge/shared` NeoForge 共享层与 `assets-gen/` 多版本资源生成器。

### 准备编译环境与前置依赖

- **JDK**：Forge 1.19.2 与 Forge 1.20.1 使用 **JDK 17**，公共核心测试与 NeoForge 1.21.1 使用 **JDK 21**，NeoForge 26.1.2 与 26.2 使用 **JDK 25**。
- **Python 3（含 Pillow）**：运行多版本数据包生成、美术与百科对称性校验，以及生产 JAR 字节码审计。
- **机电纪元编译依赖**：将 [Machinera 4.1.0](https://github.com/spectrum527/Machinera) 的五个平台 JAR 放入仓库外层的只读目录 `../.mhera-libs/`（也可通过 `-Pmhera_libs_dir=<路径>` 或环境变量 `AVERA_MHERA_LIBS_DIR` 指定，未找到时会自动回退查找 `../Ecolera/.mhera-libs` 与 `../Transitera/.mhera-deps`）。

```text
../.mhera-libs/
├── mhera-forge-1.19.2-4.1.0.jar
├── mhera-forge-1.20.1-4.1.0.jar
├── mhera-neoforge-1.21.1-4.1.0.jar
├── mhera-neoforge-26.1.2-4.1.0.jar
└── mhera-neoforge-26.2-4.1.0.jar
```

### 构建与校验命令

在仓库根目录执行以下命令（Windows 环境请将 `./gradlew` 替换为 `gradlew.bat`）。

```bash
# 校验纹理像素掩码、GUI 坐标、中英语言表、Wikiera 词条对称性与五端 Datagen 输出
python3 assets-gen/verify_assets.py

# 代码格式化、common 零平台导入门禁、资产登记检查、JUnit 5 单测与五端构建（含 Forge SRG 重混淆）
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# 审计工作区洁净度与五端发行 JAR 的字节码隔离、版本目录边界及元数据契约
python3 tools/ci/audit_jars.py
```

构建完成后，五端生产 JAR 输出在各自模块的 `build/libs/` 目录下。

- Forge 1.19.2：`src/forge/1.19.2/build/libs/avera-forge-1.19.2-4.1.0.jar`
- Forge 1.20.1：`src/forge/1.20.1/build/libs/avera-forge-1.20.1-4.1.0.jar`
- NeoForge 1.21.1：`src/neoforge/1.21.1/build/libs/avera-neoforge-1.21.1-4.1.0.jar`
- NeoForge 26.1.2：`src/neoforge/26.1.2/build/libs/avera-neoforge-26.1.2-4.1.0.jar`
- NeoForge 26.2：`src/neoforge/26.2/build/libs/avera-neoforge-26.2-4.1.0.jar`

## 开源协议与声明

本项目由社区独立开发维护，与各可选联动冒险模组权利方无商业或官方隶属关系，仓库不含任何第三方反编译代码、二进制包或外部闭源素材。

- **源代码**：采用 `LGPL-3.0-only` 授权（见 [LICENSE](LICENSE) 与 [COPYING](COPYING)）。
- **游戏美术资源**：原创纹理与界面素材，以及基于机电纪元 `CC BY-SA 4.0` 模板重绘的素材，均采用 `CC BY-SA 4.0` 授权（见 [LICENSE-ASSETS](LICENSE-ASSETS) 与 [assets/SOURCES.md](assets/SOURCES.md)）。
- **署名与项目声明**：详见 [NOTICE.md](NOTICE.md)。纪元（Era）科技模组生态各仓库（分布于 `spectrum527`、`Alexme9125` 与 `MongolslingoNavy` GitHub 账号下）均由同一作者与维护团队（Alex9125 / Era Ecosystem）统一创作与维护。
