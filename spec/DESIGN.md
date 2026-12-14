# 冒险纪元（Advera / `avera`）模组设计文档

> **文档角色**：`Advera` 仓库的权威产品与工程设计总规格（落盘路径：`spec/DESIGN.md`）。  
> **配套文档**：多 Agent 规范注册表与接口单一事实源见 [`CONTRACTS.md`](./CONTRACTS.md)，AI Agent 开发约束见 [`AGENTS.md`](../AGENTS.md)。

---

## 1. 项目定位与核心设计原则

### 1.1 生态定位
**冒险纪元 / Advera（`avera`）** 是 **纪元（Era）科技模组生态** 面向探索与战斗模组的工业联动扩展模组，硬前置 **机电纪元（`Machinera` / `mhera >= 2.2.0`）**。

本模组的核心命题是**「让工业体系真正参与冒险进程，而非与冒险平行割裂」**：
1. **魔力流体与化工体系**：以 **无机魔力流体（`avera:inorganic_mana`）** 与 **有机魔力流体（`avera:organic_mana`）** 为核心源液，配合 `Machinera v2.2.0` 的 **化学反应池（`mhera:chemical_reaction_pool`）** 进一步合成 **不稳定魔力流体（`avera:unstable_mana`）** 与 **治愈温泉水（`avera:healing_hot_spring`）**，构成采集、发电、疗愈、战术投掷与附魔超限的完整流体闭环。
2. **探索解锁 → 工业量产 → BOSS 重战闭环**：玩家通过探索拿到第一件冒险神器或通关材料后，利用 **模具机 + 熔铸机 / 组装机** 配合机电纪元零件与魔力流体实现工业化复刻；同时针对冒险模组中“BOSS 不可重战、地牢宝箱赌池、龙炉活龙吐息难自动化”等核心痛点，提供防跳阶段的无模具直造重战媒介与工业替代工艺。
3. **高效可控的生物收割**：提供 **高压处决台**，通电对正上方 `3×3×2` 区域敌对生物持续输出电击，支持 **掉落物模式（`0–3` 级耗电抢夺滑条）** 与 **流体模式（按最大生命值非线性产液）** 一键切换，同时严格尊重 BOSS 原生护盾与伤害上限机制。
4. **终局武器淬火、炸药与附魔超限**：通过 EV 级 **淬火机** 为近战武器逐级淬炼 `1 → 2 → 3` 级专属附魔 **附术** 与 **衰变**；通过 **魔力炸药机** 批量凝结不破地形的高额法伤 **不稳定魔力炸弹**；通过 **魔力升级台** 消耗不稳定魔力流体、青金石粉与电能，以交互列表形式将常规多级附魔突破原版上限（禁升附术/衰变）。

### 1.2 工程红线与隔离原则
- **零修改宿主**：严禁修改 `Machinera` 本体源码或将 `mhera` JAR 打入本仓；所有跨模组接入仅依赖 `mhera` 公开 API 与隔离的 `@Mixin(..., remap = false)`。
- **外部冒险模组严禁设为前置（纯可选联动）**：首批深度兼容 **暮色森林（`twilightforest`）**、**天境（`aether`，26.x 预留 `aether_ii` 软接口）**、**灾变（`cataclysm`）**、**冰与火（`iceandfire` 官方版与 CE）**。全仓**严禁**在 `mods.toml` / `neoforge.mods.toml` 中将这四个模组声明为必选前置（`mandatory = true` / `type = "required"`），亦严禁引入其编译期 Maven 依赖；全模组唯一必需模组前置仅为 `mhera`。所有联动采用 **条件数据包 + 运行时注册表存在性静默裁剪**，未安装任何冒险模组时，纯靠原版怪物与 `Machinera` 即可零报错启动并完整体验 100% 核心循环。
- **屏蔽未实装 WIP 内容**：默认将 `twilightforest:cube_of_annihilation`、`twilightforest:harbinger_cube`、`twilightforest:roving_cube`、`twilightforest:adherent`、`iceandfire:dread_queen`、`iceandfire:black_frost` 及其未实装掉落列入黑名单，严禁纳入默认转化表、模具白名单或召唤配方。
- **许可与洁净规范**：代码采用 **`LGPL-3.0-only`**（`LICENSE` + `COPYING` + `NOTICE.md`），原创及基于 `Machinera` 模板改绘的美术采用 **`CC BY-SA 4.0`**（`LICENSE-ASSETS` + `assets/SOURCES.md`）；严禁搬运反编译代码或残留个人本机路径。

---

## 2. 多平台工程架构与目标模组版本矩阵

### 2.1 四端同步构建架构（对齐 `Ecolera` / `Transitera`）
全仓采用「**根目录 NeoForge 三端 + 独立 `forge-1.19.2/`**」结构，避免 `ModDevGradle` 与 `ForgeGradle` 冲突，同时用 `fg.deobf(...)` 无缝反混淆 SRG 打包的 `mhera-forge-1.19.2-2.2.0.jar`：

| 平台子工程 | Loader / 版本 | JDK | 构建插件 | 外部 `mhera` 依赖路径（仓外只读） |
|---|---|---|---|---|
| `:common` + `:test` | 纯 Java 核心 + JUnit 5 | Java 17 | Gradle `9.2.1` | 零依赖（`checkCommonImports` 强制零 MC/Loader/mhera 导入） |
| `:neoforge:1.21.1` | NeoForge `21.1.265` | Java 21 | ModDevGradle `2.0.148` | `../.mhera-libs/mhera-neoforge-1.21.1-2.2.0.jar` |
| `:neoforge:26.1.2` | NeoForge `26.1.2.128` | Java 25 | ModDevGradle `2.0.148` | `../.mhera-libs/mhera-neoforge-26.1.2-2.2.0.jar` |
| `:neoforge:26.2` | NeoForge `26.2.0.95` | Java 25 | ModDevGradle `2.0.148` | `../.mhera-libs/mhera-neoforge-26.2-2.2.0.jar` |
| `forge-1.19.2/` | Forge `43.5.0` | Java 17 | ForgeGradle `6.0.54` + Mixin AP | `../../.mhera-libs/mhera-forge-1.19.2-2.2.0.jar` |

### 2.2 四大冒险模组版本现状与四层兼容守卫

| 目标模组 | 命名空间 | Forge 1.19.2 | NeoForge 1.21.1 | NeoForge 26.1.2 / 26.2 | 关键差异与兼容守卫 |
|---|---|---|---|---|---|
| **暮色森林** | `twilightforest` | 支持 (`4.2.x`) | 支持 (`4.8.x`) | 支持 (`4.9.x` / 26.x) | 8 大 BOSS 原版无重战召唤物；屏蔽 WIP 湮灭立方等 |
| **天境** | `aether` | 支持 (`1.5.1`) | 支持 (`1.5.10`) | **初代无官方版**（26.x 为 `aether_ii`） | 26.x 端自动静默跳过 `aether:*`；预留 `aether_ii` 软扩展点 |
| **灾变** | `cataclysm` | 停更 `1.99.x`（**缺咒魂与斯库拉**） | 官方主力完整版（8 BOSS） | **暂无官方版** | 1.19.2 逐条加 `item_exists` 守卫隔离 `cursium_*` / `scylla` 等；26.x 静默降级 |
| **冰与火** | `iceandfire` | 官方原版 (`2.1.13`) | 社区版 `IceAndFire-CE` (`2.2.x`) | 先行构建/稳定性待观望 | 1.21.1+ NBT 迁 Data Components；CE 部分分支删改蚁人（`myrmex_*` 独立加守卫）；自建 `#avera:iaf_dragon_scales` 兼容标签 |

**四层兼容守卫协议**：
1. **Layer 1（条件配方）**：Forge 1.19.2 用 `forge:mod_loaded` + `forge:item_exists`；NeoForge 1.21.1/26.x 用 `neoforge:conditions`（`neoforge:mod_loaded` + `neoforge:item_exists`）。
2. **Layer 2（运行时注册表裁剪）**：自定义数据包加载器与 `Machinera` Mixin 配方注入器统一经 `RecipeCatalogPruner` 检查 `ModList.isLoaded` 与注册表 `containsKey`，缺失项记 `DEBUG` 静默跳过，零报错刷屏。
3. **Layer 3（实体/组件安全净化）**：模具压印强制剥离附魔、损伤、重命名与自定义 NBT / Data Components（防止复制 `iceandfire:dragon_horn` / `summoning_crystal_*` 携带实体 UUID 导致崩服）。
4. **Layer 4（WIP 黑名单）**：代码层 + `#avera:mold_blacklist` 标签双重屏蔽未实装物品。

