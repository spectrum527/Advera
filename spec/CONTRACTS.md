# 冒险纪元（Advera / `avera`）工程契约与单一事实源（SSOT）

> **文档角色**：参与 `Advera` 开发的所有 AI Agent 的唯一规范事实源（落盘路径：`spec/CONTRACTS.md`）。当任何实现代码、数据包、本地化或测试与本文冲突时，一律以本文为准。

---

## 1. Identity、外部依赖路径与隔离红线

| 契约项 | 规范值 |
|---|---|
| 正式中文名 / 英文名 | `冒险纪元` / `Advera` |
| Mod ID / 资源命名空间 | `avera` |
| Maven Group / Java 根包名 | `com.advera.avera` |
| 主入口类 (`@Mod("avera")`) | `com.advera.avera.Advera`（Forge 两端与 NeoForge 三端同名） |
| 开源许可 | 代码 `LGPL-3.0-only`（`LICENSE`、`COPYING`、`NOTICE.md`）；原创与衍生游戏美术 `CC BY-SA 4.0`（`LICENSE-ASSETS`、`assets/SOURCES.md`） |
| 唯一模组前置依赖 | 仅 `mhera 4.x`（`type = "required"` / `mandatory = true`，`ordering = "AFTER"`；外部只读目录 `../.mhera-libs/`，支持 `-Pmhera_libs_dir` / `AVERA_MHERA_LIBS_DIR` 覆盖，绝不打入成品 JAR） |
| 可选软联动模组（**严禁设为前置**，零编译依赖） | `twilightforest`、`aether`（26.x 预留 `aether_ii`）、`cataclysm`、`iceandfire`（含 CE）——`mods.toml` / `neoforge.mods.toml` 严禁将其标为必需前置（可完全不声明或仅 `type = "optional"` / `mandatory = false`），未安装时零报错正常启动 |
| 可选工具兼容（仅 `compat/` 包 `compileOnly`） | `jei`、`emi`、`jade`、`wthit`、`theoneprobe`、`curios`、`wikiera:common`（SPI） |
| 五端构建目标 | Forge `1.19.2` (`43.5.0`, Java 17) · Forge `1.20.1` (`47.4.28`, Java 17) · NeoForge `1.21.1` (`21.1.265`, Java 21) · NeoForge `26.1.2` (`26.1.2.128`, Java 25) · NeoForge `26.2` (`26.2.0.95`, Java 25) |

---

## 2. 全量规范注册表 ID 表

### 2.1 机器方块、方块实体与菜单（共 10 套）

| 规范 ID (`avera:*`) | 方块状态属性 / 形状 | BlockEntity 类 | Menu ID | 基础输入或输出上限（FE/t） |
|---|---|---|---|---|
| `avera:solar_mana_converter` | `facing` (horizontal), `lit` (bool) | `SolarManaConverterBlockEntity` | `avera:solar_mana_converter` | 免电 |
| `avera:thermal_mana_converter` | `facing` (horizontal), `lit` (bool) | `ThermalManaConverterBlockEntity` | `avera:thermal_mana_converter` | 纯 HU |
| `avera:mana_fluid_generator` | `facing` (horizontal), `lit` (bool) | `ManaFluidGeneratorBlockEntity` | `avera:mana_fluid_generator` | 2,048 输出 |
| `avera:mold_press` | `facing` (horizontal), `lit` (bool) | `MoldPressBlockEntity` | `avera:mold_press` | 4,096 |
| `avera:mana_caster` | `facing` (horizontal), `lit` (bool) | `ManaCasterBlockEntity` | `avera:mana_caster` | 32,768 |
| `avera:mana_assembler` | `facing` (horizontal), `lit` (bool) | `ManaAssemblerBlockEntity` | `avera:mana_assembler` | 32,768 |
| `avera:high_voltage_executioner` | `facing` (horizontal), `lit` (bool) | `HighVoltageExecutionerBlockEntity` | `avera:high_voltage_executioner` | 16,384 |
| `avera:mana_quencher` | `facing` (horizontal), `lit` (bool) | `ManaQuencherBlockEntity` | `avera:mana_quencher` | 262,144 |
| `avera:mana_bomb_maker` | `facing` (horizontal), `lit` (bool) | `ManaBombMakerBlockEntity` | `avera:mana_bomb_maker` | 4,096 |
| `avera:mana_enchantment_upgrader` | `facing` (horizontal), `lit` (bool)；非完整方块 `VoxelShape(0,0,0,16,12,16)` | `ManaEnchantmentUpgraderBlockEntity` | `avera:mana_enchantment_upgrader` | 65,536 |

