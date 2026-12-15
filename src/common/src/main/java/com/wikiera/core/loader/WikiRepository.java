package com.wikiera.core.loader;

import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.api.EraWikiProvider;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiBook;
import com.wikiera.core.model.WikiCategory;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiMachineRecipe;
import com.wikiera.core.model.WikiSection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Immutable runtime snapshot of all loaded Wikiera books, category trees, localized entries,
 * item reverse-lookup bindings, machine recipes, and full-text search index.
 *
 * <p>Assembled from resource-pack JSON streams ({@link WikiResource}) merged with optional
 * Java SPI providers ({@link EraWikiProvider}, {@link EraRecipeProvider}).
 */
public final class WikiRepository {
    private static final System.Logger LOG = System.getLogger(WikiRepository.class.getName());

    private record Contribution(EraWikiProvider provider, int priority, long revision) {}

    private final List<Contribution> contributors;
    private final Set<Class<?>> reportedFailures = ConcurrentHashMap.newKeySet();

    /** Default fallback language when the requested language lacks an entry translation. */
    public static final String FALLBACK_LANGUAGE = "en_us";

    /** Empty repository instance. */
    public static final WikiRepository EMPTY =
            load(List.of(), FALLBACK_LANGUAGE, mod -> true, List.of(), List.of());

    private final String language;
    private final List<WikiBook> books;
    private final Map<String, WikiBook> booksById;
    private final Map<String, List<CategoryNode>> categoryTreesByBook;
    private final Map<String, List<WikiEntry>> uncategorizedByBook;
    private final Map<String, List<WikiEntry>> entriesByBook;
    private final Map<String, WikiEntry> entriesByKey;
    private final Map<String, List<WikiAnchor>> itemBindings;
    private final List<WikiMachineRecipe> embeddedMachineRecipes;
    private final List<EraRecipeProvider> recipeProviders;
    private final WikiSearchIndex searchIndex;

    private WikiRepository(
            String language,
            List<WikiBook> books,
            Map<String, WikiBook> booksById,
            Map<String, List<CategoryNode>> categoryTreesByBook,
            Map<String, List<WikiEntry>> uncategorizedByBook,
            Map<String, List<WikiEntry>> entriesByBook,
            Map<String, WikiEntry> entriesByKey,
            Map<String, List<WikiAnchor>> itemBindings,
            List<WikiMachineRecipe> embeddedMachineRecipes,
            List<EraRecipeProvider> recipeProviders,
            List<Contribution> contributors,
            WikiSearchIndex searchIndex) {
        this.contributors = List.copyOf(contributors);
        this.language = language;
        this.books = books;
        this.booksById = booksById;
        this.categoryTreesByBook = categoryTreesByBook;
        this.uncategorizedByBook = uncategorizedByBook;
        this.entriesByBook = entriesByBook;
        this.entriesByKey = entriesByKey;
        this.itemBindings = itemBindings;
        this.embeddedMachineRecipes = embeddedMachineRecipes;
        this.recipeProviders = recipeProviders;
        this.searchIndex = searchIndex;
    }

    /**
     * Loads a {@link WikiRepository} from raw resources and auto-discovered {@link ServiceLoader} SPI providers.
     *
     * @param resources discovered JSON resources across all namespaces
     * @param language preferred Minecraft language code (e.g. {@code zh_cn} or {@code en_us})
     * @param isModLoaded predicate returning {@code true} if a given mod ID is currently loaded
     * @return immutable {@link WikiRepository}
     */
    public static WikiRepository load(
            Collection<WikiResource> resources, String language, Predicate<String> isModLoaded) {
        return load(resources, language, isModLoaded, discover(EraWikiProvider.class), discover(EraRecipeProvider.class));
    }

    private static <T> List<T> discover(Class<T> type) {
        var providers = new ArrayList<T>();
        var iterator = ServiceLoader.load(type).iterator();
        while (true) {
            try {
                if (!iterator.hasNext()) break;
            } catch (ServiceConfigurationError | LinkageError | RuntimeException error) {
                LOG.log(System.Logger.Level.WARNING, "Unable to enumerate " + type.getName(), error);
                break;
            }
            try {
                providers.add(iterator.next());
            } catch (ServiceConfigurationError | LinkageError | RuntimeException error) {
                LOG.log(System.Logger.Level.WARNING, "Skipping invalid service for " + type.getName(), error);
            }
        }
        return providers;
    }

    /** Returns true when a dynamic provider has published new client data since this snapshot. */
    public boolean providersChanged() {
        for (var source : contributors) {
            try {
                if (source.revision() != source.provider().contentRevision()) return true;
            } catch (ServiceConfigurationError | LinkageError | RuntimeException error) {
                reportProviderError(source.provider(), error);
            }
        }
        return false;
    }