```mermaid
flowchart LR
    M["怪物材料 / 生物本体"] --> C1["太阳能转化机<br/>(免电慢速 1.0x)"]
    M --> C2["热能转化机<br/>(HU高速 + T2~T5产率加成)"]
    M --> EX["高压处决台<br/>(3x3x2 掉落物抢夺 / 流体模式)"]
    C1 --> F["无机 & 有机魔力流体<br/>(单元 / 桶 / 管道)"]
    C2 --> F
    EX --> F
    F --> G["魔力流体发电机<br/>(双流体混合共振 360 EU/t)"]
    F --> CRP["mhera 化学反应池<br/>(+熔岩 / 热水+硫粉+神能晶片粉)"]
    CRP --> UF["不稳定魔力流体"]
    CRP --> HS["治愈温泉水<br/>(世界泡池快速回血+清毒/凋零)"]
    UF --> BM["魔力炸药机<br/>(2 EU/t + 10mB → 魔力炸弹)"]
    UF --> EU["魔力升级台<br/>(+青金石粉 → 附魔突破上限)"]
    G -->|EU 电网| H["模具机 → 熔铸机 / 组装机<br/>(白板复刻 + 神能晶片 + BOSS重战)"]
    G -->|EU 电网| EX
    G -->|EU 电网| Q["淬火机<br/>(附术 20/50/100% + 衰变 凋零I/II/IV)"]
    F --> H
    F --> Q
```

---

## 3. 零修改 `Machinera` 的桥接与 Mixin 体系

- **直接复用的公开 API（零 Mixin）**：
  - EU 电网：`WorldPowerPort`、`WorldEnergy.connect/disconnect`、`EuBuffer`、`EnergyGraph.Ports`、`CapabilityFacade.Face`（四端 `CableBlock` 已原生识别 `WorldPowerPort` 自动供电与连线）；
  - **化学反应池官方附属 API（`Machinera v2.2.0` 新增）**：直接调用 `com.machinera.mhera.content.ChemicalReactionRecipes.registerAddon(List<ChemicalReactionRecipe>)` 注册 **不稳定魔力流体** 与 **治愈温泉水** 化学反应配方（同步支持 `data/avera/chemical_reaction/*.json` 数据包覆写与 JEI/EMI 自动展示，**零 Mixin**！）；
  - 交互与自动化：`WrenchTarget`（扳手旋转/无损拆卸）、`MachineAccessTarget`（手持单元/桶直接存取流体，供魔力升级台直接倒入不稳定魔力流体）、`ProcessingUpgrades` & `MachineAutomation`（直接兼容 `mhera` 全套超频/升压/储能/弹出/抽入/流体弹出抽入/红石反转升级）、`IndustrialSounds`。
- **8 个隔离 `@Mixin(..., remap = false)` 桥接点**（精确方法签名详见 `CONTRACTS.md` 第 4 节）：
  1. `WorkshopNodeHeatAccessor`（四端）：`@Invoker("pullHeat")` 跨包向紧贴本机水平非正面三侧铜质导热口（左/右/背）的相邻 `mhera` 五大热发生机拉取 HU，并先通过公开 `BlockStateProperties.FACING` / `HORIZONTAL_FACING` 预检朝向，空载不白烧燃料。
  2. `CableBlockMixin`（NF `gameplay.CableBlock` / Forge `forge.content.CableBlock`）：消除客户端放置线缆首帧连线闪烁。
  3. `CellFamilyMixin`（四端）：将全部 **4 种** 命名单元（`inorganic_mana_cell`、`organic_mana_cell`、`unstable_mana_cell`、`healing_hot_spring_cell`）接入 `CellFamily.UNIVERSAL`，令 `mhera:fluid_cell` 满 1000 mB 自动 `retype` 为可 64 堆叠的命名单元。
  4. `TransportPlatformMixin`（NF 完整版 6 注入点 / Forge 轻量版）：实现 `retype` 跨命名空间解析、满容清冗余组件恢复 64 堆叠、自动挂载流体物品能力。
  5. `CellItemMixin`（仅 Forge 1.19.2）：配合 `AveraNamedCellItem` 补齐 Forge 端 4 种命名单元路径、NBT 清理与跨命名空间 `retype`。
  6. `ProcessingRecipesMixin`（四端）：同时注入 `find(...)` 与 `all(...)`，向 `mhera` 粉碎机/提取机/压缩机动态注入怪物材料与 **神能晶片打粉** 配方，**自动同步至 JEI/EMI**。
  7. `WorkshopRecipesMixin`（四端）：注入 `forType(...)`，向热力离心机等高级机器动态注入怪物材料配方并同步 JEI/EMI。
  8. `WorkshopPlansMixin`（四端）：防止装罐机误吞已盛装 `avera` 任意流体的 `mhera:fluid_cell`。

---

## 4. 核心模块一：魔力流体、化学反应池、转化机与共振发电

### 4.1 四种核心流体（2 种基础源液 + 2 种化学反应池衍生流体）

| 流体 ID | 中文名 / 英文名 | 视觉色系 (ARGB) | 密度 / 粘度 / 温度 / 亮度 | 单元 (堆叠64) 与 桶 (堆叠1) | 世界接触特性 |
|---|---|---|---|---|---|
| `avera:inorganic_mana` | **无机魔力流体** / Inorganic Mana Fluid | 秘银青蓝灵光 (`0xFF58C4E8`) | `1500` / `2000` / `320 K` / 光照 `7` | `inorganic_mana_cell` / `_bucket` | 不可无限水；基础无机魔力媒介 |
| `avera:organic_mana` | **有机魔力流体** / Organic Mana Fluid | 翡翠青绿灵光 (`0xFF38D478`) | `1100` / `1800` / `310 K` / 光照 `7` | `organic_mana_cell` / `_bucket` | 不可无限水；基础有机魔力媒介 |
| `avera:unstable_mana` | **不稳定魔力流体** / Unstable Mana Fluid | 暗紫红电浆灵光 (`0xFFD4388C`) | `1600` / `2200` / `450 K` / 光照 `10` | `unstable_mana_cell` / `_bucket` | **不可无限水**；落入世界每 `20t` 对生物造成 `2.0` 点魔力灼伤（`avera:unstable_mana_burn`）；**不可投入魔力流体发电机燃烧**（专供炸药机与魔力升级台） |
| `avera:healing_hot_spring` | **治愈温泉水** / Healing Hot Spring Water | 暖玉天青蒸汽泉 (`0xFF78E8D8`) | `1020` / `1050` / `315 K` / 光照 `5` | `healing_hot_spring_cell` / `_bucket` | **严格禁止 2×2 无限水**（`canConvertToSource=false`）；**仅治疗玩家与友方/驯服生物（绝不治疗敌对怪物）**：泡入每 `20t` 直接回复 `2.0 HP`（1 心）+ 给予 `40t` 生命恢复 II（`amp=1`）+ 立即清除 **中毒（`POISON`）与凋零（`WITHER`）** 负面状态，伴随温暖蒸汽粒子 |

- 通用标签：NeoForge 为 `#c:{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}`（及 `#c:buckets/*`）；Forge 1.19.2 对应 `#forge:*`。

#### 化学反应池（`mhera:chemical_reaction_pool`）官方 API 合成链与神能晶片
通过 `ChemicalReactionRecipes.registerAddon(...)` 注册以下 2 条化学反应配方（并支持 `data/avera/chemical_reaction/*.json` 覆写）：
1. **不稳定魔力流体 (`avera:chemical_reaction/unstable_mana`)** — 天然联动 `mhera:fluid_tank_expansion_upgrade`（3 流体输入槽）：
   - **流体输入**：`500 mB avera:inorganic_mana` + `500 mB avera:organic_mana` + `500 mB minecraft:lava`
   - **流体输出**：**`1,000 mB avera:unstable_mana`**
   - **参数**：`16 EU/t`，`160 ticks`（总计 `2,560 EU`）
