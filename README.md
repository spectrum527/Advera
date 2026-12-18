<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 冒险纪元 (Advera)</h1>

**简体中文** · [English](README.en.md)

![冒险纪元 (Advera) 项目封面](assets/brand/cover.png)

> `main` 分支仅维护 4.x，3.9.9 保留在 `Legacy` 分支。4.x 需搭配相同 Minecraft 版本与加载器的机电纪元 4.x。升级旧存档前请先备份，仅在副本上迁移。

冒险纪元（Advera，Mod ID：`avera`）是 [机电纪元 (Machinera)](https://github.com/spectrum527/Machinera) 的探索与战斗工业扩展模组，属于纪元（Era）科技模组生态。模组围绕怪物掉落物的魔力流体转化与化工合成构建产线，提供双流体混合发电、治愈温泉水与高压处决台，并支持模具装备复刻与首领重战，同时加入武器淬火、魔力炸弹与附魔升级。

唯一必需前置为机电纪元（`mhera` 4.x）。对暮色森林与天境、灾变与冰与火的联动均通过条件数据包与运行时注册表检查实现；未安装任何冒险模组时，仅凭原版生物与机电纪元即可正常游玩全部机器与产线。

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

请先安装对应 Minecraft 版本的 [机电纪元](https://github.com/spectrum527/Machinera)（`mhera` 4.x），再将对应平台的 `avera` JAR 放入游戏实例的 `mods/` 目录。多人联机时客户端与专服需同时安装。

[3.9.9 历史版本](https://github.com/spectrum527/Advera/releases/tag/v3.9.9) · [设计规格文档](spec/DESIGN.md) · [数据与接口契约](spec/CONTRACTS.md)

| Minecraft | 加载器 | Java | 构建产物 |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | `avera-forge-1.19.2-4.1.0.jar` |
| 1.20.1 | Forge 47.4.28 | 17 | `avera-forge-1.20.1-4.1.0.jar` |
| 1.21.1 | NeoForge 21.1.265 | 21 | `avera-neoforge-1.21.1-4.1.0.jar` |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | `avera-neoforge-26.1.2-4.1.0.jar` |
| 26.2 | NeoForge 26.2.0.95 | 25 | `avera-neoforge-26.2-4.1.0.jar` |

下列联动模组均为按需选装，未安装的模组与对应版本未实装物品会自动隐藏。

| 可选模组 | 命名空间 | 联动范围与版本说明 |
| --- | --- | --- |
| 暮色森林 (The Twilight Forest) | `twilightforest` | 五端支持；材料转化、装备与法杖复刻、限次神器模具及 8 枚首领重战印记 |
| 天境 (The Aether) | `aether` | 支持 1.19.2、1.20.1 与 1.21.1；装备饰品复刻、重力晶化工冶炼、胜利奖章与 3 枚地牢首领重战印记 |
| 灾变 (L_Ender's Cataclysm) | `cataclysm` | 支持 1.19.2、1.20.1 与 1.21.1；首领武器与护手复刻、寻路之眼及祭坛供品合成 |
| 冰与火 (Ice and Fire / CE) | `iceandfire` | 兼容 1.19.2 / 1.20.1 官方版与 1.21.1 社区版；工业冶炼三系龙钢、龙鳞制取龙血瓶与龙族装备复刻 |
| [百科纪元 (Wikiera)](https://github.com/spectrum527/Wikiera) | `wikiera` | 内置中英双语图文百科词条与动态机器配方查询 |
| 辅助与饰品模组 | — | 可选兼容 JEI / EMI、Jade / WTHIT / The One Probe 与 Curios |

## 核心玩法与机器

1. 魔力流体与反应池化工：新增无机魔力流体（`avera:inorganic_mana`）、有机魔力流体（`avera:organic_mana`）、不稳定魔力流体（`avera:unstable_mana`）与治愈温泉水（`avera:healing_hot_spring`）四种流体，均配有流体桶与可堆叠通用流体单元。前期可通过免电的太阳能怪物材料转化机处理掉落物，中期改用接入机电纪元热发生机的热能怪物材料转化机提高转化速率与产率，并在化学反应池、粉碎机、提取机和热力离心机中扩展怪物副产物加工路线。
2. 流体共振发电与高压处决：魔力流体发电机支持单流体运行、无机与有机双流体共振发电，安装环保纪元时还可与天然气混燃。高压处决台对上方区域内的敌对生物周期性放电，豁免玩家与驯服宠物并遵循首领原生护盾与伤限机制，可在收集战利品的掉落物模式与按最大生命值结算魔力流体的流体模式间切换。
3. 模具压印、装备复刻与首领重战：模具机消耗黏土球压印参考物品的洁净模具，不消耗原物品并自动剥离附魔、损耗与自定义数据；普通装备压制无限耐久模具，稀有一次性神器压制限次易碎模具。随后可在熔铸机与组装机中搭配双魔力流体及机电纪元工业零件批量制造装备，或免模具合成首领重战印记、寻路之眼、祭坛供品与龙钢锭。
4. 武器淬火、魔力炸弹与附魔升级：淬火机为近战武器逐级附加专属附魔“附术”（附加穿透护甲的法术伤害）与“衰变”（施加凋零效果）；魔力炸药机将不稳定魔力流体凝结为不破坏方块、不引燃地形且豁免驯服宠物的投掷魔力炸弹；魔力升级台消耗不稳定魔力流体、青金石粉与电能，将常规多级附魔提升至原版等级上限之上。

详细的机器数值、流体发电倍率与配方表见 [设计规格文档](spec/DESIGN.md)，也可在游戏内通过百科纪元（Wikiera）查阅。

## 从源码构建

仓库采用根目录统一 Gradle 9.2.1 + ModDevGradle 五端多模块工程，共用 `src/common` 纯 Java 17 领域逻辑与 `assets-gen/` 多版本资源生成脚本，并在 `src/forge/shared` 和 `src/neoforge/shared` 中分层复用平台代码。

### 编译环境与前置依赖

- JDK：Forge 1.19.2 与 1.20.1 使用 JDK 17，公共核心单测与 NeoForge 1.21.1 使用 JDK 21，NeoForge 26.1.2 与 26.2 使用 JDK 25。
- Python 3（含 Pillow）：用于多版本数据包生成、美术与百科对称性校验以及发行 JAR 静态审计。
- 机电纪元编译依赖：将 [Machinera 4.1.0](https://github.com/spectrum527/Machinera) 的五个平台 JAR 放入仓外只读目录 `../.mhera-libs/`（也可通过 `-Pmhera_libs_dir=<路径>` 或环境变量 `AVERA_MHERA_LIBS_DIR` 指定）。

```text
../.mhera-libs/
├── mhera-forge-1.19.2-4.1.0.jar
├── mhera-forge-1.20.1-4.1.0.jar
├── mhera-neoforge-1.21.1-4.1.0.jar
├── mhera-neoforge-26.1.2-4.1.0.jar
└── mhera-neoforge-26.2-4.1.0.jar
```

### 构建与校验命令

在仓库根目录执行以下命令（Windows 请将 `./gradlew` 替换为 `gradlew.bat`），构建产物输出至各平台模块的 `build/libs/` 目录。

```bash
# 校验纹理、界面坐标、双语词条、百科对称性与五端生成数据
python3 assets-gen/verify_assets.py

# 代码格式化、静态门禁、单元测试与五端构建（含 Forge 1.19.2 / 1.20.1 重混淆打包）
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar

# 审计工作区洁净度与五端发行 JAR 字节码和资源边界
python3 tools/ci/audit_jars.py
```

## 开源协议与声明

本项目由社区独立开发维护，与各可选联动冒险模组权利方无商业或官方隶属关系，仓库不含任何第三方反编译代码、二进制包或闭源素材。

- 源代码采用 `LGPL-3.0-only` 许可（见 [LICENSE](LICENSE) 与 [COPYING](COPYING)）。
- 原创纹理、界面素材及基于机电纪元 `CC BY-SA 4.0` 模板改绘的游戏美术采用 `CC BY-SA 4.0` 许可（见 [LICENSE-ASSETS](LICENSE-ASSETS) 与 [assets/SOURCES.md](assets/SOURCES.md)）。
- 署名与权利声明见 [NOTICE.md](NOTICE.md)。纪元生态各仓库分布在 `spectrum527`、`Alexme9125` 与 `MongolslingoNavy` 三个 GitHub 账号下，均由同一维护团队（Alex9125 / Era Ecosystem）开发维护。