### 2.2 流体、单元与桶（共 5 套，均禁止 2×2 无限水）

| 流体 ID | 流动流体 ID | 流体方块 ID | 命名单元 ID (堆叠 64) | 桶 ID (堆叠 1) | ARGB 色值 |
|---|---|---|---|---|---|
| `avera:inorganic_mana` | `avera:flowing_inorganic_mana` | `avera:inorganic_mana` | `avera:inorganic_mana_cell` | `avera:inorganic_mana_bucket` | `0xFF58C4E8` |
| `avera:organic_mana` | `avera:flowing_organic_mana` | `avera:organic_mana` | `avera:organic_mana_cell` | `avera:organic_mana_bucket` | `0xFF38D478` |
| `avera:unstable_mana` | `avera:flowing_unstable_mana` | `avera:unstable_mana` | `avera:unstable_mana_cell` | `avera:unstable_mana_bucket` | `0xFFD4388C` |
| `avera:healing_hot_spring` | `avera:flowing_healing_hot_spring` | `avera:healing_hot_spring` | `avera:healing_hot_spring_cell` | `avera:healing_hot_spring_bucket` | `0xFF78E8D8` |
| `avera:radiant_copper_solution` | `avera:flowing_radiant_copper_solution` | `avera:radiant_copper_solution` | `avera:radiant_copper_solution_cell` | `avera:radiant_copper_solution_bucket` | `0xFFF93E31` |

物理属性：`inorganic_mana` (`density=1500, viscosity=2000, temp=320, light=7`)；`organic_mana` (`density=1100, viscosity=1800, temp=310, light=7`)；`unstable_mana` (`density=1600, viscosity=2200, temp=450, light=10, canConvertToSource=false`)；`healing_hot_spring` (`density=1020, viscosity=1050, temp=315, light=5, canConvertToSource=false`)。

### 2.3 模具、化工材料、战术投掷物与 BOSS 重战印记

| 规范 ID (`avera:*`) | 堆叠上限 | Data Component (1.21+) / NBT (1.19.2) | 说明 |
|---|---:|---|---|
| `avera:divine_crystal_dust` | `64` | 无 | **神能晶片粉**（`mhera:macerator` 粉碎天境 `aether:ambrosium_shard` 1→2；无天境时亦可在 `avera:mana_caster` 无模具工业合成 4 份） |
| `avera:anti_gravity_shard` | `64` | 无 | **反重力碎片**。安装天境后，打粉机将 1 个重力晶矿加工成 1 个碎片。普通化学反应池消耗 1 个碎片、1 份神能晶片粉和 1,000 mB `mhera:sodium_hydroxide`，产出 2 个 `aether:enchanted_gravitite`。 |
| `avera:unstable_mana_bomb` | `16` | 无 | **不稳定魔力炸弹**（实体 `avera:unstable_mana_bomb`，15t 冷却，不破方块，半径 4.0 格中心 30 点法伤衰减至 6 点） |
| `avera:casting_mold` | `1` | `avera:mold_blueprint` (`target`, `category="casting"`) | 无限复用熔铸模具 |
| `avera:assembly_mold` | `1` | `avera:mold_blueprint` (`target`, `category="assembling"`) | 无限复用组装模具 |
| `avera:fragile_casting_mold` | `1` | `avera:mold_blueprint` (`target`, `category="casting"`, `max_uses`, `remaining_uses`) | 限次易碎神器熔铸模具（显示耐久条，禁修补/耐久） |
| `avera:fragile_assembly_mold` | `1` | `avera:mold_blueprint` (`target`, `category="assembling"`, `max_uses`, `remaining_uses`) | 限次易碎神器组装模具（显示耐久条，禁修补/耐久） |
| `avera:tf_naga_seal`, `tf_lich_seal`, `tf_minoshroom_seal`, `tf_hydra_seal`, `tf_knight_phantom_seal`, `tf_ur_ghast_seal`, `tf_alpha_yeti_seal`, `tf_snow_queen_seal` | `16` | 无 | 暮色森林 8 大 BOSS 重战召唤印记（仅当 `twilightforest` 已加载时激活使用与配方） |
| `avera:aether_slider_seal`, `aether_valkyrie_queen_seal`, `aether_sun_spirit_seal` | `16` | 无 | 天境 3 大地牢 BOSS 重战召唤印记（仅当 `aether` 已加载时激活使用与配方） |

### 2.4 专属附魔、伤害类型、创造栏与规范标签