2. **神能晶片粉 → 治愈温泉水 (`avera:chemical_reaction/healing_hot_spring`)**：
   - **天境神能晶片粉碎（`aether` 已安装）**：注入 `mhera:macerator` 粉碎机：`1× aether:ambrosium_shard`（天境神能晶片，本模组不重复注册该物品）→ **`2× avera:divine_crystal_dust`**；
   - **无天境工业直造（零冒险模组依赖）**：`avera:mana_caster` 熔铸机无模具直造：`1× mhera:energy_crystal` + `2× mhera:silicon_dioxide_dust` + `2× mhera:gold_plate` + `500 mB avera:inorganic_mana` + `500 mB avera:organic_mana`（`64 EU/t × 300t = 19,200 EU`）→ **`4× avera:divine_crystal_dust`**；
   - **治愈温泉水**（`mhera:chemical_reaction_pool`，标准 2 槽即可运行）：`1,000 mB mhera:hot_water`（机电纪元热水）+ `2× #c:dusts/sulfur`（`mhera:sulfur_dust`，1.19.2 为 `#forge:dusts/sulfur`）+ `1× avera:divine_crystal_dust` → **`1,000 mB avera:healing_hot_spring`**（`12 EU/t`，`160 ticks`，总计 `1,920 EU`）。

### 4.2 太阳能与热能怪物材料转化机

| 机器 | ID | 能量源 | 加工速度 | 储液槽 | 产率倍率 | 升级槽 |
|---|---|---|---|---|---|---|
| **太阳能怪物材料转化机** | `avera:solar_mana_converter` | 免费日照（复用 `mhera:solar_generator` 判据） | 基础 `200–400 tick`/次 | 无机 `8 B` + 有机 `8 B` | 全档位固定 `1.0×` | 无 |
| **热能怪物材料转化机** | `avera:thermal_mana_converter` | `mhera` HU 热源（通过水平非正面三侧铜质导热口经 `AveraHeatPuller` / `WorkshopNodeHeatAccessor` 吸热，上限 `100 HU/t`，内部 `10,000 HU` 缓冲） | 每次耗 `1,200 HU`（满热 `100 HU/t` 最快 `12t`/次，速度较太阳能提升最高 `~16×`） | 无机 `16 B` + 有机 `16 B` | **T1 `1.0×` / T2 `1.20×` / T3 `1.35×` / T4 `1.60×` / T5 `2.00×`** | 2 格（流体弹出 / 抽入 / 高级抽入 / 红石反转） |

> **防吞物与精度保证**：输出液槽剩余空间不足容纳本次完整产出（单流或双流任一侧不足）时暂停在 `OUTPUT_FULL` 状态，绝不丢弃输入物品或流体。

### 4.3 魔力流体发电机（`avera:mana_fluid_generator`）
- **电压与缓冲**：**HV（Tier 3，512 EU/pkt）**，内部 `500,000 EU` 缓存，无机/有机双液槽各 `16,000 mB`，内置 1 格电动工具/电池充电槽，支持 2 格升级槽（升压/储能/流体抽入/红石反转）。
- **三态运行模式（精确小数账本，零能量丢失）**：

| 运行模式 | 触发条件 | 消耗速率 | 输出功率 | 等效能量密度 | 定位 |
|---|---|---|---|---|---|
| **无机爆发态** (`INORGANIC_BURST`) | 仅有无机魔力流体 | 无机 `2 mB/t` | **`160 EU/t`** | `80 EU/mB` | 高功率峰值拉载 |
| **有机续航态** (`ORGANIC_ENDURANCE`) | 仅有有机魔力流体 | 有机 `1 mB/t` | **`100 EU/t`** | `100 EU/mB` | 高能量密度平稳续航 |
| **双流体混合共振态** (`DUAL_RESONANCE`) | 无机与有机同时有余量 | 无机 `2 mB/t` + 有机 `1 mB/t` | **`360 EU/t`** | **`120 EU/mB`**（功率与总能量较独立燃烧双提升 **`+38.5%`**） | 中后期 MV/HV 主力能源枢纽 |

### 4.4 怪物材料转化总表（原版 + 四大冒险模组精选基准）

> 双产（混合）项标注为 `无机 / 有机`（未拆写时为各半 `50%/50%`）；太阳能产率 = 基础值，热能产率 = 基础值 × 档位倍率（`T1=1.0×, T2=1.20×, T3=1.35×, T4=1.60×, T5=2.00×`）。全表由 `data/avera/avera_data/mana_conversions/*.json` 驱动。

| 来源 | 档位 | 代表物品 ID | 流体归属 | 太阳能基础 (mB) | 热能加成后 (mB) | 版本/分支守卫 |
|---|---:|---|---|---:|---:|---|
| Vanilla | T1 | `rotten_flesh`, `string`, `spider_eye`, `feather`, `leather`, `ink_sac` | 有机 | 50 | 50 | 全版本 |
| Vanilla | T1 | `bone`, `gunpowder` | 双产（各半） | 60 | 60 | 全版本 |
| Vanilla | T1 | `slime_ball`, `glow_ink_sac`, `armadillo_scute`, `honeycomb` | 有机 | 80 | 80 | `armadillo_scute >=1.21` |
| Vanilla | T2 | `blaze_powder`, `magma_cream`, `prismarine_shard`, `prismarine_crystals` | 无机 | 100 | 120 | 全版本 |
| Vanilla | T2 | `ender_pearl`, `phantom_membrane`, `rabbit_foot` | 双产（各半） | 120 | 144 | 全版本 |
| Vanilla | T2 | `blaze_rod`, `breeze_rod` | 无机 | 200 | 240 | `breeze_rod >=1.21` |
| Vanilla | T3 | `ghast_tear`, `nautilus_shell`, `scute` / `turtle_scute` | 有机 | 250 | 338 | 1.19.2 `scute` / 1.21+ `turtle_scute` |
| Vanilla | T3 | `shulker_shell` | 无机 | 280 | 378 | 全版本 |
| Vanilla | T3 | `wither_skeleton_skull`, `echo_shard` | 双产（各半） | 400 | 540 | 全版本 |
| Vanilla | T4 | `heart_of_the_sea`, `totem_of_undying` / `heavy_core` | 双产 / 无机 | 800 / 1,200 | 1,280 / 1,920 | `heavy_core >=1.21` |
| Vanilla | T5 | `dragon_breath` / `nether_star` | 双产（各半） | 400 / 2,000 | 800 / 4,000 | 全版本 |
| Twilight Forest | T1 | `raw_venison`, `raw_meef`, `raven_feather`, `liveroot`, `torchberries` | 有机 | 80 | 80 | `twilightforest` |
| Twilight Forest | T2 | `borer_essence`, `arctic_fur` / `armor_shard`, `ice_bomb` / `steeleaf_ingot`, `carminite` | 有机 / 无机 / 双产 | 160 / 150 / 200 | 192 / 180 / 240 | `twilightforest` |
| Twilight Forest | T3 | `knightmetal_ingot`, `ironwood_ingot` / `naga_scale`, `alpha_yeti_fur`, `hydra_chop` | 无机 / 有机 | 320 / 400 | 432 / 540 | `twilightforest` |
| Twilight Forest | T4 | `fiery_blood` / `fiery_tears`, `fiery_ingot` | 有机 / 无机 | 750 | 1,200 | `twilightforest` |
| Twilight Forest | T5 | `#twilightforest:trophies`（各类 BOSS 奖杯） | 双产（各半） | 1,500 | 3,000 | `twilightforest` |
| The Aether | T1 | `aechor_petal`, `swet_ball`, `blue_berry` / `ambrosium_shard`, `cold_aercloud` | 有机 / 无机 | 70 / 80 | 70 / 80 | `aether` (`1.19.2/1.21.1`) |
| The Aether | T2 | `zanite_gemstone`, `blue_aercloud`, `golden_aercloud` / `white_apple`, `*_gummy_swet` | 无机 / 有机 | 180 | 216 | `aether` |
| The Aether | T3 | `enchanted_gravitite`, `healing_stone` / `victory_medal` | 无机 / 双产 | 420 / 400 | 567 / 540 | `aether` |
| The Aether | T4 | `life_shard` / `bronze/silver/gold_dungeon_key` | 有机 / 无机 | 900 / 800–1,200 | 1,440 / 1,280–1,920 | `aether` |
| The Aether | T5 | `sun_altar` | 无机 | 1,800 | 3,600 | `aether` |
| Cataclysm | T1 | `lionfish`, `amethyst_crab_meat` / `crystallized_coral_fragments` / `koboleton_bone` | 有机 / 无机 / 双产 | 100–150 / 120 / 120 | 100–150 / 120 / 120 | `cataclysm` |
| Cataclysm | T2 | `amethyst_crab_shell` / `burning_ashes` / `lacrima` | 双产 | 240 / 360 / 400 | 288 / 432 / 480 | `lacrima >=1.21.1` |
| Cataclysm | T3 | `black_steel_ingot` / `ancient_metal_ingot` | 无机 | 320 / 400 | 432 / 540 | `black_steel >=1.20.1` |
| Cataclysm | T4 | `monstrous_horn`, `void_core`, `witherite_ingot` | 无机 | 1,200 | 1,920 | `cataclysm` |
| Cataclysm | T5 | `ignitium_ingot` (3:1) / `cursium_ingot` (5:3) / `essence_of_the_storm` (1:1) / `abyssal_egg` (有机) | 双产 / 有机 | 1,600–2,000 | 3,200–4,000 | `cursium >=1.20.1`, `storm >=1.21.1` |
| Ice and Fire | T1 | `dragonbone`, `troll_leather_*`, `troll_tusk`, `deathworm_chitin_*`, `myrmex_*_chitin` / `witherbone`, `ectoplasm`, `stymphalian_bird_feather` | 有机 / 双产 | 100–160 / 140–180 | 100–160 / 140–180 | `myrmex_*` 独立 CE 守卫 |
| Ice and Fire | T2 | `pixie_dust`, `ghost_ingot` / `dread_shard` / `siren_tear`, `cockatrice_eye` | 双产 / 无机 / 有机 | 400–480 / 320 / 320–400 | 480–576 / 384 / 384–480 | `iceandfire` |
| Ice and Fire | T3 | `#avera:iaf_dragon_scales`, `#avera:iaf_sea_serpent_scales` / 三系龙血（返还空瓶） | 有机 | 240 / 600 | 324 / 810 | `iceandfire` |
| Ice and Fire | T4 | `cyclops_eye`, `hydra_heart` | 有机 | 1,000 / 1,200 | 1,600 / 1,920 | `iceandfire` |
| Ice and Fire | T5 | 三系龙心 (`*_dragon_heart`) / 三系龙钢锭 (`dragonsteel_*_ingot`, 3:2) | 有机 / 双产 | 1,600 / 2,000 | 3,200 / 4,000 | `iceandfire` |

