# Agent 工作指引 — 冒险纪元 / Advera (`avera`)

> 本文件是参与 `Advera` 开发与维护的所有 AI Agent 的权威工程约束。详细产品玩法与数值架构见 [`spec/DESIGN.md`](./spec/DESIGN.md)，规范注册表 ID、API、Mixin 与数据包契约单一事实源见 [`spec/CONTRACTS.md`](./spec/CONTRACTS.md)。

## 1. 项目与生态定位

`main` 仅维护 4.x，3.9.9 保存在 `Legacy`。4.x 的能量与功率均使用 FE 和 FE/t，机电纪元的依赖范围为 `[4.0.0,5.0.0)`。I/O升级仅提升吞吐量，每片乘 4，最多生效 4 片。HU、KU、流体量与加工时长各自计量。

- **冒险纪元 / Advera（`avera`）** 是 **纪元（Era）科技模组生态** 面向探索与战斗模组的工业联动扩展模组（硬前置 **机电纪元 `Machinera` / `mhera 4.x`**）。
- **核心玩法定位**：以 **无机魔力流体（`avera:inorganic_mana`）**、**有机魔力流体（`avera:organic_mana`）** 及经 `Machinera` 化学反应池合成的 **不稳定魔力流体（`avera:unstable_mana`）** 与 **治愈温泉水（`avera:healing_hot_spring`）** 为核心，将原版及四大冒险模组（暮色森林、天境、灾变、冰与火）的怪物生态、掉落物、神器装备与 BOSS 重战流程无缝纳入机电纪元工业体系——涵盖太阳能/热能怪物材料转化、双流体混合共振发电、模具压印/熔铸/组装量产、高压处决台、淬火机专属武器附魔（附术/衰变）、魔力炸药机（不破方块法伤魔力炸弹）及魔力升级台（常规附魔突破上限）。
- **严禁事项**：
  1. **零修改宿主**：严禁修改 `Machinera` 本体源码或将外部 JAR 复制进本仓；外部 `mhera` 五端 JAR 仅存放在仓外只读目录 `../.mhera-libs/`，完全通过 `Machinera 4.x` 公开 API 与 `MachineraExtensionProvider` SPI 对接（**全五端零 Mixin**）。
  2. **外部冒险模组严禁设为前置（纯可选联动）**：全模组唯一必需模组前置仅为 `mhera`；严禁在 `mods.toml` / `neoforge.mods.toml` 中将 `twilightforest`、`aether`、`cataclysm`、`iceandfire` 设为必需前置（`mandatory = true` / `type = "required"`），亦严禁引入其编译期依赖；所有联动必须通过条件配方与运行时注册表存在性静默裁剪实现，未装任何冒险模组时纯靠原版怪物即可正常启动与完整游玩，且默认屏蔽未实装 WIP 物品（如湮灭立方、恐惧女王、黑霜龙等）。
  3. **开源许可与洁净红线**：代码采用 **`LGPL-3.0-only`**（`LICENSE` + `COPYING` + `NOTICE.md`），原创及基于 `Machinera` 模板改绘的游戏美术采用 **`CC BY-SA 4.0`**（`LICENSE-ASSETS` + `assets/SOURCES.md`）；严禁搬运反编译代码、使用 `System.out` 或在仓内残留个人本机路径。

## 2. 纪元（Era）模组生态统一规范表

行文、语言包、百科与文档中禁止将 Mod ID 全大写（如 `MHERA` / `AVERA`），中文写正式中文名，英文写 `TitleCase` 正式英文名（`era` 中 `e` 小写），指代 ID 时写反引号小写 `` `avera` ``：