    private void reportProviderError(Object provider, Throwable error) {
        if (reportedFailures.add(provider.getClass())) {
            LOG.log(System.Logger.Level.WARNING, "Wikiera provider failed: " + provider.getClass().getName(), error);
        }
    }

    private static final class PendingBook implements EraWikiProvider.WikiBuilder {
        final List<WikiBook> books = new ArrayList<>();
        final List<WikiCategory> categories = new ArrayList<>();
        final List<WikiEntry> entries = new ArrayList<>();

        @Override
        public PendingBook addBook(WikiBook book) {
            books.add(Objects.requireNonNull(book));
            return this;
        }

        @Override
        public PendingBook addCategory(WikiCategory category) {
            categories.add(Objects.requireNonNull(category));
            return this;
        }

        @Override
        public PendingBook addEntry(WikiEntry entry) {
            entries.add(Objects.requireNonNull(entry));
            return this;
        }
    }

    /**
     * Loads a {@link WikiRepository} from raw resources and explicit SPI provider collections.
     *
     * @param resources discovered JSON resources across all namespaces
     * @param language preferred Minecraft language code (e.g. {@code zh_cn} or {@code en_us})
     * @param isModLoaded predicate returning {@code true} if a given mod ID is currently loaded
     * @param wikiProviders optional Java wiki providers
     * @param recipeProviders optional Java machine recipe providers
     * @return immutable {@link WikiRepository}
     */
    public static WikiRepository load(
            Collection<WikiResource> resources,
            String language,
            Predicate<String> isModLoaded,
            Collection<EraWikiProvider> wikiProviders,
            Collection<EraRecipeProvider> recipeProviders) {
        String targetLang = (language == null || language.isBlank())
                ? FALLBACK_LANGUAGE
                : language.trim().toLowerCase(Locale.ROOT);
        Predicate<String> modFilter = isModLoaded == null ? mod -> true : isModLoaded;

        Map<String, WikiBook> rawBooks = new LinkedHashMap<>();
        Map<String, Map<String, WikiCategory>> rawCategories = new LinkedHashMap<>();
        // namespace -> entryId -> (lang -> WikiEntry)
        Map<String, Map<String, Map<String, WikiEntry>>> rawEntries = new LinkedHashMap<>();

        if (resources != null) {
            for (WikiResource res : resources) {
                if (res == null) {
                    continue;
                }
                try {
                    ingestResource(res, rawBooks, rawCategories, rawEntries);
                } catch (RuntimeException error) {
                    LOG.log(System.Logger.Level.WARNING, "Skipping invalid resource assets/"
                            + res.namespace() + "/era_wiki/" + res.relativePath(), error);
                }
            }
        }

        // Read each provider's priority once. Failed contributions cannot partially overwrite a book.
        List<Contribution> sorted = new ArrayList<>();
        if (wikiProviders != null) {
            for (var provider : wikiProviders) {
                if (provider == null) continue;
                try {
                    sorted.add(new Contribution(provider, provider.priority(), provider.contentRevision()));
                } catch (RuntimeException | LinkageError | ServiceConfigurationError error) {
                    LOG.log(System.Logger.Level.WARNING, "Skipping provider " + provider.getClass().getName(), error);
                }
            }
        }
        sorted.sort(Comparator.comparingInt(Contribution::priority));
        List<Contribution> installed = new ArrayList<>();
        for (var source : sorted) {
            var batch = new PendingBook();
            try {
                source.provider().register(batch);
            } catch (RuntimeException | LinkageError | ServiceConfigurationError error) {
                LOG.log(System.Logger.Level.WARNING, "Skipping provider " + source.provider().getClass().getName(), error);
                continue;
            }
            for (var book : batch.books) rawBooks.put(book.id(), book);
            for (var category : batch.categories) {
                rawCategories.computeIfAbsent(category.namespace(), k -> new LinkedHashMap<>())
                        .put(category.id(), category);
            }
            for (var entry : batch.entries) {
                rawEntries.computeIfAbsent(entry.namespace(), k -> new LinkedHashMap<>())
                        .computeIfAbsent(entry.id(), k -> new LinkedHashMap<>())
                        .put(entry.language(), entry);
            }
            installed.add(source);
        }

        // Filter books by required_mod and sort by (order, id)
        List<WikiBook> activeBooks = new ArrayList<>();
        for (WikiBook book : rawBooks.values()) {
            if (!book.requiredMod().isEmpty() && !modFilter.test(book.requiredMod())) {
                continue;
            }
            activeBooks.add(book);
        }
        activeBooks.sort(Comparator.comparingInt(WikiBook::order).thenComparing(WikiBook::id));

        Map<String, WikiBook> booksById = new LinkedHashMap<>();
        Map<String, Integer> bookOrderMap = new HashMap<>();
        for (WikiBook book : activeBooks) {
            booksById.put(book.id(), book);
            bookOrderMap.put(book.id(), book.order());
        }

        // Resolve localized entries per active book, build category trees, bindings, and recipes
        Map<String, List<CategoryNode>> categoryTreesByBook = new LinkedHashMap<>();
        Map<String, List<WikiEntry>> uncategorizedByBook = new LinkedHashMap<>();
        Map<String, List<WikiEntry>> entriesByBook = new LinkedHashMap<>();
        Map<String, WikiEntry> entriesByKey = new LinkedHashMap<>();
        Map<String, List<WikiAnchor>> mutableBindings = new LinkedHashMap<>();
        Set<WikiMachineRecipe> embeddedRecipeSet = new LinkedHashSet<>();
        List<WikiEntry> allResolvedEntries = new ArrayList<>();

        for (WikiBook book : activeBooks) {
            String ns = book.id();
            Map<String, Map<String, WikiEntry>> nsEntryMap = rawEntries.getOrDefault(ns, Map.of());
            List<WikiEntry> resolvedEntries = new ArrayList<>();
            for (Map<String, WikiEntry> langVariants : nsEntryMap.values()) {
                WikiEntry chosen = selectLanguageVariant(langVariants, targetLang);
                if (chosen != null) {
                    resolvedEntries.add(chosen);
                }
            }
            resolvedEntries.sort(Comparator.comparingInt(WikiEntry::order).thenComparing(WikiEntry::id));

            entriesByBook.put(ns, List.copyOf(resolvedEntries));
            allResolvedEntries.addAll(resolvedEntries);
            for (WikiEntry entry : resolvedEntries) {
                entriesByKey.put(entry.anchor().entryKey(), entry);
                for (String itemId : entry.itemBindings()) {
                    String key = itemId.trim().toLowerCase(Locale.ROOT);
                    if (!key.isEmpty()) {
                        List<WikiAnchor> list = mutableBindings.computeIfAbsent(key, k -> new ArrayList<>());
                        if (!list.contains(entry.anchor())) {
                            list.add(entry.anchor());
                        }
                    }
                }
                for (WikiSection section : entry.sections()) {
                    for (WikiBlock block : section.blocks()) {
                        if (block instanceof WikiBlock.MachineRecipe mr) {
                            embeddedRecipeSet.add(mr.toMachineRecipe());
                        }
                    }
                }
            }

            Map<String, WikiCategory> nsCategories = rawCategories.getOrDefault(ns, Map.of());
            List<WikiEntry> uncategorized = new ArrayList<>();
            List<CategoryNode> tree = buildCategoryTree(nsCategories, resolvedEntries, uncategorized);
            categoryTreesByBook.put(ns, tree);
            uncategorizedByBook.put(ns, List.copyOf(uncategorized));
        }

        Map<String, List<WikiAnchor>> frozenBindings = new LinkedHashMap<>();
        for (Map.Entry<String, List<WikiAnchor>> e : mutableBindings.entrySet()) {
            frozenBindings.put(e.getKey(), List.copyOf(e.getValue()));
        }

        List<EraRecipeProvider> frozenRecipeProviders = recipeProviders == null
                ? List.of()
                : recipeProviders.stream().filter(Objects::nonNull).toList();
        WikiSearchIndex searchIndex = new WikiSearchIndex(allResolvedEntries, bookOrderMap);

        return new WikiRepository(
                targetLang,
                List.copyOf(activeBooks),
                Collections.unmodifiableMap(booksById),
                Collections.unmodifiableMap(categoryTreesByBook),
                Collections.unmodifiableMap(uncategorizedByBook),
                Collections.unmodifiableMap(entriesByBook),
                Collections.unmodifiableMap(entriesByKey),
                Collections.unmodifiableMap(frozenBindings),
                List.copyOf(embeddedRecipeSet),
                frozenRecipeProviders,
                installed,
                searchIndex);
    }