### 4.5 注入 `Machinera` 原有机器的怪物材料工业配方（零冲突审计通过）

以下配方经 `ProcessingRecipesMixin` / `WorkshopRecipesMixin` 动态注入，已逐行核实避开 `mhera` 原生表（`blaze_rod`、`bone`、`ender_pearl`、`spider_eye`、`gunpowder`、`wool`），全部产物 ID 已在 `Machinera v2.2.0` 实测存在：

| `mhera` 目标机器 | 代表注入配方（输入 → 精确输出） | 工业循环意义 |
|---|---|---|
| **提取机 (`extractor`)** | `minecraft:slime_ball ×1` → `mhera:rubber ×2`；`rotten_flesh ×4` → `leather ×1`；`phantom_membrane ×1` → `mhera:carbon_fibre ×2`；`ghast_tear ×1` → `mhera:small_lithium_dust ×4`；`breeze_rod ×1` → `wind_charge ×6`；`twilightforest:borer_essence ×1` → `mhera:resin ×2`；`naga_scale ×1` → `mhera:carbon_mesh ×1`；`aether:swet_ball ×1` → `mhera:rubber ×2`；`aechor_petal ×1` → `mhera:organic_toxic_powder ×2`；`cataclysm:burning_ashes ×1` → `mhera:sulfur_dust ×2`；`iceandfire:pixie_dust ×1` → `mhera:energium_dust ×2`；`myrmex_*_resin ×1` → `mhera:rubber ×3` | 打通橡胶、碳纤维、树脂、能量粉、硫磺与锂粉的冒险替代获取路径 |
| **粉碎机 (`macerator`)** | `aether:ambrosium_shard ×1` → `avera:divine_crystal_dust ×2`；`shulker_shell ×1` → `mhera:obsidian_dust ×2`；`prismarine_shard ×2` → `mhera:lapis_dust ×1`；`echo_shard ×1` → `mhera:ender_pearl_dust ×2`；`nautilus_shell ×1` → `mhera:clay_dust ×2`；`twilightforest:raw_ironwood ×1` → `mhera:iron_dust ×2`；`aether:zanite_gemstone ×1` → `mhera:lapis_dust ×1`；`cataclysm:crystallized_coral_fragments ×1` → `mhera:silicon_dioxide_dust ×2`；`ancient_metal_ingot ×1` → `mhera:bronze_dust ×2`；`iceandfire:dragonbone ×1` → `bone_meal ×6`；`witherbone ×1` → `mhera:coal_dust ×2` | 制取神能晶片粉（供治愈温泉水），并消化刷怪塔副产反哺黏土粉、青金石粉、二氧化硅粉与金属粉 |
| **压缩机 (`compressor`)** | `rotten_flesh ×8` → `mhera:plant_ball ×1`；`shulker_shell ×4` → `mhera:obsidian_plate ×1`；`twilightforest:arctic_fur ×4` → `mhera:carbon_plate ×1`；`aether:cold_aercloud ×4` → `mhera:cf_powder ×2`；`iceandfire:stymphalian_bird_feather ×4` → `mhera:bronze_plate ×1`；`troll_leather_* ×4` → `mhera:carbon_mesh ×1`；`cataclysm:amethyst_crab_meat ×4` → `mhera:bio_chaff ×1` | 废旧毛皮/羽毛/肉类升级为金属板、碳板、建筑泡沫与生物糠 |
| **热力离心机 (`centrifuge`)** | `magma_cream ×4` (`1000 HU`) → `blaze_powder ×2 + mhera:sulfur_dust ×2 + mhera:rubber ×2`；`wither_skeleton_skull ×1` (`2000 HU`) → `mhera:coal_dust ×4 + small_obsidian_dust ×4 + small_sulfur_dust ×4`；`nether_star ×1` (`4000 HU`) → `mhera:iridium_shard ×4 + energium_dust ×4 + diamond_dust ×2`；`twilightforest:carminite ×4` (`1500 HU`) → `redstone ×4 + sulfur_dust ×2 + small_gold_dust ×3`；`aether:enchanted_gravitite ×1` (`3000 HU`) → `silver_dust ×2 + energium_dust ×2 + small_lithium_dust ×3`；`iceandfire:dragonscales_* ×4` (`2000 HU`) → `bio_chaff ×2 + small_diamond_dust ×1 + ashes ×1`；`dread_shard ×2` (`2000 HU`) → `silver_dust ×1 + small_lead_dust ×1 + lapis_dust ×1` | 冒险高阶战利品高温精馏，为冒险流玩家提供非 UU 线的铱碎片与稀有金属粉来源 |

---

## 5. 核心模块二：模具机 + 熔铸机 + 组装机量产与 BOSS 重战体系

### 5.1 三机分工与防失衡核心规则