| 正式中文名 | 正式英文名 | Mod ID | Maven Group / Java 根包名 | 主入口类 (`@Mod`) | 与本仓关系 |
|---|---|---|---|---|---|
| **机电纪元** | **Machinera** | `mhera` | `com.machinera.mhera` | `Machinera` | 硬前置依赖（JAR 置于 `../.mhera-libs/`） |
| **环保纪元** | **Ecolera** | `ecera` | `com.ecolera.ecera` | `Ecolera` | 同生态新能源与巨型工业扩展 |
| **物流纪元** | **Transitera** | `trera` | `com.transitera.trera` | `TransiteraMod` / `TransiteraForgeMod` | 同生态远洋与无人机物流扩展 |
| **经贸纪元** | **Monetera** | `mnera` | `com.monetera.mnera` | `MoneteraMod` / `MoneteraForgeMod` | 同生态宏观经贸与铸币模组 |
| **计算纪元** | **Computera** | `cpera` | `com.computera.cpera` | `Computera` | 同生态计算与自动化模组 |
| **百科纪元** | **Wikiera** | `wikiera` | `com.wikiera` | `WikieraNeoForgeMod` / `WikieraForgeMod` | 自动加载 `assets/avera/era_wiki/`（`order: 60`）与 `EraRecipeProvider` SPI |
| **冒险纪元** | **Advera** | `avera` | `com.advera.avera` | `Advera` | **本仓** |

## 3. 多平台架构与工程规范

- **五端统一构建架构**：
  - **根目录统一多模块工程**（Gradle `9.2.1` + ModDevGradle `2.0.148`）：统一管理 `:common`（纯 **Java 17** 领域模型/状态机/公式，**严禁导入 Minecraft、加载器、Machinera 或 Wikiera 类**，由 `checkCommonImports` 强门禁）、`:test`（JUnit 5 领域单测）、`:forge:1.19.2`（`net.neoforged.moddev.legacyforge` / Forge `43.5.0` / Java 17）、`:forge:1.20.1`（`net.neoforged.moddev.legacyforge` / Forge `47.4.28` / Java 17）及 `:neoforge:1.21.1`（Java 21）、`:neoforge:26.1.2` / `:neoforge:26.2`（Java 25）。
  - **分层代码共享**：Forge 共享代码置于 `src/forge/shared/`（`1.19.2` 与 `1.20.1` 各仅保留薄适配层，通过 `src/forge/platform.gradle` 以只读本地 Ivy 仓库 + `modCompileOnly`/`modLocalRuntime` 消费 `mhera-forge-*-4.0.0.jar` 并由 `reobfJar` 输出 SRG 发行包，全五端零 Mixin）；NeoForge 共享代码分层置于 `src/neoforge/{shared,26.x}/`。
- **跨版本与机制铁律**：
  - 化学反应池配方（不稳定魔力流体、治愈温泉水）必须直接调用 `Machinera 4.x` 公开 API `ChemicalReactionRecipes.registerAddon(...)` 注册，**严禁用 Mixin 侵入化学反应池**；4 种流体均须禁用 2×2 无限水生成，治愈温泉水严禁治疗敌对生物。
  - **五端数据驱动目录边界**：
    - Forge 1.19.2：复数目录（`recipes/`、`loot_tables/`、`tags/{items,blocks,fluids,entity_types,enchantments}/`、`data/forge/`），Java `DamageSource` + Java `Enchantment` 子类，**严禁泄漏 `damage_type/`、`enchantment/`、单数目录或 `data/c/`**。
    - Forge 1.20.1（混合契约）：保留复数目录与 `data/forge/`、`conditions`（`forge:mod_loaded`/`forge:item_exists`），**启用数据驱动 `data/avera/damage_type/*.json` 与 `data/minecraft/tags/damage_type/*.json`**（对应 `AveraDamageSources` 使用 `DamageTypeTags`），附魔仍使用 Java `AveraQuenchEnchantment` 子类（**严禁泄漏 1.21+ `data/avera/enchantment/` 或单数目录**），`pack_format=15`。
    - NeoForge 1.21.1 / 26.x：单数目录（`recipe/`、`loot_table/`、`tags/{item,block,fluid,entity_type,enchantment}/`、`data/c/`）、数据驱动 `damage_type/` 与 `enchantment/`（26.x 额外生成 `assets/avera/items/*.json`），**严禁泄漏复数目录与 `data/forge/`**。
  - 模具压印严禁消耗原物品且必须剥离一切附魔与 NBT/Data Components；高压处决台严禁绕过 BOSS 原生护盾/伤限，流体模式仅按击杀瞬间 `maxHealth` 非线性结算；附术法伤必须使用重入守卫防自触发且避开无敌帧吞伤；衰变 1/2/3 级对应 4 秒凋零 `I / II / IV`（amplifier `0 / 1 / 3`）；不稳定魔力炸弹严禁破坏任何方块且豁免驯服宠物；魔力升级台严禁提升 `avera:arcane_strike`、`avera:decay` 及单级无收益附魔。
  - 修改 `assets-gen/generate_data.py` 或双语/百科后必须运行 `verify_assets.py`；`assets/avera/era_wiki/` 须保持 `zh_cn` 与 `en_us` 词条及锚点 `avera:<entry>#<section>` 100% 对称。
  - 所有可选第三方兼容（JEI/EMI/Jade/WTHIT/TOP/Curios/Wikiera SPI）必须隔离在 `compat/` 包内，非 `compat/` 生产类禁止引用任何可选模组类。