- **专属附魔**：
  - `avera:arcane_strike`（附术 / Arcane Strike，最大等级 `3`）
  - `avera:decay`（衰变 / Decay，最大等级 `3`）
  - *Forge 1.19.2 / 1.20.1*：Java `Enchantment` 子类注册，`isDiscoverable=false`、`isTradeable=false`、`isAllowedOnBooks=false`、`canApplyAtEnchantingTable=false`、`checkCompatibility=true`。
  - *NeoForge 1.21.1 / 26.x*：数据驱动 `data/avera/enchantment/{arcane_strike,decay}.json`，绑定 `#avera:enchantable/quench_weapon`，`exclusive_set: []`，不加入任何原版 `#minecraft:in_enchanting_table` / `#minecraft:tradeable` / `#minecraft:on_random_loot` 标签。
- **自定义伤害类型**（1.20.1 / 1.21.1 / 26.x 为数据驱动 `data/avera/damage_type/*.json` 并加入 `#minecraft:bypasses_armor`；1.19.2 对应 `DamageSource(...).bypassArmor().setMagic()`）：
  - `avera:arcane_strike`（附术附加法术伤害）
  - `avera:unstable_mana_burn`（落入世界不稳定魔力流体灼伤）
  - `avera:unstable_mana_explosion`（不稳定魔力炸弹爆炸法术伤害）
- **创造模式标签页**：`avera:main`（图标 `avera:mana_quencher`）。
- **统一标签命名（五端同名，Forge 1.19.2 / 1.20.1 放复数目录 `tags/items`、`tags/entity_types`、`tags/enchantments`，NeoForge 1.21+/26.x 放单数目录 `tags/item`、`tags/entity_type`、`tags/enchantment`）**：
  - 实体标签：`#avera:organic_mobs`、`#avera:inorganic_mobs`、`#avera:hybrid_mobs`、`#avera:executioner_blacklist`、`#avera:bomb_immune`、`#avera:healing_spring_blacklist`
  - 物品标签：`#avera:enchantable/quench_weapon`、`#avera:mold_blacklist`、`#avera:iaf_dragon_scales`、`#avera:iaf_sea_serpent_scales`
  - 附魔标签（1.21+/26.x 为 `tags/enchantment/`，Forge 1.19.2 / 1.20.1 为 `tags/enchantments/`，双端取配置与标签并集）：`#avera:upgrade_forbidden_enchantments`（强制含 `avera:arcane_strike`、`avera:decay`）
  - 流体标签：`#c:{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}`（NF） / `#forge:{...}`（Forge 1.19.2 / 1.20.1）
  - 重力晶矿、反重力碎片、神能晶片粉依次使用 `#c:ores/gravitite`、`#c:shards/anti_gravity`、`#c:dusts/ambrosium`。Forge 使用 `forge` 命名空间。矿石标签可选收录 `#aether:ores/gravitite` 和 `aether:gravitite_ore`，兼容未提供专用标签的天境版本。

---

### 2.5 曜铜与量子光剑

- `avera:chemical_reaction/radiant_copper_solution` 只接受 `minecraft:copper_block`，以中热消耗 200 mB 硫酸和 200 mB 不稳定魔力流体，产出 100 mB 曜铜溶液。普通反应池用 200 mB 溶液和 1 块下界合金碎片制成 1 枚 `avera:radiant_copper_ingot`。
- `avera:radiant_copper_upgrade` 为无序工作台配方。原件与曜铜锭各占一格，三叉戟需要 3 格曜铜锭。升级保留原件的附魔、名称和磨损。产物使用 `avera:radiant_copper_` 前缀，天境手套仅在对应接口可用时注册，矛、马铠及鹦鹉螺铠仅在 26.x 注册。
- `avera:quantum_saber` 使用纳米剑、兰波顿水晶和 2 枚曜铜锭合成。光剑没有耐久度，使用机电纪元的电动物品接口。充电上限 640,000 FE，最大充电功率 2,000 FE/t。右键切换光刃，开启至少需要 16 FE，每 16 刻消耗 256 FE，每次通电命中消耗 1,600 FE。剑柄的攻击伤害加成为 4，光刃有足够电量时为 20，两者攻击速度均为 1.6。
- Forge 使用物品标签 `avera_saber_fe` 和 `avera_saber_active`，NeoForge 使用可持久化且同步至客户端的 `avera:saber_fe` 和 `avera:saber_active` 数据组件。关闭光刃时移除开关标记。默认模型只显示三维剑柄，开启后改用 `avera:item/quantum_saber_active`。剑柄受环境光照影响。白色刃芯与蓝色光晕分别以不透明和半透明材质自发光，不更改周围方块亮度。
- 曜铜手套在客户端引用天境的铁手套图标与佩戴材质，渲染时着色。冒险纪元不打包天境贴图。
- 曜铜工具耐久 3,048、挖掘速度 12、附魔能力 24。四件护甲使攻击者获得 100 刻虚弱 I。
- 打粉机将一锭磨成一份 `avera:radiant_copper_dust`。普通反应池将曜铜粉、有机毒性粉末、发酵蛛眼各一份及 200 mB 氢氧化钠溶液转成一份 `avera:ominous_powder` 和 200 mB 水。
- 曜铜粉与不祥粉末分别酿造 `avera:defense` 和 `avera:ominous`。延时型加 `long_` 前缀，增强型加 `strong_` 前缀，三种时长分别为 3,600、9,600 和 1,800 刻。

