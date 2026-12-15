package com.wikiera.core.loader;

import static org.junit.jupiter.api.Assertions.*;

import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.api.EraWikiProvider;
import com.wikiera.core.model.LocalizedText;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiBook;
import com.wikiera.core.model.WikiCategory;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import com.wikiera.core.model.WikiSection;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WikiRepositoryTest {

    private static List<WikiResource> sampleResources() {
        return List.of(
                new WikiResource(
                        "wikiera",
                        "book.json",
                        """
                        {
                          "id": "wikiera",
                          "order": 0,
                          "icon": "wikiera:era_handbook",
                          "title": { "zh_cn": "百科纪元", "en_us": "Wikiera" }
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "book.json",
                        """
                        {
                          "id": "mhera",
                          "required_mod": "mhera",
                          "order": 10,
                          "icon": "mhera:wrench",
                          "title": { "zh_cn": "机电纪元", "en_us": "Machinera" }
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "categories/power.json",
                        """
                        {
                          "id": "power",
                          "parent": "",
                          "order": 10,
                          "title": { "zh_cn": "电力系统", "en_us": "Power System" }
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "categories/generators.json",
                        """
                        {
                          "id": "generators",
                          "parent": "power",
                          "order": 20,
                          "title": { "zh_cn": "发电机", "en_us": "Generators" }
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "categories/nuclear.json",
                        """
                        {
                          "id": "nuclear",
                          "parent": "generators",
                          "order": 30,
                          "title": { "zh_cn": "核反应堆", "en_us": "Nuclear" }
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "entries/zh_cn/thermal_gen.json",
                        """
                        {
                          "id": "thermal_gen",
                          "category": "generators",
                          "order": 10,
                          "title": "火力发电机",
                          "summary": "烧煤起步的基础 EU 发电机。",
                          "tags": ["eu", "煤", "generator"],
                          "item_bindings": ["mhera:generator"],
                          "sections": [
                            {
                              "id": "overview",
                              "title": "发电概述",
                              "blocks": [
                                { "type": "paragraph", "text": "输出 10 EU/t，适合前期过渡。" }
                              ]
                            },
                            {
                              "id": "maceration",
                              "title": "配套打粉",
                              "blocks": [
                                {
                                  "type": "machine_recipe",
                                  "machine": "mhera:macerator",
                                  "machine_name": "打粉机",
                                  "inputs": [{ "item": "minecraft:raw_iron", "count": 1 }],
                                  "outputs": [{ "item": "mhera:crushed_iron_ore", "count": 2 }],
                                  "energy_per_tick": 2,
                                  "duration_ticks": 300,
                                  "progress_style": "macerate"
                                }
                              ]
                            }
                          ]
                        }
                        """),
                new WikiResource(
                        "mhera",
                        "entries/en_us/thermal_gen.json",
                        """
                        {
                          "id": "thermal_gen",
                          "category": "generators",
                          "order": 10,
                          "title": "Thermal Generator",
                          "summary": "Basic coal-burning EU generator.",
                          "tags": ["eu", "coal", "generator"],
                          "item_bindings": ["mhera:generator"],
                          "sections": [
                            {
                              "id": "overview",
                              "title": "Overview",
                              "blocks": [
                                { "type": "paragraph", "text": "Outputs 10 EU/t for early progression." }
                              ]
                            }
                          ]
                        }
                        """),
                // Entry only available in en_us to test zh_cn -> en_us fallback
                new WikiResource(
                        "mhera",
                        "entries/en_us/reactor_basics.json",
                        """
                        {
                          "id": "reactor_basics",
                          "category": "nuclear",
                          "order": 5,
                          "title": "Nuclear Reactor Basics",
                          "summary": "High-output uranium power.",
                          "tags": ["nuclear", "uranium"],
                          "item_bindings": ["mhera:nuclear_reactor"],
                          "sections": [
                            {
                              "id": "cooling",
                              "title": "Cooling Vents",
                              "blocks": [
                                { "type": "paragraph", "text": "Use heat vents to prevent meltdown." }
                              ]
                            }
                          ]
                        }
                        """),
                // Unloaded mod book to test required_mod filtering
                new WikiResource(
                        "cpera",
                        "book.json",
                        """
                        {
                          "id": "cpera",
                          "required_mod": "cpera",
                          "order": 50,
                          "title": { "zh_cn": "计算纪元", "en_us": "Computera" }
                        }
                        """),
                new WikiResource(
                        "cpera",
                        "entries/zh_cn/cluster.json",
                        """
                        {
                          "id": "cluster",
                          "title": "算力集群",
                          "item_bindings": ["cpera:computer_rack"],
                          "sections": []
                        }
                        """));
    }

    @Test
    void filtersRequiredModAndResolvesLanguageFallbackAndMultiLevelTree() {
        Set<String> loadedMods = Set.of("wikiera", "mhera");
        WikiRepository repo = WikiRepository.load(
                sampleResources(), "zh_cn", loadedMods::contains, List.of(), List.of());

        // cpera is not loaded -> only wikiera and mhera are active, ordered 0 then 10
        assertEquals(List.of("wikiera", "mhera"), repo.getBooks().stream().map(WikiBook::id).toList());
        assertTrue(repo.getBook("cpera").isEmpty());
        assertTrue(repo.resolveItemBinding("cpera:computer_rack").isEmpty());

        // Language resolution: thermal_gen uses zh_cn; reactor_basics falls back to en_us
        WikiEntry thermal = repo.getEntry("mhera", "thermal_gen").orElseThrow();
        assertEquals("zh_cn", thermal.language());
        assertEquals("火力发电机", thermal.title());

        WikiEntry reactor = repo.getEntry("mhera", "reactor_basics").orElseThrow();
        assertEquals("en_us", reactor.language());
        assertEquals("Nuclear Reactor Basics", reactor.title());

        // 3-level category tree: power -> generators -> nuclear
        List<CategoryNode> roots = repo.getCategoryTree("mhera");
        assertEquals(1, roots.size());
        CategoryNode power = roots.get(0);
        assertEquals("power", power.category().id());
        assertEquals(1, power.children().size());

        CategoryNode generators = power.children().get(0);
        assertEquals("generators", generators.category().id());
        assertEquals(1, generators.entries().size());
        assertEquals("thermal_gen", generators.entries().get(0).id());
        assertEquals(1, generators.children().size());

        CategoryNode nuclear = generators.children().get(0);
        assertEquals("nuclear", nuclear.category().id());
        assertEquals(1, nuclear.entries().size());
        assertEquals("reactor_basics", nuclear.entries().get(0).id());

        // Global item_bindings reverse lookup
        assertEquals(
                WikiAnchor.of("mhera", "thermal_gen"),
                repo.resolveItemBinding("mhera:generator").orElseThrow());
        assertEquals(
                WikiAnchor.of("mhera", "reactor_basics"),
                repo.resolveItemBinding("mhera:nuclear_reactor").orElseThrow());
    }

    @Test
    void ranksSearchResultsBySpecificityAndLinksToMatchedSection() {
        WikiRepository repo = WikiRepository.load(
                sampleResources(), "zh_cn", mod -> true, List.of(), List.of());

        // Exact title match ranks #1
        List<SearchResult> titleHits = repo.search("火力发电机");
        assertFalse(titleHits.isEmpty());
        assertEquals(WikiAnchor.of("mhera", "thermal_gen"), titleHits.get(0).anchor());

        // Body-only match points directly to the matching section anchor
        List<SearchResult> meltdownHits = repo.search("meltdown");
        assertEquals(1, meltdownHits.size());
        assertEquals(
                WikiAnchor.of("mhera", "reactor_basics", "cooling"),
                meltdownHits.get(0).anchor());
        assertEquals("Cooling Vents", meltdownHits.get(0).matchedSectionTitle());

        // Item binding search works across mods
        List<SearchResult> itemHits = repo.search("cpera:computer_rack");
        assertEquals(1, itemHits.size());
        assertEquals(WikiAnchor.of("cpera", "cluster"), itemHits.get(0).anchor());
    }

    @Test
    void mergesSpiWikiProvidersAndRecipeProvidersWithEmbeddedRecipes() {
        EraWikiProvider lowPriority = new EraWikiProvider() {
            @Override
            public int priority() {
                return 1;
            }

            @Override
            public void register(WikiBuilder builder) {
                builder.addBook(new WikiBook(
                        "customera",
                        "",
                        60,
                        "customera:icon",
                        "#10B981",
                        LocalizedText.of("自定义纪元", "CustomEra"),
                        LocalizedText.EMPTY,
                        null));
                builder.addCategory(new WikiCategory(
                        "customera", "basics", "", 1, "", LocalizedText.of("基础", "Basics")));
                builder.addEntry(new WikiEntry(
                        "customera",
                        "intro",
                        "zh_cn",
                        "basics",
                        1,
                        "旧标题",
                        "",
                        "",
                        List.of(),
                        List.of(),
                        List.of()));
            }
        };

        EraWikiProvider highPriority = new EraWikiProvider() {
            @Override
            public int priority() {
                return 10;
            }

            @Override
            public void register(WikiBuilder builder) {
                builder.addEntry(new WikiEntry(
                        "customera",
                        "intro",
                        "zh_cn",
                        "basics",
                        1,
                        "高优先级覆盖标题",
                        "",
                        "",
                        List.of("spi"),
                        List.of("customera:chip"),
                        List.of(new WikiSection("s1", "第一节", List.of(new WikiBlock.Paragraph("SPI 注入成功"))))));
            }
        };

        WikiMachineRecipe spiRecipe = new WikiMachineRecipe(
                "mhera:compressor",
                "压缩机",
                List.of(WikiItemStack.of("mhera:crushed_iron_ore", 1)),
                List.of(WikiItemStack.of("minecraft:iron_ingot", 1)),
                2,
                400,
                "",
                "",
                WikiBlock.ProgressStyle.COMPRESS);

        EraRecipeProvider recipeProvider = new EraRecipeProvider() {
            @Override
            public String id() {
                return "test:recipes";
            }

            @Override
            public List<WikiMachineRecipe> getRecipesForOutput(String itemId) {
                return spiRecipe.produces(itemId) ? List.of(spiRecipe) : List.of();
            }

            @Override
            public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
                return spiRecipe.consumes(itemId) ? List.of(spiRecipe) : List.of();
            }
        };

        WikiRepository repo = WikiRepository.load(
                sampleResources(), "zh_cn", mod -> true, List.of(highPriority, lowPriority), List.of(recipeProvider));

        // High priority SPI provider overrides low priority entry
        WikiEntry intro = repo.getEntry("customera", "intro").orElseThrow();
        assertEquals("高优先级覆盖标题", intro.title());
        assertEquals(WikiAnchor.of("customera", "intro"), repo.resolveItemBinding("customera:chip").orElseThrow());

        // Embedded machine_recipe block is queryable by output and input
        List<WikiMachineRecipe> crushedOutputs = repo.getMachineRecipesForOutput("mhera:crushed_iron_ore");
        assertEquals(1, crushedOutputs.size());
        assertEquals("mhera:macerator", crushedOutputs.get(0).machine());

        // SPI recipe provider is queryable by output and input
        List<WikiMachineRecipe> crushedUses = repo.getMachineRecipesForInput("mhera:crushed_iron_ore");
        assertEquals(1, crushedUses.size());
        assertEquals("mhera:compressor", crushedUses.get(0).machine());
    }

    @Test
    void malformedFilesAndFailingProvidersCannotHideValidBooks() {
        EraWikiProvider brokenPriority = new EraWikiProvider() {
            public int priority() { throw new IllegalArgumentException("bad priority"); }
            public void register(WikiBuilder builder) { fail("must not register"); }
        };
        EraWikiProvider broken = builder -> {
            builder.addBook(WikiJsonLoader.parseBook("partial", "{}"));
            throw new NoClassDefFoundError("optional addon is missing");
        };
        EraWikiProvider healthy = builder -> builder.addBook(WikiJsonLoader.parseBook("healthy", "{}"));
        var badRecipes = new EraRecipeProvider() {
            public String id() { return "bad"; }
            public List<WikiMachineRecipe> getRecipesForOutput(String itemId) {
                throw new IllegalStateException("bad output query");
            }
            public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
                return java.util.Collections.singletonList(null);
            }
        };
        var resources = new java.util.ArrayList<>(sampleResources());
        resources.add(0, new WikiResource("optional", "entries/en_us/bad.json", "{"));
        var repo = WikiRepository.load(resources, "zh_cn", id -> true,
                List.of(brokenPriority, broken, healthy), List.of(badRecipes));
        assertTrue(repo.getBook("healthy").isPresent());
        assertTrue(repo.getBook("partial").isEmpty());
        assertTrue(repo.getBook("mhera").isPresent());
        var recipe = repo.getMachineRecipesForOutput("mhera:crushed_iron_ore").get(0);
        assertEquals("mhera:macerator", recipe.machine());
        assertTrue(repo.getMachineRecipesForInput(recipe.inputs().get(0).item()).contains(recipe));
    }

    @Test
    void resourceNamespaceOwnsBookAndItsReverseBindings() {
        var repo = WikiRepository.load(List.of(
                new WikiResource("owner", "book.json", """
                        {"id":"renamed","landing_entry":"fruit"}
                        """),
                new WikiResource("owner","entries/en_us/fruit.json", """
                        {"item_bindings":["owner:fruit"]}
                        """)), "en_us", id -> true, List.of(), List.of());
        assertEquals(WikiAnchor.of("owner", "fruit"), repo.resolveItemBinding("owner:fruit").orElseThrow());
        assertEquals(WikiAnchor.of("owner", "fruit"), repo.getBook("owner").orElseThrow().landingEntry());
        assertTrue(repo.getBook("renamed").isEmpty());
    }

    @Test
    void dynamicProvidersRefreshOnlyAfterPublication() {
        var generation = new java.util.concurrent.atomic.AtomicLong();
        var provider = new EraWikiProvider() {
            public long contentRevision() { return generation.get(); }
            public void register(WikiBuilder builder) {
                builder.addBook(WikiJsonLoader.parseBook("book" + generation.get(), "{}"));
            }
        };
        var first = WikiRepository.load(List.of(), "en_us", id -> true, List.of(provider), List.of());
        assertFalse(first.providersChanged());
        generation.incrementAndGet();
        assertTrue(first.providersChanged());
        var second = WikiRepository.load(List.of(), "en_us", id -> true, List.of(provider), List.of());
        assertFalse(second.providersChanged());
        assertTrue(second.getBook("book1").isPresent());
        assertTrue(second.getBook("book0").isEmpty());
    }
}
