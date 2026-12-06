# 冒险纪元（Advera / `avera`）工程契约与单一事实源（SSOT）

> **文档角色**：参与 `Advera` 开发的所有 AI Agent 的唯一规范事实源（落盘路径：`spec/CONTRACTS.md`）。当任何实现代码、数据包、本地化或测试与本文冲突时，一律以本文为准。

---

## 1. Identity、外部依赖路径与隔离红线

| 契约项 | 规范值 |
|---|---|
| 正式中文名 / 英文名 | `冒险纪元` / `Advera` |
| Mod ID / 资源命名空间 | `avera` |
| Maven Group / Java 根包名 | `com.advera.avera` |
| 主入口类 (`@Mod("avera")`) | `com.advera.avera.Advera`（NeoForge 三端与 Forge 1.19.2 同名） |
| 开源许可 | 代码 `LGPL-3.0-only`（`LICENSE`、`COPYING`、`NOTICE.md`）；原创与衍生游戏美术 `CC BY-SA 4.0`（`LICENSE-ASSETS`、`assets/SOURCES.md`） |
| 唯一模组前置依赖 | 仅 `mhera >= 2.2.0`（`type = "required"` / `mandatory = true`，`ordering = "AFTER"`；外部只读目录 `../.mhera-libs/`，Forge 子工程 `../../.mhera-libs/`，支持 `-Pmhera_libs_dir` / `AVERA_MHERA_LIBS_DIR` 覆盖，绝不打入成品 JAR） |
| 可选软联动模组（**严禁设为前置**，零编译依赖） | `twilightforest`、`aether`（26.x 预留 `aether_ii`）、`cataclysm`、`iceandfire`（含 CE）——`mods.toml` / `neoforge.mods.toml` 严禁将其标为必需前置（可完全不声明或仅 `type = "optional"` / `mandatory = false`），未安装时零报错正常启动 |
| 可选工具兼容（仅 `compat/` 包 `compileOnly`） | `jei`、`emi`、`jade`、`wthit`、`theoneprobe`、`curios`、`wikiera:common`（SPI） |
| 四端构建目标 | Forge `1.19.2` (`43.5.0`, Java 17) · NeoForge `1.21.1` (`21.1.265`, Java 21) · NeoForge `26.1.2` (`26.1.2.128`, Java 25) · NeoForge `26.2` (`26.2.0.95`, Java 25) |

---

## 2. 全量规范注册表 ID 表

### 2.1 机器方块、方块实体与菜单（共 10 套）

| 规范 ID (`avera:*`) | 方块状态属性 / 形状 | BlockEntity 类 | Menu ID | 电压档 |
|---|---|---|---|---|
| `avera:solar_mana_converter` | `facing` (horizontal), `lit` (bool) | `SolarManaConverterBlockEntity` | `avera:solar_mana_converter` | 免电 |
| `avera:thermal_mana_converter` | `facing` (horizontal), `lit` (bool) | `ThermalManaConverterBlockEntity` | `avera:thermal_mana_converter` | 纯 HU |
| `avera:mana_fluid_generator` | `facing` (horizontal), `lit` (bool) | `ManaFluidGeneratorBlockEntity` | `avera:mana_fluid_generator` | HV (512) |
| `avera:mold_press` | `facing` (horizontal), `lit` (bool) | `MoldPressBlockEntity` | `avera:mold_press` | LV (32) |
| `avera:mana_caster` | `facing` (horizontal), `lit` (bool) | `ManaCasterBlockEntity` | `avera:mana_caster` | MV (128) |
| `avera:mana_assembler` | `facing` (horizontal), `lit` (bool) | `ManaAssemblerBlockEntity` | `avera:mana_assembler` | MV (128) |
| `avera:high_voltage_executioner` | `facing` (horizontal), `lit` (bool) | `HighVoltageExecutionerBlockEntity` | `avera:high_voltage_executioner` | HV (512) |
| `avera:mana_quencher` | `facing` (horizontal), `lit` (bool) | `ManaQuencherBlockEntity` | `avera:mana_quencher` | EV (2048) |
| `avera:mana_bomb_maker` | `facing` (horizontal), `lit` (bool) | `ManaBombMakerBlockEntity` | `avera:mana_bomb_maker` | LV (32) |
| `avera:mana_enchantment_upgrader` | `facing` (horizontal), `lit` (bool)；非完整方块 `VoxelShape(0,0,0,16,12,16)` | `ManaEnchantmentUpgraderBlockEntity` | `avera:mana_enchantment_upgrader` | HV (512) |