- **代码格式**：全仓启用 Spotless（`googleJavaFormat('1.28.0').aosp()`，4 空格缩进），修改 Java 后务必执行 `./gradlew spotlessApply`。

## 4. 常用构建与验证命令

```bash
# 美术、GUI 坐标、双语、Wikiera 对称性、参考 mhera ID 与五端 Datagen 静态校验
python3 assets-gen/verify_assets.py

# 代码格式化、零平台导入门禁、纯 Java 单测与五端构建（含 Forge 1.19.2 / 1.20.1 reobfJar）
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# 仓内洁净审计与五端生产 JAR 字节码/资源/版本边界审计
python3 tools/ci/audit_jars.py
```

## 5. Release 更新说明规范

撰写 GitHub Release 或版本更新说明时，统一遵循以下写法：

- **固定分类与分条列出**：保留中英双语（`## 中文更新说明`、`## English Release Notes`、`## Artifacts & SHA-256`）。内部按 `### 新功能` / `### 调整优化` / `### 问题修复` / `### 开发优化`（英文对应 `### New features` / `### Changes` / `### Bug fixes` / `### Developer changes`）分类，只保留本次确有改动的分类。每个改动单独分条，同一大主题下可分组缩进；玩家向变动写在前三类，API/SPI、架构与构建改动归入 `开发优化`。
- **双规范去 AI 味**：定稿前依次按 `humanizer` 与 `lieflat-less-ai-tone` 技能规则审查。不给每条加 `**加粗标签**：` 装饰，不用破折号（`—`、`--`）衔接分句，不写“不是……而是……”翻案腔、提示语冒号、空转引出句、翻译腔前置壳或名词化壳子（如“完成了对……的优化”）。严格遵守信息守恒，不编造细节。
- **去掉宣传黑话、不当缩写与甲亢文案**：不使用营销吹捧与包装词（如“商业操作系统”“自主网络架构”“无缝接入”“彻底消除”“官方发行包”等），不使用内部缩写或工程代号（如 `L0`~`L5`、`S2C`、`E2E`、`QA`、`CI`、`SRG`、`JOML`、`RBAC`、PR 编号、`pack_format`、内部路径等），不堆砌单测数量、CI 绿灯数、代码复用率、零报错联调等内部验收流水账。只保留通用术语（`API`、`SPI`、`HUD`、`NBT`、`ID`、`EU`、`FE`、`mB`、`JAR`、`JEI`、`EMI`、`Jade`、`WTHIT`、`TOP`、`SHA-256`）。
- **平实准确**：用玩家和开发者一眼能看懂的平直语句，保留关键数值、兼容性说明与破坏性变更；正文命名遵守生态规范表（中文写正式中文名，英文写 `TitleCase` 正式英文名，ID 用反引号小写）。