| 机器 | ID | 电压 / 耗电 / 缓存 | 核心规则 |
|---|---|---|---|
| **模具机** | `avera:mold_press` | **LV (32)** · `16 EU/t` (`200t`) · `16k EU` · 4 升级槽 | 输入黏土球 + 原物品 → 压印模具。**绝不消耗原物品**；强制剥离原物品一切附魔、耐久损毁、重命名与自定义 NBT/Data Components，仅记录纯净白板注册表 ID；普通物品消耗 `minecraft:clay_ball ×4` 产出无限复用模具（`casting_mold`/`assembly_mold`），极稀有一次性神器消耗 `minecraft:clay_ball ×16` 产出限次易碎模具（`fragile_casting_mold`/`fragile_assembly_mold`，不可修补/不可附耐久，归零碎裂）。 |
| **熔铸机** | `avera:mana_caster` | **MV (128)** · `64–128 EU/t` · `128k EU` · 4 升级槽 · 双 `16 B` 液槽 | 负责**整体铸造**（全套盔甲、盾牌、金属/晶体大剑与锻锤、饰品护符、奖章、钥匙、以及无模具工业龙钢冶炼）：1 模具槽 + 3 材料槽 + 双魔力流体槽。 |
| **组装机** | `avera:mana_assembler` | **MV (128)** · `64–128 EU/t` · `128k EU` · 4 升级槽 · 双 `16 B` 液槽 | 负责**分体武器、羽扇、磁铁、法杖、机械肩炮、特色食物药水及 BOSS 重战核心**：1 可选模具槽 + 4 材料槽 + 双魔力流体槽。**100% 复用 `Machinera` 既有工业零件**（板/壳/轴/线圈/马达/电路板/能量水晶等），零冗余中间零件！ |

### 5.2 四大产线梯度与代表性全量目录

#### A. 无限模具 → 熔铸机（整体铸造：先获取 1 件压模 → 工业量产）
- **原版**：钻石/下界合金盔甲、海龟壳、狼铠 (`>=1.21`)、下界合金升级锻造模板。
- **暮色森林**：娜迦护甲、铁木/钢叶/骑士金属/炽热/极地/雪人盔甲、骑士盾、幽灵头胸甲、生命护符 I、保留护符 I。
- **天境**：紫晶/重力/海神/凤凰/黑曜石/女武神全套（含手套）、哨兵靴、排斥护盾、再生石、铁气泡、隐身斗篷、黄金羽毛、女武神披风、各类戒指与吊坠。
- **灾变**：焰魔套与焚烧炉 (`the_incinerator`)、诅咒套与灵魂粉碎者/湮灭者 (`>=1.20.1`)、地狱/虚空锻锤、巨兽头盔、潮汐之爪、骨蜥套、风暴锚矛 `ceraunus` (`>=1.21.1`)。
- **冰与火**：三系龙钢盔甲与武器/工具、12 色龙鳞套、7 色潮汐海蟒套、龙骨与附血龙骨剑、幽灵剑 (`ghost_sword`)、潮汐三叉戟、死亡蠕虫甲、蚁人甲（`[CE-Myrmex可选]`）。

#### B. 无限模具 → 组装机（分体武器与精密道具，100% 复用 `mhera` 零件）
- **原版**：三叉戟、鞘翅、重锤 (`>=1.21`)。
- **暮色森林**：铁木/钢叶/骑士/炽热工具武器、牛头人战斧、迷宫破坏者、巨人镐与巨剑、寒冰剑、链球 (`block_and_chain`)、四把特色弓（三发/追踪/寒冰/末影）、四大巫妖法杖、余烬之灯。
- **天境**：女武神全套工具与**女武神长矛 (`valkyrie_lance`)**、六把元素/特色名剑（烈焰/雷霆/圣剑/吸血/屠猪/拐杖糖）、Kingbdogz 之锤、凤凰弓与吹箭筒、云之法杖/自然法杖、雷霆飞刀（每次 4 把）。
- **灾变**：凋灵/虚空突击肩炮、激光加特林、碎肉电锯、守护/炎壁/漩涡护手、雷枪 `astrape` (`>=1.21.1`)、沙漠之怒弓 (`>=1.20.1`)、机械融合砧。
- **冰与火**：死亡蠕虫护手、精灵法杖、塞壬长笛、巫妖法杖、龙骨弓、空龙号角 (`dragon_horn`，剥离实体组件)、未绑定召唤水晶 (`summoning_crystal_*`)、眼罩、耳塞。

#### C. 限次易碎神器模具（`fragile_*_mold` — 防极稀有一次性道具破坏探索闭环）

| 目标神器 ID | 适用机器 | 模具次数 | 单次工业与魔力成本 | 限次理由 |
|---|---|---:|---|---|
| `minecraft:totem_of_undying` | 熔铸机 | **4 次** | `mhera:gold_plate ×4 + emerald_dust ×4 + advanced_circuit ×1`；双流体各 `2,500 mB` | 防低成本无限免死图腾 |
| `minecraft:enchanted_golden_apple` | 熔铸机 | **3 次** | `mhera:dense_gold_plate ×2 + iridium_shard ×2 + apple ×1`；有机 `4,000` + 无机 `2,000 mB` | 保持附魔金苹果稀缺度 |
| `minecraft:heavy_core` (`>=1.21`) | 熔铸机 | **3 次** | `mhera:dense_steel_plate ×4 + dense_obsidian_plate ×2 + iridium_shard ×3`；无机 `4,000 mB` | 试炼密室核心战利品 |
| `twilightforest:glass_sword` | 组装机 | **6 次** | `mhera:silicon_dioxide_dust ×6 + industrial_diamond ×2 + steel_shaft ×1`；无机 `2,400` + 有机 `1,200 mB` | 40 伤 1 耐久爆发神器，提供可控战术储备 |
| `twilightforest:ore_magnet` | 组装机 | **5 次** | `mhera:coil ×4 + power_unit ×1 + advanced_circuit ×1 + steel_casing ×2`；无机 `2,800 mB` | 13 耐久吸矿脉神器，避免彻底替代采矿 |
| `twilightforest:peacock_feather_fan` | 组装机 | **5 次** | `mhera:carbon_plate ×2 + electric_motor ×1 + gold_casing ×2`；有机 `1,800` + 无机 `1,200 mB` | 宝箱限定风压探索神器 |
| `twilightforest:crumble_horn` | 组装机 | **4 次** | `mhera:bronze_casing ×3 + frequency_transmitter ×1 + coil ×2`；有机 `2,000` + 无机 `1,500 mB` | 问路公羊唯一任务奖励 |
| `twilightforest:moonworm_queen` | 组装机 | **6 次** | `mhera:small_power_unit ×1 + rubber ×4 + glowstone_dust ×4`；有机 `2,200 mB` | 无限远程照明神器 |
| `twilightforest:charm_of_life_2` / `charm_of_keeping_3` | 熔铸机 | **4 次** | `mhera:dense_gold_plate ×1 + energy_crystal ×1 + advanced_circuit ×1`；双流体各 `3,000 mB` | 顶级保命/保物品栏护符 |
| `aether:life_shard` | 熔铸机 | **5 次** | `mhera:iridium_shard ×2 + lapis_plate ×4 + energy_crystal ×1`；有机 `4,500` + 无机 `1,500 mB` | 永久加血上限消耗品（单人上限 10 颗） |
| `iceandfire:gorgon_head` | 组装机 | **3 次** | `mhera:iridium ×1 + advanced_circuit ×2 + dense_obsidian_plate ×2`；无机 `4,000` + 有机 `6,000 mB` | 一次性必杀石化（含巨龙），高门槛防清图 |
| `iceandfire:hydra_heart` / `cyclops_eye` | 熔铸机 | **4 次** | `lapotron_crystal`/`energy_crystal` + `alloy`/`steel_plate`；有机 `6,000 / 4,000 mB` | 强力被动饰品限次扩繁 |
| `iceandfire:dragonegg_*` *(默认配置关闭)* | 熔铸机 | **2 次** | `mhera:iridium ×2 + lapotron_crystal ×2 + heat_conductor ×4`；无机 `4,000` + 有机 `8,000 mB` | 配置项 `enableDragonEggReplication=false` 默认关闭，防多人服泛滥 |

#### D. 无模具直接工业合成（直击 BOSS 重战、卡点与龙钢自动化痛点）
- **暮色森林 8 大 BOSS 重战印记（`avera:tf_*_seal`，组装机无模具）**：娜迦 (`tf_naga_seal`)、巫妖 (`tf_lich_seal`)、米诺菇 (`tf_minoshroom_seal`)、九头蛇 (`tf_hydra_seal`)、幻影骑士 (`tf_knight_phantom_seal`)、暮初恶魂 (`tf_ur_ghast_seal`)、雪怪首领 (`tf_alpha_yeti_seal`)、冰雪女王 (`tf_snow_queen_seal`)——均强制要求对应前置区域战利品（如娜迦鳞片/炽热血液/雪怪毛皮）防跳阶段，右键开阔地/原遗迹召唤新 BOSS 重战。
- **天境卡点与 3 大地牢 BOSS 重战（熔铸机/组装机无模具）**：
  - `aether:victory_medal`（胜利奖章工业铸币，彻底解决白银地牢女武神数量不足卡点）；
  - `avera:aether_slider_seal`、`avera:aether_valkyrie_queen_seal`、`avera:aether_sun_spirit_seal`（三大地牢 BOSS 原地重战印记）及可配置开关的三色地牢钥匙重铸。