### 2.2 流体、单元与桶（共 4 套，均禁止 2×2 无限水）

| 流体 ID | 流动流体 ID | 流体方块 ID | 命名单元 ID (堆叠 64) | 桶 ID (堆叠 1) | ARGB 色值 |
|---|---|---|---|---|---|
| `avera:inorganic_mana` | `avera:flowing_inorganic_mana` | `avera:inorganic_mana` | `avera:inorganic_mana_cell` | `avera:inorganic_mana_bucket` | `0xFF58C4E8` |
| `avera:organic_mana` | `avera:flowing_organic_mana` | `avera:organic_mana` | `avera:organic_mana_cell` | `avera:organic_mana_bucket` | `0xFF38D478` |
| `avera:unstable_mana` | `avera:flowing_unstable_mana` | `avera:unstable_mana` | `avera:unstable_mana_cell` | `avera:unstable_mana_bucket` | `0xFFD4388C` |
| `avera:healing_hot_spring` | `avera:flowing_healing_hot_spring` | `avera:healing_hot_spring` | `avera:healing_hot_spring_cell` | `avera:healing_hot_spring_bucket` | `0xFF78E8D8` |

物理属性：`inorganic_mana` (`density=1500, viscosity=2000, temp=320, light=7`)；`organic_mana` (`density=1100, viscosity=1800, temp=310, light=7`)；`unstable_mana` (`density=1600, viscosity=2200, temp=450, light=10, canConvertToSource=false`)；`healing_hot_spring` (`density=1020, viscosity=1050, temp=315, light=5, canConvertToSource=false`)。

### 2.3 模具、化工材料、战术投掷物与 BOSS 重战印记

| 规范 ID (`avera:*`) | 堆叠上限 | Data Component (1.21+) / NBT (1.19.2) | 说明 |
|---|---:|---|---|
| `avera:divine_crystal_dust` | `64` | 无 | **神能晶片粉**（`mhera:macerator` 粉碎天境 `aether:ambrosium_shard` 1→2；无天境时亦可在 `avera:mana_caster` 无模具工业合成 4 份） |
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
  - *Forge 1.19.2*：Java `Enchantment` 子类注册，`isDiscoverable=false`、`isTradeable=false`、`isAllowedOnBooks=false`、`canApplyAtEnchantingTable=false`、`checkCompatibility=true`。
  - *NeoForge 1.21.1 / 26.x*：数据驱动 `data/avera/enchantment/{arcane_strike,decay}.json`，绑定 `#avera:enchantable/quench_weapon`，`exclusive_set: []`，不加入任何原版 `#minecraft:in_enchanting_table` / `#minecraft:tradeable` / `#minecraft:on_random_loot` 标签。
- **自定义伤害类型**（均加入 `#minecraft:bypasses_armor`，1.19.2 对应 `DamageSource(...).bypassArmor().setMagic()`）：
  - `avera:arcane_strike`（附术附加法术伤害）
  - `avera:unstable_mana_burn`（落入世界不稳定魔力流体灼伤）
  - `avera:unstable_mana_explosion`（不稳定魔力炸弹爆炸法术伤害）
- **创造模式标签页**：`avera:main`（图标 `avera:mana_quencher`）。
- **统一标签命名（四端同名，仅 1.19.2 放复数目录 `tags/items`、`tags/entity_types`，1.21+/26.x 放单数目录 `tags/item`、`tags/entity_type`）**：
  - 实体标签：`#avera:organic_mobs`、`#avera:inorganic_mobs`、`#avera:hybrid_mobs`、`#avera:executioner_blacklist`
  - 物品标签：`#avera:enchantable/quench_weapon`、`#avera:mold_blacklist`、`#avera:iaf_dragon_scales`、`#avera:iaf_sea_serpent_scales`
  - 附魔标签（1.21+/26.x 为 `tags/enchantment/`，1.19.2 为配置/内置集合）：`#avera:upgrade_forbidden_enchantments`（强制含 `avera:arcane_strike`、`avera:decay`）
  - 流体标签：`#c:{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}`（NF） / `#forge:{...}`（1.19.2）

---

