# 外部模组接入指南（Addon Integration Guide）

百科纪元（`wikiera`）提供 **两种零强依赖的接入方式**：

1. **资源包 JSON 自动发现（推荐）**：只需在你的模组资源目录下放入 JSON 文件，**无需任何 Java 依赖或编译期耦合**，玩家按 `F3+T` 即可热重载生效。
2. **Java SPI 动态扩展（可选）**：当你需要运行时动态生成词条或将自定义机器配方接入百科的“查配方 / 查用途”视图时，通过 `java.util.ServiceLoader` 注册实现即可。

---

## 方式一：资源包 JSON 自动发现协议

在你的模组（或资源包）的 `assets/<modid>/era_wiki/` 目录下按如下结构组织文件：

```text
assets/<modid>/era_wiki/
├── book.json                     # 必选：本模组的百科分区元数据
├── categories/
│   └── <category_id>.json        # 分类定义（支持通过 parent 构建多级目录树）
└── entries/
    ├── zh_cn/
    │   └── <entry_id>.json       # 简体中文词条
    └── en_us/
        └── <entry_id>.json       # 英文词条（当前语言缺失时自动回退至 en_us）
```

### 1. `book.json`（百科分区）

```json
{
  "id": "myaddon",
  "required_mod": "myaddon",
  "order": 100,
  "icon": "myaddon:guide_icon",
  "accent_color": "#38BDF8",
  "title": {
    "zh_cn": "我的扩展纪元",
    "en_us": "My Addon Era"
  },
  "subtitle": {
    "zh_cn": "简短副标题描述",
    "en_us": "Short subtitle description"
  },
  "landing_entry": "myaddon:getting_started"
}
```

- `required_mod`（可选）：填写后仅在对应 modId 已加载时显示此分区；省略则始终显示。
- `order`（可选，默认 `100`）：排序值越小越靠前。纪元官方保留区间：`wikiera=0`, `mhera=10`, `ecera=20`, `trera=30`, `mnera=40`, `cpera=50`。

### 2. `categories/<category_id>.json`（多级分类）

```json
{
  "id": "power",
  "parent": "",
  "order": 10,
  "icon": "myaddon:generator",
  "title": {
    "zh_cn": "电力系统",
    "en_us": "Power System"
  }
}
```

- `parent` 留空表示顶级分类；填写同命名空间下的其他 `category_id` 即可形成任意深度的子分类树。

### 3. `entries/<lang>/<entry_id>.json`（词条正文）

```json
{
  "id": "getting_started",
  "category": "power",
  "order": 10,
  "title": "快速起步",
  "summary": "从零搭建第一套设备。",
  "icon": "myaddon:generator",
  "tags": ["guide", "power", "起步"],
  "item_bindings": [
    "myaddon:generator",
    "myaddon:cable"
  ],
  "sections": [
    {
      "id": "overview",
      "title": "基础概述",
      "blocks": [
        {
          "type": "paragraph",
          "text": "参阅 §<link;myaddon:machines#macerator;打粉机> 章节，按 §<key;key.wikiera.open_wiki> 随时呼出百科，右键查看 §<item;myaddon:generator>。"
        }
      ]
    }
  ]
}
```

- **`item_bindings`**：填入物品或方块 ID 后，玩家在世界中 **潜行右键对应方块** 或在配方/展示区点击该物品时，将自动跳转到此词条。
- **稳定逻辑锚点**：所有超链接、书签、历史记录均采用 `<namespace>:<entry_id>` 或 `<namespace>:<entry_id>#<section_id>`，切换语言绝不漂移。

### 4. 支持的 11 种 Block 类型

| `type` | 说明 | 关键字段 |
|---|---|---|
| `heading` | 分节内子标题 | `level` (1..3), `text` |
| `paragraph` | 富文本段落 | `text`（支持 `§<link;target;label>`、`§<key;bind>`、`§<item;id>` 与 `§` 颜色/格式） |
| `bullets` | 无序列表 | `items`: `string[]`（每项支持行内富文本） |
| `callout` | 提示/警告框 | `style` (`info`/`tip`/`warning`/`danger`), `title`, `text` |
| `table` | 参数对比表 | `headers`: `string[]`, `rows`: `string[][]` |
| `item_showcase` | 物品展示卡片 | `title`, `items`: `[{ item, label, target? }]` |
| `recipe` | 原版合成/熔炼视图 | `item`, `title`（自动从客户端 `RecipeManager` 读取并支持查配方/查用途） |
| `machine_recipe` | 自定义机器加工配方 | `machine`, `machine_name`, `inputs`, `outputs`, `energy_unit`, `energy_per_tick`, `total_energy`, `duration_ticks`, `fluid_input`, `fluid_output`, `progress_style` (`arrow`/`macerate`/`compress`/`extract`/`smelt`/`energy`) |
| `code` | 代码块 | `language`, `title`, `lines`: `string[]` |
| `image` | 纹理插图 | `texture`, `width`, `height`, `caption` |
| `divider` | 水平分割线 | 无额外字段 |