- **灾变 8 种寻路之眼 + 4 类祭坛重战核心（组装机无模具）**：`flame_eye`、`mech_eye`（先驱者重刷刚需）、`monstrous_eye`、`void_eye`、`abyss_eye`、`desert_eye`、`cursed_eye` (`>=1.20.1`)、`storm_eye` (`>=1.21.1`)，以及 `burning_ashes`（重刷焰魔）、`abyssal_sacrifice`（重刷利维坦）、`necklace_of_the_desert`（唤醒远古遗魂）、`strange_key` (`>=1.20.1`，开启冰霜监狱封印门)。
- **冰与火龙钢工业冶炼 & 龙血瓶自动化（无模具）**：
  - `avera:mana_caster`：`mhera:steel_ingot ×1 + 对应系龙血 ×1（返还空瓶）+ 导热/青金石板/线圈 + 无机 800 + 有机 600 mB` → 直接铸造三系龙钢锭（解决必须活捉成年巨龙关在龙炉吐息的自动化痛点！）；
  - `avera:mana_assembler`：`glass_bottle ×1 + 对应系龙鳞 ×2 + 催化物 + 有机 800 mB` → 三系龙血瓶（解决死龙手动空瓶采血不可自动化痛点）。
- **特色冒险食物、药水与补给（组装机无模具）**：原版金胡萝卜/金苹果/附魔之瓶/试炼钥匙 (`>=1.21`)；暮色牛头人炖菜/九头蛇肉排/实验体 115/转化粉；天境白苹果/附魔蓝莓/蓝金软糖/治愈石/天根解毒桶；灾变圣佑紫水晶蟹肉（打利维坦刚需）；冰与火仙馔 (`ambrosia`) / 龙粮 / 病态龙粮 / 三系龙炖菜。

---

## 6. 核心模块三：高压处决台（`avera:high_voltage_executioner`）

### 6.1 电气参数、范围与双模式规则
- **电气规格**：**HV（Tier 3，512 EU/pkt）**，内部 `200,000 EU` 缓存，无机/有机双液槽各 `16,000 mB`，9 格内置战利品缓存槽，4 格升级槽（超频/升压/储能/弹出/流体弹出/红石反转）。
- **作用区域与安全过滤**：
  - 区域：方块正上方 **`3×3×2`** 空间（`AABB(x-1, y+1, z-1, x+2, y+3, z+2)`）。
  - 严格豁免：`Player`、已驯服 `TamableAnimal`、`OwnableEntity`（覆盖冰与火驯服龙/骏鹰/羽蛇/海马等）、`ArmorStand`、数据包黑名单 `#avera:executioner_blacklist`（默认含村民、流浪商人、悦灵、`twilightforest:quest_ram`、`twilightforest:loyal_zombie`、`aether:whirlwind`）。
- **伤害脉冲与 BOSS 防逃课边界**：
  - 默认每 `10 tick` 脉冲 1 次（受超频按 `max(2, round(10 * 0.7^n))` 加速），单次最多锁定 8 目标，基础伤害 `8.0`（即 16 DPS/目标，自然落在 Cataclysm BOSS 单次伤限 `20–22` 与 DPS 限幅内）。
  - 通过标准 `FakePlayer` + `entity.hurt(source, damage)` 执行，**绝不强行绕过**巫妖护盾、冰雪女王底部盾、天境滑行魔石仅吃镐伤、烈阳巨灵冰球机制、原版嘎枝绑定心脏等原版无敌机制。
- **模式 A：掉落物模式（`LOOT_DROP`）**：
  - GUI 提供 **`0 ~ 3` 级抢夺滑条**（$L \in \{0, 1, 2, 3\}$），单次脉冲每目标耗电按倍增阶梯递增：
    $$E_{\text{strike}}(L) = 64 \times 2^L \in \{64,\ 128,\ 256,\ 512\}\ \text{EU/目标/跳}$$
  - 击杀后按对应抢夺等级触发原版/模组战利品表，掉落物直接收入机器 9 格输出槽（兼容 `mhera:ejector_upgrade`）。
- **模式 B：流体模式（`FLUID_HARVEST`）**：
  - 强制按基础功耗 $L = 0$（`64 EU/目标/跳`）收费，**不收额外流体转化电费**；击杀后取消掉落物、经验球与冰与火龙尸二次右键采血态（防重复套利）。
  - **防吸血/防暴利非线性产液公式**（仅在击杀瞬间按目标 `maxHealth` 结算一次，绝不按累计伤害结算！）：
    $$V_{\text{total}}(\text{mB}) = \min\Big(2500,\ \max\big(40,\ \text{round}(25 \times \min(\text{maxHealth},\ 600)^{0.72})\big)\Big)$$
  - 典型产率：普通怪 `20 HP` → `216 mB`（约 5 只 1 桶）；精英 `40–50 HP` → `356–418 mB`；迷你 BOSS `100–150 HP` → `689–922 mB`；主流 BOSS `200–300 HP` → `1,134–1,519 mB`；终局 `500 HP` → `2,195 mB`；`600+ HP` 封顶 `2,500 mB`。
  - *铁傀儡防刷选项*：配置项 `playerCreatedIronGolemMultiplier`（默认 `0.5`）防止原版铁机无脑刷爆无机流体。

### 6.2 生物三分类准则（全数据包 Tag/JSON 驱动可覆写）

| 分类 | 实体标签 | 流体产出比例 | 覆盖代表生物（原版 + 四大模组） |
|---|---|---|---|
| **纯有机** | `#avera:organic_mobs` | `100%` 有机魔力流体 | 原版动植物/苦力怕/蜘蛛/猪灵/灾厄村民/史莱姆/守卫者/监守者/末影龙；暮色森林野兽/地精/米诺陶/娜迦/米诺菇/雪怪首领/九头蛇；天境空岛兽/毒花/毒鸡蛇/史莱姆；灾变深渊行者/利维坦/巨螯守卫；冰与火三系巨龙/海蟒/九头蛇/独眼巨人/美杜莎/巨魔/蠕虫/蚁人/鸡蛇/塞壬 |
| **纯无机** | `#avera:inorganic_mobs` | `100%` 无机魔力流体 | 原版铁傀儡/雪傀儡/烈焰人/岩浆怪/潜影贝/旋风人(`>=1.21`)/嘎枝(`>=1.21.4`)；暮色砷铅铁傀儡/冰晶核心/雪守卫；天境哨兵/风灵/火灵/滑行魔石/烈阳巨灵；灾变下界合金巨兽/先驱者/末影守卫/末影傀儡/潜行者/看守者/珊瑚傀儡 |
| **混合** | `#avera:hybrid_mobs` | `50%` 无机 + `50%` 有机（可在 JSON 自定义权重） | **亡灵系**（僵尸/骷髅/沼骸/凋灵骷髅/幻翼/凋灵/骷髅德鲁伊/巫妖/幻影骑士/远古遗魂/咒魂/尸鬼/鬼魂/恐惧军团）+ **魔法/异界/共生混合体**（末影人/恶魂/恼鬼/魔书/暮初恶魂/冰雪女王/宝箱怪/女武神与武神女王/焰魔与燃魂/斯库拉/珊瑚巨像/紫水晶蟹/铜羽怪鸟/精灵） |

---

## 7. 核心模块四：淬火机与专属附魔（「附术」与「衰变」）

### 7.1 淬火机（`avera:mana_quencher`）参数与逐级曲线
- **电气与槽位**：**EV（Tier 4，2048 EU/pkt）**，内部 `1,000,000 EU` 缓存，无机/有机双液槽各 `16,000 mB`，1 武器槽 + GUI **「附术 / 衰变」二选一目标切换按钮**，4 格升级槽（超频/升压/储能/流体抽入/弹出/抽入）。
- **逐级淬火成本（仅允许 `0 → 1 → 2 → 3` 逐级强化）**：