## 3. `src/common` 纯 Java 17 领域包与状态机契约

> **门禁铁律**：`src/common` 编译目标 `Java 17`，由 `checkCommonImports` 强制禁止导入 `net.minecraft.*`、`net.neoforged.*`、`net.minecraftforge.*`、`net.fabricmc.*`、`com.machinera.*`、`com.wikiera.*`。

| 包名 (`com.advera.avera.common.*`) | 核心类型 / 接口签名 | 强制数学不变量（JUnit 5 必测） |
|---|---|---|
| `common` | `AveraConstants` | 所有 ID、流体容积 `1000`、默认吞吐量与机器常量单一来源 |
| `common.mana` | `ManaKind` (`INORGANIC`, `ORGANIC`, `MIXED`)<br>`record ManaAmount(int inorganicMb, int organicMb)`<br>`record ConversionInput(String itemId, int inputCount, ManaAmount baseOutput, int tier, int baseTicks, double thermalBonusMultiplier)`<br>`ConverterFluidRouting`（6 面 2-bit 相对流体输出路由：`BOTH` / `INORGANIC` / `ORGANIC` / `NONE`）<br>`SolarConverterEngine` / `ThermalConverterEngine`（含 `HeatFace` 侧面受热判定） / `ManaGeneratorEngine` | 热能阶梯默认倍率：`T1=1.0`, `T2=1.20`, `T3=1.35`, `T4=1.60`, `T5=2.00`；热能吸热仅接受水平非正面三侧（左/右/背，拒绝正面/顶面/底面），上限 `100 HU/t`，每次转化 `1200 HU`；转化机六面流体输出路由默认全 `BOTH`（12-bit 打包 `0`），单面可限无机/有机/禁用；发电机无机 `2 mB/t → 640 FE/t`、有机 `1 mB/t → 400 FE/t`、双流共振 `2+1 mB/t → 1440 FE/t`；输出满暂停不吞物 |
| `common.mold` | `MoldCategory` (`CASTING`, `ASSEMBLING`)<br>`MoldDurabilityKind` (`INFINITE`, `FRAGILE_ARTIFACT`)<br>`record MoldBlueprint(String targetItemId, MoldCategory category, MoldDurabilityKind durabilityKind, int maxUses, int remainingUses)`<br>`MoldPressEngine` / `ManaFabricatorEngine` | 压印绝不消耗原物品且仅录纯净 `targetItemId`；普通模具 `consumeUse()` 返回自身；易碎模具 `remainingUses` 每次 `-1` 归零返回 `Optional.empty()`；支持无模具直造配方校验 |
| `common.execution` | `CreatureCategory` (`ORGANIC`, `INORGANIC`, `HYBRID`, `EXCLUDED`)<br>`ExecutionMode` (`LOOT_DROP`, `FLUID_HARVEST`)<br>`ExecutionerEngine` | 玩家与驯服生物恒判 `EXCLUDED`；掉落物模式 `E_strike(L) = 256 * 2^L`（$L \in \{0..3\}$）；流体模式按 `L=0` 扣电，击杀瞬间产液 `V = min(2500, max(40, round(25 * pow(min(maxHealth, 600.0), 0.72))))`；`HYBRID` 分流 `floor(V/2)` 无机 + `ceil(V/2)` 有机 |
| `common.quench` | `QuenchEnchantmentKind` (`ARCANE_STRIKE`, `DECAY`)<br>`record QuenchCost(int targetLevel, int inorganicMb, int organicMb, int totalFe, int durationTicks)`<br>`QuencherEngine` / `RecursionGuard` | 严格逐级 `0→1→2→3`；两附魔可共存；费用：`Lv1(2k/2k mB, 204800 FE, 200t)`、`Lv2(4k/4k mB, 819200 FE, 400t)`、`Lv3(8k/8k mB, 2457600 FE, 600t)`；附术倍率 `0.20 / 0.50 / 1.00`；衰变时长 `80t` 且 amplifier 严格为 **`0 / 1 / 3`**（I/II/IV 级） |
| `common.alchemy` | `AveraChemicalRecipes`（定义 6 条化学反应池配方，其中 1 条需安装天境）<br>`ManaBombMakerEngine` / `BombFalloffMath`<br>`EnchantmentUpgraderEngine`（`record UpgradeQuote(String enchantId, int currentLevel, int targetLevel, int unstableManaMb, int lapisDust, int energyPerTick, int durationTicks, boolean allowed, String denyReason)`） | 炸药机 `8 FE/t × 100t + 10 mB unstable_mana → 1 炸弹`；爆炸衰减 `D(0)=30.0`, `D(4.0)=6.0`, `D(d)=max(6, 30*(1-0.8*min(d,4)/4))`；升级台恒禁 `arcane_strike`/`decay` 与 `vanillaMax<=1` 单级附魔，软上限 `min(10, vanillaMax+3)`，超限 $k\ge 1$ 成本 `1000*2^(k-1) mB`、`4*2^(k-1)` 青金石粉、`256000*2^(k-1) FE` |
| `common.catalog` | `PresenceFilter` / `RecipeCatalogPruner` | 按注册表存在性与模组加载态静默剔除缺失项，恒屏蔽 WIP 黑名单 |
| `common.config` | `AveraConfigDefaults` | `enableDragonEggReplication=false`、`playerCreatedIronGolemMultiplier=0.5`、`enableAetherKeyRecasting=true`、`executionerBaseDamage=8.0`、`enchantUpgraderMaxOvercap=3`、`enchantUpgraderGlobalHardCap=10`、`bombCooldownTicks=15`、`bombCenterDamage=30.0` |