4.x 机器配方用 `energy_unit` 指定 FE、HU 或 KU。固定功率填 `energy_per_tick` 和 `duration_ticks`，按次收费只填 `total_energy`。两种费用同时出现时，总额必须与功率乘时长一致。金额和功率均为非负 64 位整数，时长为非负 32 位整数。旧格式只允许不带单位的 32 位功率，仍按 EU 显示。

Java 扩展在原有参数后加单位，按次费用可再加一个长整数。用 `energyPerTickLong()` 和 `totalEnergy()` 读取原值。保留的九参数构造器沿用 EU，旧 `energyPerTick()` 最多返回 `Integer.MAX_VALUE`。

词条中声明的 `machine_recipe` 块不仅会在当前页面渲染，还会自动被 `WikiRepository` 索引进全局机器配方表，供其他页面的“查配方 / 查用途”直接查询！

---

## 方式二：Java SPI 可选扩展（`com.wikiera.core.api`）

若你的模组需要在运行时动态注册页面或提供程序化机器配方，可将 `wikiera` 的 `:common` 作为 `compileOnly` 依赖，并实现以下 SPI 接口：

### 1. 动态注册百科内容：`EraWikiProvider`

资源包的 `book.json` 使用所在目录的命名空间作为书籍 ID。若 `id` 与目录不一致，加载器记录警告并以目录为准。损坏的文件会单独跳过。一个提供者注册失败时，本次提交的词条不会覆盖其他来源。

目录随服务器数据变化的附属可覆盖 `contentRevision()`，在客户端成功替换数据后返回新的版本号。此方法会在查询百科时调用，应只读取内存中的版本。静态目录使用默认值 0。切换服务器后也要区分两次会话中序号相同的目录。

下面的示例实现 `com.wikiera.core.api.EraWikiProvider`。

```java
package com.example.myaddon.wiki;

import com.wikiera.core.api.EraWikiProvider;
import com.wikiera.core.model.*;
import java.util.List;

public final class MyAddonWikiProvider implements EraWikiProvider {

    @Override
    public int priority() {
        return 10; // 高优先级可覆盖低优先级或 JSON 同 ID 词条
    }

    @Override
    public void register(WikiBuilder builder) {
        builder.addBook(new WikiBook(
                "myaddon",
                "myaddon",
                100,
                "myaddon:icon",
                "#10B981",
                LocalizedText.of("我的扩展", "My Addon"),
                LocalizedText.of("动态生成的百科", "Dynamically generated wiki"),
                WikiAnchor.of("myaddon", "dynamic_intro")));

        builder.addEntry(new WikiEntry(
                "myaddon",
                "dynamic_intro",
                "zh_cn",
                "",
                1,
                "动态词条",
                "由 Java SPI 注入。",
                "myaddon:icon",
                List.of("dynamic"),
                List.of("myaddon:icon"),
                List.of(new WikiSection(
                        "main",
                        "说明",
                        List.of(new WikiBlock.Paragraph("此页面由 EraWikiProvider 在运行时动态注册。"))))));
    }
}
```

在 `src/main/resources/META-INF/services/com.wikiera.core.api.EraWikiProvider` 中注册实现类全名：

```text
com.example.myaddon.wiki.MyAddonWikiProvider
```

### 2. 动态提供机器配方：`EraRecipeProvider`

实现 `com.wikiera.core.api.EraRecipeProvider`：

```java
package com.example.myaddon.wiki;

import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.List;

public final class MyAddonRecipeProvider implements EraRecipeProvider {

    private static final List<WikiMachineRecipe> RECIPES = List.of(
            new WikiMachineRecipe(
                    "myaddon:crusher",
                    "粉碎机",
                    List.of(WikiItemStack.of("minecraft:cobblestone", 1)),
                    List.of(WikiItemStack.of("minecraft:gravel", 1)),
                    16L,
                    200,
                    "",
                    "",
                    WikiBlock.ProgressStyle.MACERATE, "FE"));

    @Override
    public String id() {
        return "myaddon:machines";
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForOutput(String itemId) {
        return RECIPES.stream().filter(r -> r.produces(itemId)).toList();
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
        return RECIPES.stream().filter(r -> r.consumes(itemId)).toList();
    }
}
```

并在 `src/main/resources/META-INF/services/com.wikiera.core.api.EraRecipeProvider` 中注册：

```text
com.example.myaddon.wiki.MyAddonRecipeProvider
```