| 阶段 | 基础耗时 | 功率 | 单次总耗电 | 无机魔力流体 | 有机魔力流体 | 附术效果 (`avera:arcane_strike`) | 衰变效果 (`avera:decay`) |
|---|---:|---:|---:|---:|---:|---|---|
| `0 → Lv.1` | `200t` (10s) | `256 EU/t` | `51,200 EU` | `2,000 mB` | `2,000 mB` | 每次攻击（含横扫）附带原伤 **`+20%`** 独立法术伤 | 每次攻击（含横扫）附带 `4s`（`80t`）**凋零 I** (`amp=0`) |
| `1 → Lv.2` | `400t` (20s) | `512 EU/t` | `204,800 EU` | `4,000 mB` | `4,000 mB` | 每次攻击（含横扫）附带原伤 **`+50%`** 独立法术伤 | 每次攻击（含横扫）附带 `4s`（`80t`）**凋零 II** (`amp=1`) |
| `2 → Lv.3` | `600t` (30s) | `1,024 EU/t` | `614,400 EU` | `8,000 mB` | `8,000 mB` | 每次攻击（含横扫）附带原伤 **`+100%`** 独立法术伤 | 每次攻击（含横扫）附带 `4s`（`80t`）**凋零 IV** (`amp=3`) |

### 7.2 双专属附魔关键行为规范
1. **唯一获取与共存**：禁止出现在附魔台、村民交易、战利品箱与附魔书常规池；**「附术」与「衰变」可共存于同一把武器**，且与原版锋利、亡灵杀手、节肢杀手、横扫之刃、致密等伤害附魔完全兼容。
2. **四端跨版本武器标签（`#avera:enchantable/quench_weapon`）**：包含 `#minecraft:swords`、`#minecraft:axes`、`minecraft:trident`、`minecraft:mace`（`>=1.21`）、`#minecraft:spears`（`>=26.x`），并以 `required: false` 吸纳暮色/天境（含 `valkyrie_lance`、`hammer_of_kingbdogz`）/灾变（焚烧炉、灵魂粉碎者、锻锤、雷枪、锚矛、护手、电锯）/冰与火（龙骨/龙钢剑斧、幽灵剑、潮汐三叉戟）近战武器。
3. **「附术」无敌帧防护与防递归**：在近战受击钩子（涵盖主攻击与原版/模组横扫伤害）使用 `RecursionGuard`（`ThreadLocal<Boolean>`）严防递归自触发；记录目标原 `invulnerableTime` 后临时归零，再以自定义法术伤害类型 `avera:arcane_strike`（含 `#minecraft:bypasses_armor` 但遵守 BOSS 伤限监听）施加 `originalDamage × {0.20, 0.50, 1.00}`，结算完毕立刻恢复原 `invulnerableTime`。
4. **「衰变」精准等级映射**：持续时间恒定 `80 ticks`（4 秒），等级 1/2/3 分别对应 MC `MobEffects.WITHER` 的 amplifier **`0 / 1 / 3`**（I / II / IV 级，刻意跳过 III 级以凸显满级质变），横扫目标同步触发。

---

## 8. 核心模块五：魔力炸药机与魔力升级台（不稳定魔力流体专享产线）

### 8.1 魔力炸药机（`avera:mana_bomb_maker`）与不稳定魔力炸弹（`avera:unstable_mana_bomb`）
- **机器电气规格**：**LV（Tier 1，32 EU/pkt）**，内部 `16,000 EU` 缓存，单 `8,000 mB` 不稳定魔力流体输入槽，1 成品输出槽，4 格升级槽（超频/升压/储能/弹出/流体抽入/红石反转）。
- **成型参数**：免弹体外壳直出，每颗消耗 **`10 mB avera:unstable_mana`** + **`2 EU/t × 100 ticks = 200 EU`**（5 秒/颗，支持超频芯片加速）→ **`1× avera:unstable_mana_bomb`**。
- **不稳定魔力炸弹战斗规格**：
  - 堆叠上限 **`16`**，投掷后附带 **`15 ticks` (0.75s)** 物品冷却（防连点瞬秒）。
  - 碰撞方块或实体后立即引爆：**绝对不破坏任何方块、不产生火焰**（仅播放暗紫红魔力冲击波粒子与法爆音效）。
  - 爆炸半径 **`4.0` 格**，伤害类型 **`avera:unstable_mana_explosion`**（带 `#minecraft:bypasses_armor` 法术伤害，遵守 BOSS 原生伤害上限/护盾事件监听）。
  - 中心 **`30.0`** 点伤害按距离平滑衰减至边缘 `6.0` 点（$d$ 为目标到爆心距离）：
    $$D(d) = \max\Big(6.0,\ 30.0 \times \big(1 - 0.8 \times \frac{\min(d, 4.0)}{4.0}\big)\Big)$$
  - 目标过滤：**豁免已驯服宠物（`TamableAnimal.isTame()` / `OwnableEntity`）与盔甲架**，但**可误伤投掷者本人**（高危炸药实战距离约束）。

### 8.2 魔力升级台（`avera:mana_enchantment_upgrader`）— 附魔突破上限
- **外观与交互**：采用类似附魔台的矮基座工业造型（高度 `0.75` 格，`VoxelShape(0,0,0,16,12,16)`，顶面嵌暗紫红魔力导流环与悬浮全息符文）。支持**三轨供液**：侧面流体管道自动通入、手持桶/单元右键直接倒入（`MachineAccessTarget`）、GUI 内置流体容器槽手动倒入。
- **电气与槽位**：**HV（Tier 3，512 EU/pkt）**，内部 `500,000 EU` 缓存，单 `16,000 mB` 不稳定魔力流体槽，1 目标物品槽（**同时支持已附魔的装备/工具/武器及附魔书**），1 青金石粉槽（接受 `mhera:lapis_dust` / `#c:dusts/lapis` / `#forge:dusts/lapis`），2 格升级槽（超频/升压/储能/流体抽入）。
- **GUI 交互流程**：放入含附魔的物品或附魔书后，右侧以**可滚动附魔列表**呈现该物品当前全部附魔（逐行显示附魔名、当前级 → 下一级及所需流体/青金石粉/EU）；不可升级项自动灰显并显示原因；玩家点击选中某条附魔并按「开始升级」按钮，消耗对应流体、青金石粉与电能完成单级提升。
- **突破上限、禁升过滤与指数成本曲线**：
  - **绝对禁升**：`#avera:upgrade_forbidden_enchantments` 强制包含 **`avera:arcane_strike`（附术）** 与 **`avera:decay`（衰变）**；同时默认屏蔽一切原版单级无数值增益附魔（`vanillaMaxLevel <= 1`，如精准采集、经验修补、无限、火矢、水下速掘、多重射击、绑定/消失诅咒）。
  - **可配置软上限**：默认允许突破至 `min(globalHardCap, vanillaMaxLevel + maxOvercapLevels)`（默认 `maxOvercapLevels = 3`、`globalHardCap = 10`；例如锋利 V → VIII、耐久 III → VI、保护 IV → VII）。
  - **成本公式**（设升级后目标等级 `next = cur + 1`，超限阶数 $k = \max(0,\ \text{next} - \text{vanillaMax})$）：

| 升级阶段 | 不稳定魔力流体 | 青金石粉 (`mhera:lapis_dust`) | 电能功率 & 耗时 | 单次总耗电 |
|---|---:|---:|---|---:|
| 原版上限内补升 ($k = 0$) | `500 mB` | `4` | `128 EU/t × 250t` | `32,000 EU` |
| 超限 `+1` 级 ($k = 1$) | `1,000 mB` | `4` | `256 EU/t × 250t` | `64,000 EU` |
| 超限 `+2` 级 ($k = 2$) | `2,000 mB` | `8` | `256 EU/t × 500t` | `128,000 EU` |
| 超限 `+3` 级 ($k = 3$) | `4,000 mB` | `16` | `256 EU/t × 1,000t` | `256,000 EU` |
| 更高配置超限 ($k \ge 1$) | $1000 \times 2^{k-1}\ \text{mB}$ | $4 \times 2^{k-1}$ | `256 EU/t` × $250 \times 2^{k-1}\text{t}$ | $64000 \times 2^{k-1}\ \text{EU}$ |