## 3. `src/common` 纯 Java 17 领域包与状态机契约

> **门禁铁律**：`src/common` 编译目标 `Java 17`，由 `checkCommonImports` 强制禁止导入 `net.minecraft.*`、`net.neoforged.*`、`net.minecraftforge.*`、`net.fabricmc.*`、`com.machinera.*`、`com.wikiera.*`。

| 包名 (`com.advera.avera.common.*`) | 核心类型 / 接口签名 | 强制数学不变量（JUnit 5 必测） |
|---|---|---|
| `common` | `AveraConstants` | 所有 ID、流体容积 `1000`、默认电压与机器常量单一来源 |
| `common.mana` | `ManaKind` (`INORGANIC`, `ORGANIC`, `MIXED`)<br>`record ManaAmount(int inorganicMb, int organicMb)`<br>`record ConversionInput(String itemId, int inputCount, ManaAmount baseOutput, int tier, int baseTicks, double thermalBonusMultiplier)`<br>`SolarConverterEngine` / `ThermalConverterEngine`（含 `HeatFace` 侧面受热判定） / `ManaGeneratorEngine` | 热能阶梯默认倍率：`T1=1.0`, `T2=1.20`, `T3=1.35`, `T4=1.60`, `T5=2.00`；热能吸热仅接受水平非正面三侧（左/右/背，拒绝正面/顶面/底面），上限 `100 HU/t`，每次转化 `1200 HU`；发电机无机 `2 mB/t → 160 EU/t`、有机 `1 mB/t → 100 EU/t`、双流共振 `2+1 mB/t → 360 EU/t`；输出满暂停不吞物 |
| `common.mold` | `MoldCategory` (`CASTING`, `ASSEMBLING`)<br>`MoldDurabilityKind` (`INFINITE`, `FRAGILE_ARTIFACT`)<br>`record MoldBlueprint(String targetItemId, MoldCategory category, MoldDurabilityKind durabilityKind, int maxUses, int remainingUses)`<br>`MoldPressEngine` / `ManaFabricatorEngine` | 压印绝不消耗原物品且仅录纯净 `targetItemId`；普通模具 `consumeUse()` 返回自身；易碎模具 `remainingUses` 每次 `-1` 归零返回 `Optional.empty()`；支持无模具直造配方校验 |
| `common.execution` | `CreatureCategory` (`ORGANIC`, `INORGANIC`, `HYBRID`, `EXCLUDED`)<br>`ExecutionMode` (`LOOT_DROP`, `FLUID_HARVEST`)<br>`ExecutionerEngine` | 玩家与驯服生物恒判 `EXCLUDED`；掉落物模式 `E_strike(L) = 64 * 2^L`（$L \in \{0..3\}$）；流体模式按 `L=0` 扣电，击杀瞬间产液 `V = min(2500, max(40, round(25 * pow(min(maxHealth, 600.0), 0.72))))`；`HYBRID` 分流 `floor(V/2)` 无机 + `ceil(V/2)` 有机 |
| `common.quench` | `QuenchEnchantmentKind` (`ARCANE_STRIKE`, `DECAY`)<br>`record QuenchCost(int targetLevel, int inorganicMb, int organicMb, int totalEu, int durationTicks)`<br>`QuencherEngine` / `RecursionGuard` | 严格逐级 `0→1→2→3`；两附魔可共存；费用：`Lv1(2k/2k mB, 51200 EU, 200t)`、`Lv2(4k/4k mB, 204800 EU, 400t)`、`Lv3(8k/8k mB, 614400 EU, 600t)`；附术倍率 `0.20 / 0.50 / 1.00`；衰变时长 `80t` 且 amplifier 严格为 **`0 / 1 / 3`**（I/II/IV 级） |
| `common.alchemy` | `AveraChemicalRecipes`（生成 2 条化学反应池配方 DTO）<br>`ManaBombMakerEngine` / `BombFalloffMath`<br>`EnchantmentUpgraderEngine`（`record UpgradeQuote(String enchantId, int currentLevel, int targetLevel, int unstableManaMb, int lapisDust, int energyPerTick, int durationTicks, boolean allowed, String denyReason)`） | 炸药机 `2 EU/t × 100t + 10 mB unstable_mana → 1 炸弹`；爆炸衰减 `D(0)=30.0`, `D(4.0)=6.0`, `D(d)=max(6, 30*(1-0.8*min(d,4)/4))`；升级台恒禁 `arcane_strike`/`decay` 与 `vanillaMax<=1` 单级附魔，软上限 `min(10, vanillaMax+3)`，超限 $k\ge 1$ 成本 `1000*2^(k-1) mB`、`4*2^(k-1)` 青金石粉、`64000*2^(k-1) EU` |
| `common.catalog` | `PresenceFilter` / `RecipeCatalogPruner` | 按注册表存在性与模组加载态静默剔除缺失项，恒屏蔽 WIP 黑名单 |
| `common.config` | `AveraConfigDefaults` | `enableDragonEggReplication=false`、`playerCreatedIronGolemMultiplier=0.5`、`enableAetherKeyRecasting=true`、`executionerBaseDamage=8.0`、`enchantUpgraderMaxOvercap=3`、`enchantUpgraderGlobalHardCap=10`、`bombCooldownTicks=15`、`bombCenterDamage=30.0` |