---

### 3.1 电力字段

4.x 机器的 `fe`、发电机 `pending_fe` 和 `pending_max_fe_per_tick` 均以长整数保存。迁移旧世界时，前两项各自从原储能与待发余额换算，第三项与原批次的燃料身份、模式一起恢复。每单位旧电量转换为 4 FE。热量、物品、流体体积、进度和持续时间保留原值。

## 4. `Machinera 4.0.0` 零 Mixin 公开 API、`Advera` 扩展 API 与 `Wikiera` SPI 契约

### 4.1 零修改、零 Mixin、零私有反射对接 `Machinera 4.x`

Advera 五端（Forge `1.19.2` / `1.20.1`、NeoForge `1.21.1` / `26.1.2` / `26.2`）**已实现 0 Mixin、0 Refmap、0 私有反射（禁止 `MethodHandles.privateLookupIn` 与 `Class.forName` 侵入 `mhera` 包内类）**，全部跨模组交互均通过 `Machinera 4.x` 公开 API 与 SPI 完成：

| 联动能力 | `Machinera 4.x` 公开 API / SPI | Advera 五端实现方式 |
|---|---|---|
| **化学反应池配方** | `com.machinera.mhera.content.ChemicalReactionRecipes.registerAddon(List<ChemicalReactionRecipe>)` | `AveraChemicalRecipes.all(boolean forgeTags)` 注册 `unstable_mana`（`500+500+500 → 1000 mB`, `160t`, `64 FE/t`, `requiresFluidExpansion=true`）、`healing_hot_spring`（`hot_water@1000 + sulfur@2 + divine_crystal_dust@1 → 1000 mB`, `160t`, `48 FE/t`）、第 2.5 节的三条曜铜配方及仅天境启用的 `enchanted_gravitite`（`160t`, `64 FE/t`）。支持数据包 `data/avera/chemical_reaction/*.json` 覆写。 |
| **5 种命名流体单元与通用单元换型** | SPI `META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider` + `CellFamily.registerNamedCell(CellFamily.UNIVERSAL, cellId, fluidId)` + `CellPlatform`（`contents` / `containsFluid` / `hasEncodedFluid` / `withContents` / `admits` / `emptyRemainder` / `createFluidCapability`） | `AveraMachineraExtension` 在 Machinera 启动阶段自动注册全部 5 种命名单元；NeoForge 由 `TransportPlatform.cells()` 自动挂载 `Capabilities.FluidHandler.ITEM` / `Capabilities.Fluid.ITEM`；Forge 1.19.2 `AveraNamedCellItem` 直接委托 `CellPlatform.createFluidCapability(stack)` 与 `CellPlatform.hasEncodedFluid(stack)`；`WorkshopPlans` 原生保护非空单元不被空单元槽误吞 |
| **基础加工机器动态配方** | `ProcessingMachine.clearDynamicRecipes("avera")` / `ProcessingMachine.replaceDynamicRecipes("avera", machine, recipes)` | `AveraExternalRecipes`（NF）与 `AveraCatalogManager`（Forge）每次预加载或 `/reload` 后按裁剪结果动态同步 `macerator` / `compressor` / `extractor` / `electric_furnace`（含 `aether:ambrosium_shard → 2× avera:divine_crystal_dust`），自动同步执行与 JEI/EMI |
| **高级工坊机器动态配方** | `WorkshopRecipeRegistry.clearDynamicRecipes("avera")` / `WorkshopRecipeRegistry.replaceDynamicRecipes("avera", machine, recipes)`（使用 `WorkshopRecipe` / `WorkshopIngredient` / `WorkshopOutput`） | 同步裁剪后的 `centrifuge` 等配方（含 `Map.of("heat", requiredHeat)` 与 `#avera:iaf_dragon_scales` 标签输入），自动同步执行与 JEI/EMI |
| **热能单位（HU）抽热** | `com.machinera.mhera.power.WorldHeat.pull(ServerLevel, BlockPos, Direction, int)` | `AveraHeatPuller.pullFromNeighbors` 仅对热能魔力转化机水平非正面三侧（左/右/背）调用 `WorldHeat.pull`，兼容 Machinera 与任意第三方 `WorldHeatSource`，且热源自身校验朝向避免空烧燃料 |
| **线缆视觉连线** | `com.machinera.mhera.power.CableConnectable#connectsCable(BlockState, Direction)` | 双端 `AveraPowerConnectable extends CableConnectable`，由 `AveraMachineBlock` 实现（8 台用电/发电机返回 `true`，太阳能与热能转化机返回 `false`） |
| **标准升级、红石抑制、基础输入或输出上限（FE/t）与流体自动化** | `com.machinera.mhera.content.UpgradeIds` + `MachineAutomation`（`hasUpgrade` / `isRedstoneSuppressed` / `transferFluids` / `fluidTransferRate`） | 五端统一替换全部硬编码升级 ID（修正 NF 原 `redstone_signal_inverter_upgrade` 拼写与红石极性漂移），统一接入 `MachineAutomation.transferFluids` 与 `MachineAccess.allowsUpgrade` |
| **Jade / WTHIT / TOP HUD 去重** | `EuBuffer` + `FluidContentsProvider`（由 Machinera 4.0.0 `MheraProbeData` / `TopProbe` 自动渲染） | `AveraCompatTelemetry` 对实现 `EuBuffer`（`capacity > 0`）的机器跳过重复 FE 行、对实现 `FluidContentsProvider` 的机器跳过重复流体行，仅补充热量、模式/目标状态与 Advera 储槽行 |