---

## 9. 10 台机器工作台合成配方、原创美术与 Wikiera 接入

### 9.1 10 台机器合成配方（全部引用的 `mhera:*` ID 均已实测核验存在）

| 机器 | 3×3 工作台配方图例（所有 `mhera:*` 已验证存在） |
|---|---|
| `avera:solar_mana_converter` | `[玻璃, mhera:solar_generator, 玻璃]` / `[mhera:tin_plate, mhera:machine, mhera:tin_plate]` / `[mhera:circuit, mhera:tank, mhera:circuit]` |
| `avera:thermal_mana_converter` | `[mhera:heat_conductor, mhera:copper_boiler, mhera:heat_conductor]` / `[mhera:bronze_plate, mhera:machine, mhera:bronze_plate]` / `[mhera:circuit, mhera:bronze_tank, mhera:circuit]` |
| `avera:mana_fluid_generator` | `[mhera:alloy, mhera:semifluid_generator, mhera:alloy]` / `[mhera:iron_tank, mhera:advanced_machine, mhera:iron_tank]` / `[mhera:advanced_circuit, mhera:energy_crystal, mhera:advanced_circuit]` |
| `avera:mold_press` | `[mhera:steel_plate, mhera:compressor, mhera:steel_plate]` / `[mhera:steel_shaft, mhera:machine, mhera:steel_shaft]` / `[mhera:steel_plate, mhera:circuit, mhera:steel_plate]` |
| `avera:mana_caster` | `[mhera:alloy, mhera:induction_furnace, mhera:alloy]` / `[mhera:steel_tank, mhera:advanced_machine, mhera:steel_tank]` / `[mhera:advanced_circuit, mhera:heat_conductor, mhera:advanced_circuit]` |
| `avera:mana_assembler` | `[mhera:carbon_plate, mhera:metal_former, mhera:carbon_plate]` / `[mhera:electric_motor, mhera:advanced_machine, mhera:electric_motor]` / `[mhera:advanced_circuit, mhera:steel_tank, mhera:advanced_circuit]` |
| `avera:high_voltage_executioner` | `[mhera:tesla_coil, mhera:coil, mhera:tesla_coil]` / `[mhera:dense_steel_plate, mhera:advanced_machine, mhera:dense_steel_plate]` / `[mhera:advanced_circuit, mhera:mfe, mhera:advanced_circuit]` |
| `avera:mana_quencher` | `[mhera:iridium, mhera:lapotron_crystal, mhera:iridium]` / `[mhera:steel_tank, mhera:advanced_machine, mhera:steel_tank]` / `[mhera:advanced_circuit, mhera:mfe, mhera:advanced_circuit]` |
| `avera:mana_bomb_maker` | `[mhera:tin_plate, mhera:tank, mhera:tin_plate]` / `[mhera:circuit, mhera:machine, mhera:circuit]` / `[mhera:tin_plate, minecraft:gunpowder, mhera:tin_plate]` |
| `avera:mana_enchantment_upgrader` | `[mhera:industrial_diamond, minecraft:enchanting_table, mhera:industrial_diamond]` / `[mhera:lapis_plate, mhera:advanced_machine, mhera:lapis_plate]` / `[mhera:advanced_circuit, mhera:steel_tank, mhera:advanced_circuit]` |

### 9.2 像素级美术复用与新绘规范
- **整体视觉风格**：对齐 `Machinera` 工业蓝灰金属机壳质感，按流体区分 4 套高辨识度灵光色板（无机秘银青蓝 / 有机翡翠青绿 / 不稳定暗紫红电浆 / 治愈温泉暖玉天青）。
- **新绘世界流体贴图**：为全部 **4 种流体** 各新绘原创 `16×512` 静止长条 + `32×1024` 流动长条及 `.mcmeta`（灰度/淡彩波形基底 + 运行时 ARGB 着色，四端统一）。
- **单元贴图复用**：直接基于 `Machinera/assets/mhera/textures/items/cell/fluid_cell.png`（保留外框 140 px 不动），仅在 `fluid_cell_window.png` 精确液窗区域（`40 px`，`x∈[6..9], y∈[3..12]`）填入 4 套流体的 4 阶色板与灵光星点，生成静态 `16×16` PNG。
- **桶贴图复用**：采用 `minecraft:item/bucket`（`layer0`）+ `avera:item/bucket_contents/{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}`（`layer1`）双层模型，复用 `bucket_contents/distilled_water.png` 精确 `24 px` 桶口液面掩码（`x∈[3..12], y∈[3..5]`）重绘。所有衍生与原创资产全部登记入 `assets/SOURCES.md`（`CC BY-SA 4.0`）。

### 9.3 百科纪元（`Wikiera`）零耦合双轨接入
- **静态双语百科包**：`assets/avera/era_wiki/`（`book.json` 设 `order: 60`、`accent_color: "#58C4E8"`，4 分类 9 篇 `zh_cn`/`en_us` 100% 对称词条，涵盖化学反应池联动、治愈温泉水、魔力炸药机与魔力升级台，全部 10 台机器/4 流体/模具/神能晶片加入 `item_bindings` 支持潜行右键直达）。
- **Java SPI 动态配方**：实现 `META-INF/services/com.wikiera.core.api.EraRecipeProvider`（`compileOnly` 依赖 `wikiera:common`，未装 `wikiera` 时零类加载），实时按当前已安装的冒险模组把生效的转化/熔铸/组装/淬火/炸药成型配方注入百科全局“查配方/查用途”。

---

## 10. 分阶段实施路线与四平台验收门禁

| 阶段 | 交付里程碑 | 必过验收门禁 |
|---|---|---|
| **M0 工程基座** | 四端 Gradle 工程（`mhera >= 2.2.0`）、`src/common` + JUnit 5、`assets-gen` Python Datagen/美术生成器、`audit_jars.py`、`AGENTS.md` | `verify_assets.py` + `checkCommonImports` + 四端空壳编译打包全绿 |
| **M1 四流体与 `Machinera` 桥接** | 4 种流体（含世界灼伤/治愈温泉水非无限水逻辑）、单元与桶四端注册与贴图、`CellFamily`/`TransportPlatform`/`WorkshopNodeHeat`/`CableBlock` Mixin、`ChemicalReactionRecipes.registerAddon` 接入 | 4 种通用单元灌装自动 `retype` 可 64 堆叠；化学反应池合成不稳定魔力流体与治愈温泉水通过；邻接 5 种热发生机拉取 HU 正常 |
| **M2 转化、发电与原生注入** | 太阳能/热能转化机、双流体共振发电机、神能晶片与打粉注入、`ProcessingRecipes`/`WorkshopRecipes` 注入与原版数据表 | `ManaConvertersTest` + `ManaGeneratorTest` 全绿；JEI/EMI 自动展示注入与反应池配方 |
| **M3 模具、熔铸与组装** | 模具机（白板剥离+限次神器）、熔铸机、组装机、11 种 BOSS 重战印记与原版/四模组完整数据包 | `MoldAndFabricatorTest` + `CatalogPrunerTest` 全绿；剥离 NBT 防复制实体 UUID 验证通过 |
| **M4 高压处决台、淬火、炸药机与魔力升级台** | 高压处决台、淬火机与双专属附魔（1.19.2 Java + 1.21+/26.x JSON）、魔力炸药机与不稳定魔力炸弹、魔力升级台（附魔列表 GUI + 突破上限 + 禁升附术/衰变） | `ExecutionerEngineTest` + `QuencherAndEnchantTest` + `BombAndUpgraderTest` 全绿；不破方块 30 点衰减法伤与超限升级实测通过 |
| **M5 百科、联动测试与发版** | `assets/avera/era_wiki/` 双语百科 + `EraRecipeProvider` SPI + 8 套双阶段无头 QA（`qaWrite`/`qaRead`）+ 四端发行 JAR 审计 | `./gradlew spotlessApply check build` + Forge `reobfJar` + `audit_jars.py` + 4 端 `latest.log` 零报错 |