    private static void ingestResource(
            WikiResource res,
            Map<String, WikiBook> rawBooks,
            Map<String, Map<String, WikiCategory>> rawCategories,
            Map<String, Map<String, Map<String, WikiEntry>>> rawEntries) {
        String path = res.relativePath();
        if (!path.endsWith(".json")) {
            return;
        }
        String ns = res.namespace();
        if (path.equals("book.json")) {
            WikiBook book = WikiJsonLoader.parseBook(ns, res.content());
            rawBooks.put(book.id(), book);
            return;
        }
        if (path.startsWith("categories/")) {
            String fileName = path.substring("categories/".length());
            if (!fileName.contains("/")) {
                String fallbackId = stripJsonExtension(fileName);
                WikiCategory category = WikiJsonLoader.parseCategory(ns, fallbackId, res.content());
                rawCategories
                        .computeIfAbsent(category.namespace(), k -> new LinkedHashMap<>())
                        .put(category.id(), category);
            }
            return;
        }
        if (path.startsWith("entries/")) {
            String rest = path.substring("entries/".length());
            int slash = rest.indexOf('/');
            if (slash > 0 && slash < rest.length() - 1) {
                String lang = rest.substring(0, slash).toLowerCase(Locale.ROOT);
                String entryFile = rest.substring(slash + 1);
                String fallbackId = stripJsonExtension(entryFile);
                WikiEntry entry = WikiJsonLoader.parseEntry(ns, lang, fallbackId, res.content());
                rawEntries
                        .computeIfAbsent(entry.namespace(), k -> new LinkedHashMap<>())
                        .computeIfAbsent(entry.id(), k -> new LinkedHashMap<>())
                        .put(lang, entry);
            }
        }
    }