### 4.2 五端流体渲染注册差异契约
- **Forge 1.19.2**：`FluidType#initializeClient(Consumer<IClientFluidTypeExtensions>)`。
- **NeoForge 1.21.1**：Mod Bus `RegisterClientExtensionsEvent#registerFluidType`。
- **NeoForge 26.1.2 / 26.2**：Mod Bus `RegisterFluidModelsEvent` → `new FluidModel.Unbaked(stillMat, flowMat, null, (FluidTintSource) state -> argb)` + 必须同步生成 `assets/avera/items/*.json`。

### 4.3 `Wikiera` SPI 精确契约（`compileOnly` 隔离在 `compat/wikiera/`）
- 服务注册文件：`META-INF/services/com.wikiera.core.api.EraRecipeProvider` → `com.advera.avera.compat.wikiera.AveraRecipeProvider`
- 核实接口签名：
  ```java
  public interface EraRecipeProvider {
      String id(); // "avera:machines"
      List<WikiMachineRecipe> getRecipesForOutput(String itemId);
      List<WikiMachineRecipe> getRecipesForInput(String itemId);
  }
  ```
- 核实记录签名：`WikiMachineRecipe(String machine, String machineName, List<WikiItemStack> inputs, List<WikiItemStack> outputs, int energyPerTick, int durationTicks, String fluidInput, String fluidOutput, WikiBlock.ProgressStyle progressStyle)`（`ProgressStyle` 枚举：`ARROW`、`MACERATE`、`COMPRESS`、`EXTRACT`、`SMELT`、`ENERGY`）。

