<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 百科纪元 / Wikiera (<code>wikiera</code>)</h1>

<p><strong>简体中文</strong> | <a href="README.en.md">English</a></p>

![百科纪元 (Wikiera) 项目封面](assets/brand/cover.jpg)

> `main` 维护 4.x，3.9.9 源码保留在 `Legacy` 分支。

面向 **纪元（Era）模组生态** 的统一游戏内交互式百科与指南引擎（版本 `4.1.0`），同时支持外部模组与资源包零 Java 依赖自动接入。

## 游戏画廊

中文界面截图启用了 Modern UI；点击图片可查看原图。

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/zh-cn/01-power-grid-guide.png"><img src="docs/gallery/zh-cn/01-power-grid-guide.png" alt="电网指南（Modern UI）" width="260"></a><br>
      电网指南（Modern UI）
    </td>
    <td align="center">
      <a href="docs/gallery/zh-cn/02-macerator-entry.png"><img src="docs/gallery/zh-cn/02-macerator-entry.png" alt="打粉机词条（Modern UI）" width="260"></a><br>
      打粉机词条（Modern UI）
    </td>
    <td align="center">
      <a href="docs/gallery/zh-cn/03-molecular-transformer-entry.png"><img src="docs/gallery/zh-cn/03-molecular-transformer-entry.png" alt="分子重组仪词条（Modern UI）" width="260"></a><br>
      分子重组仪词条（Modern UI）
    </td>
  </tr>
</table>

<details>
<summary>更多截图</summary>

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/zh-cn/04-advera-overview.png"><img src="docs/gallery/zh-cn/04-advera-overview.png" alt="冒险纪元系统总览（Modern UI）" width="260"></a><br>
      冒险纪元系统总览（Modern UI）
    </td>
  </tr>
</table>

</details>

## 核心特性

- **统一跨模组百科架构**：通过 `assets/<modid>/era_wiki/` 资源包协议自动发现并合并所有已安装模组的百科分区（支持 `F3+T` 热重载），内置 `required_mod` 按需显示与 `zh_cn → en_us` 语言回退。
- **丰富的 11 类结构化排版组件**：`heading`、`paragraph`、`bullets`、`callout`、`table`、`item_showcase`、`recipe`、`machine_recipe`、`code`、`image`、`divider`。
- **行内富文本与交互链接**：支持 `§<link;ns:entry#section;文本>` 精准锚点跳转、`§<key;key.bind>` 动态按键徽章、`§<item;ns:id>` 行内物品引用及原版 `§` 样式代码。
- **稳定逻辑锚点与无上限书签**：所有超链接、双栈浏览历史（后退 / 前进 + 滚动位置记忆）、书签与物品反向索引均绑定逻辑锚点 `namespace:entry#section`，切换中英文 100% 不漂移。
- **便捷游戏内入口**：
  - 物品：《纪元百科全书》（`wikiera:era_handbook`），首次进入世界自动发放，也可用 书 + 铁锭 无序合成。
  - 快捷键：默认 `H`（`key.wikiera.open_wiki`）。
  - 潜行右键世界方块：自动查询全局 `item_bindings` 反向索引并直达对应词条。
- **可选 Java SPI 扩展**：通过 `ServiceLoader` 发现 `EraWikiProvider`（动态页面/条目注入）与 `EraRecipeProvider`（动态机器配方与用途查询）。

## 进度

取得《纪元百科全书》后，百科纪元进度页会显示三项进度。手持书本对空气右键，解锁「翻开第一页」。潜行时用书右键方块，解锁「这是什么？」。快捷键只打开客户端界面，不计入书本使用次数。

## 支持的平台与版本

五端在同一套 Gradle `9.2.1` + ModDevGradle `2.0.148` 多模块工程中统一维护：

| 目标平台 | 加载器版本 | Java 版本 | Gradle 子模块 |
|---|---|---|---|
| Minecraft 1.19.2 | Forge `43.5.0` | Java 17 | `:forge:1.19.2` |
| Minecraft 1.20.1 | Forge `47.4.28` | Java 17 | `:forge:1.20.1` |
| Minecraft 1.21.1 | NeoForge `21.1.265` | Java 21 | `:neoforge:1.21.1` |
| Minecraft 26.1.2 | NeoForge `26.1.2.128` | Java 25 | `:neoforge:26.1.2` |
| Minecraft 26.2 | NeoForge `26.2.0.95` | Java 25 | `:neoforge:26.2` |

## 工程结构

```text
Wikiera/
├── src/common/             # 纯 Java 17 核心引擎（零 Minecraft/加载器依赖，CI 自动校验）
│   └── src/main/java/com/wikiera/core/
│       ├── api/            # EraWikiProvider, EraRecipeProvider (Java SPI)
│       ├── loader/         # WikiRepository, WikiJsonLoader, WikiSearchIndex, CategoryNode
│       ├── model/          # WikiAnchor, WikiBook, WikiCategory, WikiEntry, WikiSection, WikiBlock (11 种)
│       ├── nav/            # NavigationHistory (双栈), BookmarkStore (无限书签 JSON 持久化)
│       └── text/           # RichTextParser, RichTextSegment, TextStyle
├── src/minecraft/shared/   # Java 17 五端共用 Minecraft 与 UI 渲染逻辑
├── src/forge/              # Forge 1.19.2 / 1.20.1 薄适配层
├── src/neoforge/           # NeoForge 1.21.1 / 26.1.2 / 26.2 适配层
└── docs/
    └── ADDON_INTEGRATION.md # 外部模组接入指南（JSON 协议 + Java SPI）
```

## 构建与测试

```bash
# 运行纯 Java 核心引擎单元测试与无平台依赖检查
./gradlew :common:check

# 仅运行单元测试
./gradlew :common:test

# 五端全量构建与 Forge 1.19.2 / 1.20.1 重混淆打包
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
```

## 外部模组接入

请参阅 [docs/ADDON_INTEGRATION.md](docs/ADDON_INTEGRATION.md)，了解如何在 5 分钟内通过纯 JSON 资源包或 Java SPI（`com.wikiera.core.api.EraWikiProvider` / `EraRecipeProvider`）将你的模组文档接入百科纪元。

## 许可证

- 源代码采用 [LGPL-3.0-only](LICENSE)（配套 GPL-3.0 文本见 [COPYING](COPYING)）。
- 本项目原创程序化/手绘游戏美术采用 [CC BY-SA 4.0](LICENSE-ASSETS)。
- 详细版权与第三方依赖说明见 [NOTICE.md](NOTICE.md)。纪元（Era）模组生态各仓库（`spectrum527`、`Alexme9125`、`MongolslingoNavy`）均由同一作者与维护团队（Alex9125 / Era Ecosystem）统一维护。
