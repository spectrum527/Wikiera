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
| **百科纪元** | **Wikiera** | `wikiera` | `com.wikiera`（待由 `com.erawiki` 迁移） | `assets/wikiera/era_wiki/` |
| **机电纪元** | **Machinera** | `mhera` | `com.machinera.mhera` | `assets/mhera/era_wiki/` |
| **环保纪元** | **Ecolera** | `ecera` | `com.ecolera.ecera` | `assets/ecera/era_wiki/` |
| **物流纪元** | **Transitera** | `trera` | `com.transitera.trera` | `assets/trera/era_wiki/` |
| **经贸纪元** | **Monetera** | `mnera` | `com.monetera.mnera` | `assets/mnera/era_wiki/` |
| **计算纪元** | **Computera** | `cpera` | `com.computera.cpera` | `assets/cpera/era_wiki/` |

## 3. 多平台架构与工程规范

五端在同一 `main` 分支、Gradle `9.2.1` + ModDevGradle `2.0.148` 多模块工程中统一维护：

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