    private static String stripJsonExtension(String name) {
        return name.endsWith(".json") ? name.substring(0, name.length() - 5) : name;
    }

    private static WikiEntry selectLanguageVariant(Map<String, WikiEntry> variants, String targetLang) {
        if (variants == null || variants.isEmpty()) {
            return null;
        }
        WikiEntry exact = variants.get(targetLang);
        if (exact != null) {
            return exact;
        }
        WikiEntry fallbackEn = variants.get(FALLBACK_LANGUAGE);
        if (fallbackEn != null) {
            return fallbackEn;
        }
        WikiEntry fallbackZh = variants.get("zh_cn");
        if (fallbackZh != null) {
            return fallbackZh;
        }
        List<String> keys = new ArrayList<>(variants.keySet());
        Collections.sort(keys);
        return variants.get(keys.get(0));
    }

    private static List<CategoryNode> buildCategoryTree(
            Map<String, WikiCategory> categories, List<WikiEntry> entries, List<WikiEntry> uncategorizedOut) {
        Map<String, List<WikiEntry>> entriesByCat = new HashMap<>();
        for (WikiEntry entry : entries) {
            if (entry.category().isEmpty() || !categories.containsKey(entry.category())) {
                uncategorizedOut.add(entry);
            } else {
                entriesByCat.computeIfAbsent(entry.category(), k -> new ArrayList<>()).add(entry);
            }
        }

        // Group child categories by parent; promote missing/cyclic parents to root
        Map<String, List<WikiCategory>> childrenByParent = new HashMap<>();
        List<WikiCategory> roots = new ArrayList<>();
        for (WikiCategory cat : categories.values()) {
            if (cat.isRoot() || !categories.containsKey(cat.parent()) || createsCycle(cat, categories)) {
                roots.add(cat);
            } else {
                childrenByParent.computeIfAbsent(cat.parent(), k -> new ArrayList<>()).add(cat);
            }
        }

        Comparator<WikiCategory> catOrder =
                Comparator.comparingInt(WikiCategory::order).thenComparing(WikiCategory::id);
        roots.sort(catOrder);
        for (List<WikiCategory> list : childrenByParent.values()) {
            list.sort(catOrder);
        }

        List<CategoryNode> result = new ArrayList<>(roots.size());
        Set<String> visited = new HashSet<>();
        for (WikiCategory root : roots) {
            result.add(buildNode(root, childrenByParent, entriesByCat, visited));
        }
        return List.copyOf(result);
    }

    private static boolean createsCycle(WikiCategory start, Map<String, WikiCategory> categories) {
        Set<String> seen = new HashSet<>();
        seen.add(start.id());
        String current = start.parent();
        while (!current.isEmpty() && categories.containsKey(current)) {
            if (!seen.add(current)) {
                return true;
            }
            current = categories.get(current).parent();
        }
        return false;
    }