---

## 4. `Machinera` Mixin 契约与 `Wikiera` SPI 契约

### 4.1 零修改 `Machinera` 公开 API 与 Mixin 精确目标表

- **化学反应池官方公开 API（`Machinera >= 2.2.0`，零 Mixin）**：
  - `com.machinera.mhera.content.ChemicalReactionRecipes.registerAddon(List<ChemicalReactionRecipe>)`
  - 在四端初始化阶段由 `AveraChemicalRecipes.all(boolean forgeTags)` 映射注册：
    1. `avera:chemical_reaction/unstable_mana`：`[avera:inorganic_mana@500, avera:organic_mana@500, minecraft:lava@500]` → `[avera:unstable_mana@1000]`（`160t`, `16 EU/t`，自动触发 `requiresFluidExpansion() == true`）
    2. `avera:chemical_reaction/healing_hot_spring`：`[mhera:hot_water@1000]` + `[#c:dusts/sulfur@2 (#forge:dusts/sulfur@2), avera:divine_crystal_dust@1]` → `[avera:healing_hot_spring@1000]`（`160t`, `12 EU/t`）
  - 同步支持服务端数据包 `data/avera/chemical_reaction/*.json` 覆写。

- **8 个隔离 Mixin（全部 `remap = false`）**：

| Mixin 类 | 目标类 (`com.machinera.mhera.*`) | 目标方法 / 注入点 | 适用平台 |
|---|---|---|---|
| `WorkshopNodeHeatAccessor` | `industrial.WorkshopNode` | `@Invoker("pullHeat") int avera$pullHeat(ServerLevel, Direction, int)`（经 `AveraHeatPuller` 仅检查本机水平非正面三侧导热口，并先校验邻块 `FACING`/`HORIZONTAL_FACING == side.getOpposite()`） | 四端共用 |
| `CableBlockMixin` | NF: `gameplay.CableBlock`<br>Forge: `forge.content.CableBlock` | `@Inject(method="updateConnection", at=@At("RETURN"), cancellable=true)` 补齐客户端放线首帧视觉连线 | 四端（分包） |
| `CellFamilyMixin` | `logistics.CellFamily` | `@Inject` `itemPath(String)`、`of(String)`、`resultingPath(String, int)`（将全部 4 种命名单元接入 `UNIVERSAL` 家族） | 四端共用 |
| `TransportPlatformMixin` | `logistics.TransportPlatform` | NF：`readCellFluid`、`withCellContents`、`retype`、`cells()`、`cellContents`、`emptyCellRemainder`<br>Forge：`cellContents`、`emptyCellRemainder` | 四端（NF 完整 / Forge 轻量） |
| `CellItemMixin` | `logistics.CellItem` | `path(ItemStack)`、`contents(ItemStack)`、`withContents(ItemStack, FluidStack)`、`retype(ItemStack, String)`（配合 `AveraNamedCellItem` 支持全部 4 种命名单元） | **仅 Forge 1.19.2** |
| `ProcessingRecipesMixin` | `targets = "com.machinera.mhera.content.ProcessingRecipes"` | `find(String, String, Predicate)` + `all(String)`（同步执行与 JEI/EMI，含 `aether:ambrosium_shard → 2× avera:divine_crystal_dust`） | 四端共用 |
| `WorkshopRecipesMixin` | `targets = "com.machinera.mhera.industrial.WorkshopRecipes"` | `forType(String)`（revision cache 动态合并离心机等配方，同步执行与 JEI/EMI） | 四端共用 |
| `WorkshopPlansMixin` | `targets = "com.machinera.mhera.industrial.WorkshopPlans"` | `matches(ItemStack, @Coerce Object)` 防装罐误吞满液 `mhera:fluid_cell` | 四端共用 |

