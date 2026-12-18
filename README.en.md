<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Wikiera (百科纪元)</h1>

<p><a href="README.md">简体中文</a> | <strong>English</strong></p>

![Wikiera project cover](assets/brand/cover.jpg)

> `main` tracks 4.x, and `Legacy` retains 3.9.9.

Wikiera (`wikiera`) is the in-game interactive encyclopedia and engineering handbook mod for the Era tech mod ecosystem (version `4.1.0`). External mods and resource packs can also integrate documentation through its JSON directory format or optional Java SPI.

## Gallery

Click an image to view it at full size.

<table>
  <tr>
    <td align="center">
      <a href="docs/gallery/en/02-power-grid-guide.png"><img src="docs/gallery/en/02-power-grid-guide.png" alt="Power grid guide" width="260"></a><br>
      Power grid guide
    </td>
    <td align="center">
      <a href="docs/gallery/en/03-macerator-entry.png"><img src="docs/gallery/en/03-macerator-entry.png" alt="Macerator entry" width="260"></a><br>
      Macerator entry
    </td>
  </tr>
</table>

## Core features

- Cross-mod discovery: Scans and merges documentation from installed mods and resource packs under `assets/<modid>/era_wiki/` (including `F3+T` reload support), with `required_mod` visibility filtering and `zh_cn` to `en_us` language fallback.
- 11 structured block types: Supports `heading`, `paragraph`, `bullets`, `callout`, `table`, `item_showcase`, `recipe`, `machine_recipe`, `code`, `image`, and `divider`.
- Inline rich text and interactive links: Supports `§<link;ns:entry#section;label>` anchor links, `§<key;key.bind>` dynamic keybind badges, `§<item;ns:id>` inline item icons, and vanilla `§` formatting codes.
- Stable logical anchors and bookmarks: Hyperlinks, back and forward browsing history with scroll restoration, persistent bookmarks, and reverse item bindings all target language-independent logical anchors (`namespace:entry#section`).
- In-game access: Grants the Era Handbook (`wikiera:era_handbook`, also craftable shapelessly from a Book and an Iron Ingot) on first world join, opens via hotkey `H` (including while hovering items in container screens), and jumps to matching block entries on sneak-right-click.
- Optional Java SPI: Discovers `com.wikiera.core.api.EraWikiProvider` (dynamic books and entries) and `com.wikiera.core.api.EraRecipeProvider` (dynamic machine recipes and item usage queries) via `java.util.ServiceLoader`.

## Supported platforms and versions

All five targets are maintained in one Gradle `9.2.1` + ModDevGradle `2.0.148` multi-module workspace.

| Target platform | Loader version | Java version | Gradle subproject |
| --- | --- | --- | --- |
| Minecraft 1.19.2 | Forge `43.5.0` | Java 17 | `:forge:1.19.2` |
| Minecraft 1.20.1 | Forge `47.4.28` | Java 17 | `:forge:1.20.1` |
| Minecraft 1.21.1 | NeoForge `21.1.265` | Java 21 | `:neoforge:1.21.1` |
| Minecraft 26.1.2 | NeoForge `26.1.2.128` | Java 25 | `:neoforge:26.1.2` |
| Minecraft 26.2 | NeoForge `26.2.0.95` | Java 25 | `:neoforge:26.2` |

## Project structure

```text
Wikiera/
├── src/common/             # Pure Java 17 core engine (zero Minecraft/loader imports, verified by :common:check)
│   └── src/main/java/com/wikiera/core/
│       ├── api/            # EraWikiProvider, EraRecipeProvider (Java SPI)
│       ├── loader/         # WikiRepository, WikiJsonLoader, WikiSearchIndex, CategoryNode
│       ├── model/          # WikiAnchor, WikiBook, WikiCategory, WikiEntry, WikiSection, WikiBlock
│       ├── nav/            # NavigationHistory, BookmarkStore
│       └── text/           # RichTextParser, RichTextSegment, TextStyle
├── src/minecraft/shared/   # Java 17 shared Minecraft client rendering and UI interaction layer
├── src/forge/              # Forge 1.19.2 / 1.20.1 platform adapters
├── src/neoforge/           # NeoForge 1.21.1 / 26.1.2 / 26.2 platform adapters
└── docs/
    └── ADDON_INTEGRATION.md # External mod and resource pack integration guide (JSON + Java SPI)
```

## Build and test

```bash
# Run pure-Java core unit tests and zero-platform-import checks
./gradlew :common:check

# Run core unit tests only
./gradlew :common:test

# Build all five targets (including reobfuscated Forge 1.19.2 and 1.20.1 JARs)
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
```

## External mod integration

External mods and modpacks can add handbook entries through JSON resource packs (`assets/<modid>/era_wiki/`) or Java SPI (`com.wikiera.core.api.EraWikiProvider` / `EraRecipeProvider`). Schema definitions and examples are documented in [docs/ADDON_INTEGRATION.md](docs/ADDON_INTEGRATION.md).

## License and notice

- Source code is licensed under [LGPL-3.0-only](LICENSE) (companion GPL-3.0 text in [COPYING](COPYING)).
- Original procedural and hand-drawn game artwork is licensed under [CC BY-SA 4.0](LICENSE-ASSETS).
- Copyright and third-party dependency notices are in [NOTICE.md](NOTICE.md). All Era ecosystem repositories across the `spectrum527`, `Alexme9125`, and `MongolslingoNavy` GitHub accounts are developed and maintained by the same team (Alex9125 / Era Ecosystem).
