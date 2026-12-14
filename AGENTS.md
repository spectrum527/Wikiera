# Agent 工作指引 — 百科纪元 / Wikiera (`wikiera`)

> 本文件是参与 `Wikiera` 开发与重构的所有 AI Agent 的权威工程约束。**一读即开工的分阶段施工计划见 [`REFACTOR-PLAN.md`](./REFACTOR-PLAN.md)**，遗留项审计明细见 [`REFACTOR-REPORT.md`](./REFACTOR-REPORT.md)。

## 1. 项目与生态定位

- **百科纪元 / Wikiera（`wikiera`）** 是面向 **纪元（Era）科技模组生态** 的统一游戏内交互式百科与工程手册引擎，同时支持任意第三方模组与资源包通过 JSON 协议或 Java SPI 零耦合接入。
- **命名拼写铁律**：
  - 本模组正式中文名为 **`百科纪元`**，正式英文名为 **`Wikiera`**（首字母大写 `W`，中间 `e` 小写），Mod ID 为 `wikiera`。禁止在界面、语言包或文档中混用驼峰 `WikiEra` 或倒装 `EraWiki`。
  - **资源包发现目录协议保持不变**：跨模组百科数据目录固定为 `assets/<namespace>/era_wiki/`（因为全生态 6 个模组均已按此协议发布内置百科包）。

## 2. 纪元（Era）模组生态统一规范表

在欢迎页、示例文档与内置词条中引用同生态模组时，拼写必须严格核对下表（严禁再次出现 `Ecocera`、`Transera`、`Monetara` 等拼写错误）：

| 正式中文名 | 正式英文名 | Mod ID | Maven Group / 目标 Java 根包名 | 内置百科路径 |
|---|---|---|---|---|
| **百科纪元** | **Wikiera** | `wikiera` | `com.wikiera` | `assets/wikiera/era_wiki/` |
| **机电纪元** | **Machinera** | `mhera` | `com.machinera.mhera` | `assets/mhera/era_wiki/` |
| **环保纪元** | **Ecolera** | `ecera` | `com.ecolera.ecera` | `assets/ecera/era_wiki/` |
| **物流纪元** | **Transitera** | `trera` | `com.transitera.trera` | `assets/trera/era_wiki/` |
| **经贸纪元** | **Monetera** | `mnera` | `com.monetera.mnera` | `assets/mnera/era_wiki/` |
| **计算纪元** | **Computera** | `cpera` | `com.computera.cpera` | `assets/cpera/era_wiki/` |

## 3. 多平台架构与工程规范

`Legacy` 保留 3.9.9。`main` 仅维护 4.x，机器配方须显式传入能量单位和长整型功率或总额。五端在同一 `main` 分支、Gradle `9.2.1` + ModDevGradle `2.0.148` 多模块工程中统一维护：

- **`:common`**（`src/common/`）：纯 **Java 17** 核心引擎（模型、JSON 加载器、全文检索、导航历史、书签持久化、富文本解析、Java SPI 接口），**零 Minecraft / 加载器依赖**（由 `:common:check` 自动门禁校验）。
- **`src/minecraft/shared/`**：Java 17 五端共用 Minecraft 客户端渲染、蓝图排版与交互控制器。
- **`:forge:1.19.2`**、**`:forge:1.20.1`**（Java 17）、**`:neoforge:1.21.1`**（Java 21）、**`:neoforge:26.1.2`** 与 **`:neoforge:26.2`**（Java 25）：各平台薄适配层。
- **Java SPI 扩展点规范**：根包由 `com.erawiki` 迁移至 `com.wikiera` 后，SPI 服务接口全限定名为 `com.wikiera.core.api.EraWikiProvider` 与 `com.wikiera.core.api.EraRecipeProvider`，须同步更新 `ServiceLoader`、`README*`、`docs/ADDON_INTEGRATION.md` 及 `assets/wikiera/era_wiki/entries/{zh_cn,en_us}/addon_integration.json`。
- **许可证规范**：代码采用 `LGPL-3.0-only`（`LICENSE`），原创程序化/手绘游戏美术采用 `CC BY-SA 4.0`（`LICENSE-ASSETS`，严禁残留 `Machinera` 标题或“重绘美术”字样）。

## 4. 常用构建与验证命令

```bash
# 核心引擎无平台依赖校验与全量单元测试
./gradlew :common:check

# 五端全量编译与打包
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
```

## 5. Release 更新说明规范

撰写 GitHub Release 或版本更新说明时，统一遵循以下写法：

- **固定分类与分条列出**：保留中英双语（`## 中文更新说明`、`## English Release Notes`、`## Artifacts & SHA-256`）。内部按 `### 新功能` / `### 调整优化` / `### 问题修复` / `### 开发优化`（英文对应 `### New features` / `### Changes` / `### Bug fixes` / `### Developer changes`）分类，只保留本次确有改动的分类。每个改动单独分条，同一大主题下可分组缩进；玩家向变动写在前三类，API/SPI、架构与构建改动归入 `开发优化`。
- **双规范去 AI 味**：定稿前依次按 `humanizer` 与 `lieflat-less-ai-tone` 技能规则审查。不给每条加 `**加粗标签**：` 装饰，不用破折号（`—`、`--`）衔接分句，不写“不是……而是……”翻案腔、提示语冒号、空转引出句、翻译腔前置壳或名词化壳子（如“完成了对……的优化”）。严格遵守信息守恒，不编造细节。
- **去掉宣传黑话、不当缩写与甲亢文案**：不使用营销吹捧与包装词（如“商业操作系统”“自主网络架构”“无缝接入”“彻底消除”“官方发行包”等），不使用内部缩写或工程代号（如 `L0`~`L5`、`S2C`、`E2E`、`QA`、`CI`、`SRG`、`JOML`、`RBAC`、PR 编号、`pack_format`、内部路径等），不堆砌单测数量、CI 绿灯数、代码复用率、零报错联调等内部验收流水账。只保留通用术语（`API`、`SPI`、`HUD`、`NBT`、`ID`、`EU`、`FE`、`mB`、`JAR`、`JEI`、`EMI`、`Jade`、`WTHIT`、`TOP`、`SHA-256`）。
- **平实准确**：用玩家和开发者一眼能看懂的平直语句，保留关键数值、兼容性说明与破坏性变更；正文命名遵守生态规范表（中文写正式中文名，英文写 `TitleCase` 正式英文名，ID 用反引号小写）。
