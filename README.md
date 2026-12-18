<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 百科纪元 (Wikiera)</h1>

<p><strong>简体中文</strong> | <a href="README.en.md">English</a></p>

![百科纪元 (Wikiera) 项目封面](assets/brand/cover.jpg)

> `main` 分支维护 4.x，3.9.9 保留在 `Legacy` 分支。

百科纪元（Wikiera，Mod ID：`wikiera`）是纪元（Era）科技模组生态的游戏内交互式百科与工程手册模组（当前版本 `4.1.0`），同时支持第三方模组与资源包通过 JSON 目录协议或 Java SPI 接入。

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

## 核心内容

- 跨模组自动发现：通过 `assets/<modid>/era_wiki/` 资源包目录自动扫描并合并已安装模组的百科分区，支持 `F3+T` 资源重载、`required_mod` 按需显示与 `zh_cn` 到 `en_us` 语言回退。
- 11 类结构化内容块：支持 `heading`、`paragraph`、`bullets`、`callout`、`table`、`item_showcase`、`recipe`、`machine_recipe`、`code`、`image` 与 `divider`。
- 行内富文本与交互跳转：支持 `§<link;ns:entry#section;文本>` 锚点跳转、`§<key;key.bind>` 动态按键提示、`§<item;ns:id>` 行内物品图标引用及原版 `§` 样式代码。
- 逻辑锚点与书签导航：超链接、前进与后退浏览历史、滚动位置记忆、持久化书签与物品反向索引均绑定逻辑锚点 `namespace:entry#section`，切换界面语言后仍指向同一位置。
- 游戏内查阅入口：首次进入世界自动发放《纪元百科全书》（`wikiera:era_handbook`，也可由书与铁锭无序合成）；支持按默认快捷键 `H` 打开百科，或手持书本潜行右键世界方块直达对应词条。
- 可选 Java SPI 扩展：通过 `ServiceLoader` 发现 `com.wikiera.core.api.EraWikiProvider`（动态注入手册与词条）和 `com.wikiera.core.api.EraRecipeProvider`（动态查询机器配方与物品用途）。

## 支持平台与版本

五个目标平台在同一 Gradle `9.2.1` + ModDevGradle `2.0.148` 多模块工程中统一维护。

| 目标平台 | 加载器版本 | Java 版本 | Gradle 子模块 |
| --- | --- | --- | --- |
| Minecraft 1.19.2 | Forge `43.5.0` | Java 17 | `:forge:1.19.2` |
| Minecraft 1.20.1 | Forge `47.4.28` | Java 17 | `:forge:1.20.1` |
| Minecraft 1.21.1 | NeoForge `21.1.265` | Java 21 | `:neoforge:1.21.1` |
| Minecraft 26.1.2 | NeoForge `26.1.2.128` | Java 25 | `:neoforge:26.1.2` |
| Minecraft 26.2 | NeoForge `26.2.0.95` | Java 25 | `:neoforge:26.2` |

## 工程结构

```text
Wikiera/
├── src/common/             # 纯 Java 17 核心引擎（零 Minecraft 与加载器依赖，构建门禁自动校验）
│   └── src/main/java/com/wikiera/core/
│       ├── api/            # EraWikiProvider, EraRecipeProvider (Java SPI)
│       ├── loader/         # WikiRepository, WikiJsonLoader, WikiSearchIndex, CategoryNode
│       ├── model/          # WikiAnchor, WikiBook, WikiCategory, WikiEntry, WikiSection, WikiBlock
│       ├── nav/            # NavigationHistory, BookmarkStore
│       └── text/           # RichTextParser, RichTextSegment, TextStyle
├── src/minecraft/shared/   # Java 17 五端共用客户端界面渲染与交互逻辑
├── src/forge/              # Forge 1.19.2 / 1.20.1 平台适配层
├── src/neoforge/           # NeoForge 1.21.1 / 26.1.2 / 26.2 平台适配层
└── docs/
    └── ADDON_INTEGRATION.md # 第三方模组与资源包接入指南（JSON 协议 + Java SPI）
```

## 构建与测试

```bash
# 运行纯 Java 核心引擎单元测试与零平台依赖检查
./gradlew :common:check

# 仅运行核心单元测试
./gradlew :common:test

# 构建全部五端发行包（含 Forge 1.19.2 / 1.20.1 重混淆打包）
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
```

## 外部模组接入

第三方模组或整合包可通过 JSON 资源包目录（`assets/<modid>/era_wiki/`）或 Java SPI（`com.wikiera.core.api.EraWikiProvider` / `EraRecipeProvider`）接入百科纪元，具体格式与字段定义见 [docs/ADDON_INTEGRATION.md](docs/ADDON_INTEGRATION.md)。

## 开源协议与声明

- 源代码采用 [LGPL-3.0-only](LICENSE) 许可（配套 GPL-3.0 文本见 [COPYING](COPYING)）。
- 原创程序化及手绘游戏美术采用 [CC BY-SA 4.0](LICENSE-ASSETS) 许可。
- 详细版权与第三方依赖说明见 [NOTICE.md](NOTICE.md)。纪元生态各仓库分布在 `spectrum527`、`Alexme9125` 与 `MongolslingoNavy` 三个 GitHub 账号下，均由同一维护团队（Alex9125 / Era Ecosystem）开发维护。