### 4.4 `Advera` 对外公开扩展 API 与 SPI（`com.advera.avera.api`，纯 Java 17 位于 `:common`）
- **SPI 自动发现**：`META-INF/services/com.advera.avera.api.AveraExtensionProvider`（实现 `id()` 与 `register(AveraCatalogRegistry)`），外部附属注册项在 `/reload` 后持久化保留。
- **公开门面 `AveraApi` 与注册表 `AveraCatalogRegistry`**：支持编程式注册/扩展共振燃料（`ManaFuelRegistry`）、淬火附魔配方（`QuenchRecipeRegistry`）、炸药机配方（`BombMakerRecipeRegistry`）、模具类别（`MoldTypeRegistry`）、升级台覆写（`UpgraderOverrideRegistry`）、生物分类/转化输入/模具规则/熔铸组装配方/Machinera 注入配方、WIP 黑名单扩展钩子（`WipBlacklist`）、处决台回调（`ExecutionerHook`）、流体接触效果（`FluidContactEffectRegistry`）、BOSS 召唤印记与生成回调（`BossSealRegistry` / `BossSpawnHook`）及多态遥测接口（`AveraTelemetryProvider`）。

---

## 5. 统一数据驱动 JSON Schema 契约

所有自定义数据文件位于 `data/<namespace>/avera_data/`（支持扫描所有已加载模组与数据包，五端路径完全一致，避免 1.19.2 复数 / 1.21+ 单数分歧；输入字段统一支持 `{"item":...}` 与 `{"tag":...}`），由 `RecipeCatalogPruner` 按注册表存在性静默裁剪：

1. **生物三分类覆写**（`data/*/avera_data/creature_categories/*.json`，支持可选 `fluid_outputs` 与 `yield_multiplier`）：
   ```json
   {
     "entity": "cataclysm:ignis",
     "category": "hybrid",
     "inorganic_weight": 0.65,
     "organic_weight": 0.35,
     "yield_multiplier": 1.0,
     "required_mod": "cataclysm"
   }
   ```
2. **怪物材料转化**（`data/*/avera_data/mana_conversions/*.json`，支持可选通用 `fluid_outputs` 与 `heat_cost`）：
   ```json
   {
     "input": "twilightforest:fiery_blood",
     "count": 1,
     "tier": 4,
     "inorganic_mb": 0,
     "organic_mb": 750,
     "base_ticks": 300,
     "thermal_bonus_multiplier": 1.6,
     "remainder": null,
     "required_mod": "twilightforest"
   }
   ```
3. **模具规则**（`data/*/avera_data/mold_rules/*.json`，支持 `mold_type` 及可选覆写 `consumable_item`、`consumable_count`、`energy_per_tick`、`duration_ticks`）：
   ```json
   {
     "target": "twilightforest:glass_sword",
     "category": "assembling",
     "durability_kind": "fragile_artifact",
     "max_uses": 6,
     "clay_balls": 16,
     "required_mod": "twilightforest"
   }
   ```
4. **熔铸机 / 组装机配方**（`data/*/avera_data/fabricator_recipes/*.json`，支持可选通用 `fluid_inputs` 列表）：
   ```json
   {
     "machine": "mana_assembler",
     "requires_mold": true,
     "mold_target": "twilightforest:glass_sword",
     "inputs": [
       {"item": "mhera:silicon_dioxide_dust", "count": 6},
       {"item": "mhera:industrial_diamond", "count": 2},
       {"item": "mhera:steel_shaft", "count": 1}
     ],
     "inorganic_mb": 2400,
     "organic_mb": 1200,
     "energy_per_tick": 128,
     "duration_ticks": 1200,
     "output": {"item": "twilightforest:glass_sword", "count": 1},
     "required_mod": "twilightforest"
   }
   ```
5. **`Machinera` 原有机器注入配方**（`data/*/avera_data/mhera_injections/*.json`）：
   ```json
   {
     "machine": "centrifuge",
     "input": {"item": "minecraft:nether_star", "count": 1},
     "outputs": [
       {"item": "mhera:iridium_shard", "count": 4},
       {"item": "mhera:energium_dust", "count": 4},
       {"item": "mhera:diamond_dust", "count": 2}
     ],
     "requirements": {"heat": 4000}
   }
   ```