### 4.2 四端流体渲染注册差异契约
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

---

## 5. 统一数据驱动 JSON Schema 契约

所有自定义数据文件位于 `data/avera/avera_data/`（四端路径完全一致，避免 1.19.2 复数 / 1.21+ 单数分歧），由 `RecipeCatalogPruner` 按注册表存在性静默裁剪：

1. **生物三分类覆写**（`data/avera/avera_data/creature_categories/*.json`）：
   ```json
   {
     "entity": "cataclysm:ignis",
     "category": "hybrid",
     "inorganic_weight": 0.65,
     "organic_weight": 0.35,
     "required_mod": "cataclysm"
   }
   ```
2. **怪物材料转化**（`data/avera/avera_data/mana_conversions/*.json`）：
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
3. **模具规则**（`data/avera/avera_data/mold_rules/*.json`）：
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
4. **熔铸机 / 组装机配方**（`data/avera/avera_data/fabricator_recipes/*.json`）：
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
5. **`Machinera` 原有机器注入配方**（`data/avera/avera_data/mhera_injections/*.json`）：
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

### 四端 Datagen 强隔离边界（`assets-gen/generate_data.py` + `audit_jars.py` 强制门禁）
- **Forge 1.19.2 JAR**：必须包含 `recipes/`、`loot_tables/`、`tags/{items,blocks,fluids,entity_types}/`、`#forge:*`、`avera.refmap.json`、`MANIFEST.MF` `MixinConfigs`；**严禁出现** `data/c/`、`data/neoforge/`、`recipe/`、`loot_table/`、`enchantment/` 或单数 `tags/*/`。
- **NeoForge 1.21.1 / 26.x JAR**：必须包含 `recipe/`、`loot_table/`、`tags/{item,block,fluid,entity_type}/`、`#c:*`、`data/avera/enchantment/{arcane_strike,decay}.json`（26.x 另含 `assets/avera/items/*.json`）；**严禁出现** `data/forge/`、`recipes/`、`loot_tables/` 或复数 `tags/*/`。

---

## 6. 美术像素坐标、GUI 布局与资源登记契约

- **流体单元模板复用**（`assets/avera/textures/item/{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}_cell.png`，`16×16` RGBA）：
  - 保留 `Machinera/assets/mhera/textures/items/cell/fluid_cell.png` 金属外壳 `140 px`，仅重绘 `fluid_cell_window.png` 液窗区域 **`x ∈ [6..9], y ∈ [3..12]`（40 px）**；单层 `item/generated` 模型，零动态 `ItemColor`。
- **流体桶模板复用**（`assets/avera/textures/item/bucket_contents/{inorganic_mana,organic_mana,unstable_mana,healing_hot_spring}.png`，`16×16` RGBA）：
  - 复用 `bucket_contents/distilled_water.png` 液面轮廓 **`x ∈ [3..12], y ∈ [3..7]`（36 px）**，配合 `layer0: minecraft:item/bucket` + `layer1: avera:item/bucket_contents/<fluid>` 双层模型。
- **世界流体长条**（`assets/avera/textures/block/fluid/`）：
  - 为全部 4 种流体原创绘制 `<fluid>_still.png`（`16×512`，32 帧）与 `<fluid>_flow.png`（`32×1024`，32 帧）及对应 `.mcmeta`。
- **GUI 布局规范**：
  - 全部 10 台机器使用标准 `256×256` RGBA PNG（有效面板 `176×166`，其中魔力升级台可扩展至 `176×192` 以容纳可滚动附魔列表与确认按钮），全部槽位/流体槽/进度条/EU 或 HU 读数条/模式开关/抢夺滑条/附魔选择列表坐标由 `assets-gen/gui_coordinates.json` 唯一定义，并由 `verify_assets.py` 自动校验越界与重叠。
- **资产溯源**：所有新增与衍生资产必须按 `| <path> | new | ... |` 登记在 `assets/SOURCES.md`。