    private static CategoryNode buildNode(
            WikiCategory cat,
            Map<String, List<WikiCategory>> childrenByParent,
            Map<String, List<WikiEntry>> entriesByCat,
            Set<String> visited) {
        visited.add(cat.id());
        List<CategoryNode> childNodes = new ArrayList<>();
        for (WikiCategory child : childrenByParent.getOrDefault(cat.id(), List.of())) {
            if (!visited.contains(child.id())) {
                childNodes.add(buildNode(child, childrenByParent, entriesByCat, visited));
            }
        }
        List<WikiEntry> catEntries = entriesByCat.getOrDefault(cat.id(), List.of());
        return new CategoryNode(cat, childNodes, catEntries);
    }

    /** Returns the active language code this repository was resolved for. */
    public String getLanguage() {
        return language;
    }

    /** Returns all active books sorted by {@link WikiBook#order()} then ID. */
    public List<WikiBook> getBooks() {
        return books;
    }

    /** Looks up a book by its namespace/ID. */
    public Optional<WikiBook> getBook(String namespace) {
        if (namespace == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(booksById.get(namespace.trim().toLowerCase(Locale.ROOT)));
    }

    /** Returns the root category tree nodes for the given book namespace. */
    public List<CategoryNode> getCategoryTree(String namespace) {
        if (namespace == null) {
            return List.of();
        }
        return categoryTreesByBook.getOrDefault(namespace.trim().toLowerCase(Locale.ROOT), List.of());
    }

    /** Returns entries in a book that do not belong to any defined category. */
    public List<WikiEntry> getUncategorizedEntries(String namespace) {
        if (namespace == null) {
            return List.of();
        }
        return uncategorizedByBook.getOrDefault(namespace.trim().toLowerCase(Locale.ROOT), List.of());
    }

    /** Returns all resolved entries belonging to the given book namespace. */
    public List<WikiEntry> getEntries(String namespace) {
        if (namespace == null) {
            return List.of();
        }
        return entriesByBook.getOrDefault(namespace.trim().toLowerCase(Locale.ROOT), List.of());
    }

    /** Looks up a wiki entry by its logical anchor (ignoring any section suffix). */
    public Optional<WikiEntry> getEntry(WikiAnchor anchor) {
        if (anchor == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(entriesByKey.get(anchor.entryKey()));
    }

    /** Looks up a wiki entry by namespace and entry ID. */
    public Optional<WikiEntry> getEntry(String namespace, String entryId) {
        return WikiAnchor.tryParse(entryId, namespace).flatMap(this::getEntry);
    }

    /**
     * Resolves the primary wiki anchor bound to an item or block ID via {@code item_bindings}.
     *
     * @param itemId item/block registry ID (e.g. {@code mhera:generator})
     * @return highest-priority bound anchor, or empty if unbound
     */
    public Optional<WikiAnchor> resolveItemBinding(String itemId) {
        List<WikiAnchor> all = resolveAllItemBindings(itemId);
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(0));
    }

    /** Returns all wiki anchors bound to the given item or block ID, in book/entry priority order. */
    public List<WikiAnchor> resolveAllItemBindings(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        return itemBindings.getOrDefault(itemId.trim().toLowerCase(Locale.ROOT), List.of());
    }

    /** Returns the full-text search index for this repository. */
    public WikiSearchIndex getSearchIndex() {
        return searchIndex;
    }

    /** Convenience method delegating to {@link WikiSearchIndex#search(String)}. */
    public List<SearchResult> search(String query) {
        return searchIndex.search(query);
    }

    /**
     * Returns all machine recipes producing {@code itemId}, merging {@link EraRecipeProvider} SPI
     * results with {@code machine_recipe} blocks embedded in loaded wiki entries.
     */
    public List<WikiMachineRecipe> getMachineRecipesForOutput(String itemId) {
        return machineRecipes(itemId, true);
    }

    /** Returns all machine recipes consuming the given item, including embedded recipes. */
    public List<WikiMachineRecipe> getMachineRecipesForInput(String itemId) {
        return machineRecipes(itemId, false);
    }

    private List<WikiMachineRecipe> machineRecipes(String itemId, boolean output) {
        if (itemId == null || itemId.isBlank()) return List.of();
        Set<WikiMachineRecipe> merged = new LinkedHashSet<>();
        for (EraRecipeProvider provider : recipeProviders) {
            try {
                var provided = output ? provider.getRecipesForOutput(itemId) : provider.getRecipesForInput(itemId);
                if (provided != null) merged.addAll(List.copyOf(provided));
            } catch (RuntimeException | LinkageError | ServiceConfigurationError error) {
                reportProviderError(provider, error);
            }
        }
        for (WikiMachineRecipe recipe : embeddedMachineRecipes) {
            if (output ? recipe.produces(itemId) : recipe.consumes(itemId)) merged.add(recipe);
        }
        return List.copyOf(merged);
    }
}