6. **双流体共振发电机燃料**（`data/*/avera_data/generator_fuels/*.json`）：字段 `id`, `fluid_a`, `rate_a`, `fluid_b?`, `rate_b`, `fe_per_tick`, `display_key?`, `required_mod?`。
7. **魔力淬火机配方**（`data/*/avera_data/quench_recipes/*.json`）：字段 `enchantment_id`, `max_level`, `per_level_mana_costs`, `per_level_fe_costs`, `per_level_ticks`, `incompatible_enchantments`, `display_name_key?`, `required_mod?`。
8. **魔力炸药机配方**（`data/*/avera_data/bomb_maker_recipes/*.json`）：字段 `id`, `fluid_id`, `fluid_mb`, `fe_per_tick`, `duration_ticks`, `output_item`, `output_count`, `required_mod?`。
9. **魔力升级台附魔覆写**（`data/*/avera_data/upgrader_overrides/*.json`）：字段 `enchantment_id`, `forbidden`, `max_overcap?`, `cost_multiplier`, `catalyst_tag?`, `required_mod?`。

### 五端 Datagen 与零 Mixin 强隔离边界（`assets-gen/generate_data.py` + `audit_jars.py` 强制门禁）
- **五端共通零 Mixin 门禁**：必须包含 `META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider` 且 `mhera` 依赖范围为 `[4.0.0,5.0.0)`；**严禁出现**任何 `*.mixins.json`、`*refmap.json`、`com/advera/avera/mixin/*` 类、`META-INF/MANIFEST.MF` 中的 `MixinConfigs`、`mods.toml`/`neoforge.mods.toml` 中的 `[[mixins]]` 或生产源码中的 `MethodHandles.privateLookupIn`。
- **Forge 1.19.2 JAR**：必须包含 `recipes/`、`loot_tables/`、`tags/{items,blocks,fluids,entity_types,enchantments}/`、`#forge:*`；**严禁出现** `data/c/`、`data/neoforge/`、`recipe/`、`loot_table/`、`enchantment/`、`damage_type/` 或单数 `tags/*/`。
- **Forge 1.20.1 JAR（混合契约）**：必须包含 `recipes/`、`loot_tables/`、`tags/{items,blocks,fluids,entity_types,enchantments}/`、`#forge:*`、**数据驱动 `data/avera/damage_type/*.json` 与 `data/minecraft/tags/damage_type/*.json`** 及 `pack_format=15`；**严禁出现** `data/c/`、`data/neoforge/`、`recipe/`、`loot_table/`、`data/avera/enchantment/` 或单数 `tags/(item|block|fluid|entity_type|enchantment)/`。
- **NeoForge 1.21.1 / 26.x JAR**：必须包含 `recipe/`、`loot_table/`、`tags/{item,block,fluid,entity_type}/`、`#c:*`、`data/avera/damage_type/*.json`、`data/avera/enchantment/{arcane_strike,decay}.json`（26.x 另含 `assets/avera/items/*.json`）；**严禁出现** `data/forge/`、`recipes/`、`loot_tables/` 或复数 `tags/*/`。

---

## 6. 美术像素坐标、GUI 布局与资源登记契约

- **流体单元模板复用**（`assets/avera/textures/item/{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}_cell.png`，`16×16` RGBA）：
  - 保留 `Machinera/assets/mhera/textures/items/cell/fluid_cell.png` 金属外壳 `140 px`，仅重绘 `fluid_cell_window.png` 液窗区域 **`x ∈ [6..9], y ∈ [3..12]`（40 px）**；单层 `item/generated` 模型，零动态 `ItemColor`。
- **流体桶模板复用**（`assets/avera/textures/item/bucket_contents/{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}.png`，`16×16` RGBA）：
  - 复用 `bucket_contents/distilled_water.png` 液面轮廓 **`x ∈ [3..12], y ∈ [3..5]`（24 px）**，配合 `layer0: minecraft:item/bucket` + `layer1: avera:item/bucket_contents/<fluid>` 双层模型。
- **世界流体长条**（`assets/avera/textures/block/fluid/`）：
  - 为全部 5 种流体原创绘制 `<fluid>_still.png`（`16×512`，32 帧）与 `<fluid>_flow.png`（`32×1024`，32 帧）及对应 `.mcmeta`。
- **GUI 布局规范**：
  - 全部 10 台机器使用标准 `256×256` RGBA PNG（有效面板 `176×166`，其中魔力升级台可扩展至 `176×192` 以容纳可滚动附魔列表与确认按钮），全部槽位/流体槽/进度条/FE 或 HU 读数条/模式开关/抢夺滑条/附魔选择列表坐标由 `assets-gen/gui_coordinates.json` 唯一定义，并由 `verify_assets.py` 自动校验越界与重叠。
- **资产溯源**：所有新增与衍生资产必须按 `| <path> | new | ... |` 登记在 `assets/SOURCES.md`。
