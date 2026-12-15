<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Wikiera / 百科纪元 (<code>wikiera</code>)</h1>

<p><a href="README.md">简体中文</a> | <strong>English</strong></p>

![Wikiera Cover](assets/brand/cover.jpg)

> `main` tracks 4.x. See `Legacy` for 3.9.9.

An independent, data-driven in-game interactive encyclopedia and engineering handbook engine for the **Era** mod ecosystem (version `4.0.0`), with zero-Java-dependency auto-discovery for external mods and resource packs.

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

## Core Features

- **Unified Cross-Mod Wiki Protocol**: Automatically discovers and merges documentation from any installed mod or resource pack via `assets/<modid>/era_wiki/` (with `F3+T` hot reload), supporting `required_mod` visibility filtering and `zh_cn → en_us` language fallback.
- **11 Structured Content Block Types**: `heading`, `paragraph`, `bullets`, `callout`, `table`, `item_showcase`, `recipe`, `machine_recipe`, `code`, `image`, and `divider`.
- **Inline Rich Text & Interactive Links**: Supports `§<link;ns:entry#section;label>` logical anchor links, `§<key;key.bind>` dynamic keybind badges, `§<item;ns:id>` inline item references, and vanilla `§` formatting codes.
- **Stable Logical Anchors & Unlimited Bookmarks**: All hyperlinks, dual-stack browsing history (Back / Forward with scroll-position restoration), persistent bookmarks, and reverse item lookup bindings use language-independent logical anchors (`namespace:entry#section`).
- **Convenient In-Game Access**:
  - **Item**: Era Handbook (`wikiera:era_handbook`), granted automatically on first world join and craftable shapelessly from a Book + Iron Ingot.
  - **Hotkey**: Default `H` (`key.wikiera.open_wiki`), also works while hovering items in container GUIs.
  - **World Block Lookup**: Sneak + Right-click a world block to query the global `item_bindings` index and jump straight to its wiki entry.
- **Optional Java SPI Extension**: Discovers `com.wikiera.core.api.EraWikiProvider` (dynamic books/entries) and `com.wikiera.core.api.EraRecipeProvider` (dynamic machine recipes and Uses queries) via `java.util.ServiceLoader`.

## Advancements

The Wikiera tab has three advancements. Obtain an Era Handbook, use it while looking into the air for “Page One”, then sneak and use it on a block for “What’s This?”. The keyboard shortcut opens the client interface without using the book.

## Supported Platforms & Versions

All five targets are maintained in a single Gradle `9.2.1` + ModDevGradle `2.0.148` multi-module workspace:

| Target Platform | Loader Version | Java Version | Gradle Subproject |
|---|---|---|---|
| Minecraft 1.19.2 | Forge `43.5.0` | Java 17 | `:forge:1.19.2` |
| Minecraft 1.20.1 | Forge `47.4.28` | Java 17 | `:forge:1.20.1` |
| Minecraft 1.21.1 | NeoForge `21.1.265` | Java 21 | `:neoforge:1.21.1` |
| Minecraft 26.1.2 | NeoForge `26.1.2.128` | Java 25 | `:neoforge:26.1.2` |
| Minecraft 26.2 | NeoForge `26.2.0.95` | Java 25 | `:neoforge:26.2` |

## Project Structure

```text
Wikiera/
├── src/common/             # Pure Java 17 core engine (zero Minecraft/loader imports, verified by :common:check)
│   └── src/main/java/com/wikiera/core/
│       ├── api/            # EraWikiProvider, EraRecipeProvider (Java SPI)
│       ├── loader/         # WikiRepository, WikiJsonLoader, WikiSearchIndex, CategoryNode
│       ├── model/          # WikiAnchor, WikiBook, WikiCategory, WikiEntry, WikiSection, WikiBlock (11 types)
│       ├── nav/            # NavigationHistory (dual-stack), BookmarkStore (JSON persistence)
│       └── text/           # RichTextParser, RichTextSegment, TextStyle
├── src/minecraft/shared/   # Java 17 shared Minecraft client & UI rendering layer
├── src/forge/              # Forge 1.19.2 / 1.20.1 thin adapters
├── src/neoforge/           # NeoForge 1.21.1 / 26.1.2 / 26.2 adapters
└── docs/
    └── ADDON_INTEGRATION.md # External mod integration guide (JSON protocol + Java SPI)
```

## Build & Test

```bash
# Run pure-Java core unit tests and zero-platform-import gate
./gradlew :common:check

# Run core unit tests only
./gradlew :common:test

# Build all five targets and produce the Forge 1.19.2 / 1.20.1 SRG reobfuscated JARs
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
```

## External Mod Integration

See [docs/ADDON_INTEGRATION.md](docs/ADDON_INTEGRATION.md) to integrate your mod's documentation into Wikiera in minutes using either pure JSON resource packs (`assets/<modid>/era_wiki/`) or Java SPI (`com.wikiera.core.api.EraWikiProvider` / `com.wikiera.core.api.EraRecipeProvider`).

## License

- **Source Code**: [LGPL-3.0-only](LICENSE) (companion GPL-3.0 text in [COPYING](COPYING)).
- **Original Game Assets**: [CC BY-SA 4.0](LICENSE-ASSETS).
- See [NOTICE.md](NOTICE.md) for copyright and third-party dependency notices. All Era Ecosystem repositories (hosted across `spectrum527`, `Alexme9125`, and `MongolslingoNavy` on GitHub) are authored and maintained by the same maintainer team (Alex9125 / Era Ecosystem).
