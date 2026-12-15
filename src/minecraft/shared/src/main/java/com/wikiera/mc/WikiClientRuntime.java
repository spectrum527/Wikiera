package com.wikiera.mc;

import com.wikiera.core.loader.WikiRepository;
import com.wikiera.core.loader.WikiResource;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiMachineRecipe;
import com.wikiera.core.nav.BookmarkStore;
import com.wikiera.core.nav.NavigationHistory;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Singleton client runtime managing the loaded {@link WikiRepository}, global
 * {@link NavigationHistory}, persistent {@link BookmarkStore}, and cross-version recipe lookup.
 */
public final class WikiClientRuntime {

    private static final Logger LOG = LoggerFactory.getLogger(WikiClientRuntime.class);
    private static final WikiClientRuntime INSTANCE = new WikiClientRuntime();

    /** Raw JSON resource discovered by a platform reload listener. */
    public static final class RawResource {
        private final String namespace;
        private final String relativePath;
        private final String json;

        public RawResource(String namespace, String relativePath, String json) {
            this.namespace = namespace;
            this.relativePath = relativePath;
            this.json = json;
        }

        public String namespace() {
            return namespace;
        }

        public String relativePath() {
            return relativePath;
        }

        public String json() {
            return json;
        }
    }

    /** Unified recipe card model combining vanilla recipes and custom machine recipes. */
    public static final class RecipeCardEntry {
        private final VanillaRecipeView vanillaRecipe;
        private final WikiMachineRecipe machineRecipe;

        private RecipeCardEntry(VanillaRecipeView vanillaRecipe, WikiMachineRecipe machineRecipe) {
            this.vanillaRecipe = vanillaRecipe;
            this.machineRecipe = machineRecipe;
        }

        public static RecipeCardEntry ofVanilla(VanillaRecipeView recipe) {
            return new RecipeCardEntry(recipe, null);
        }

        public static RecipeCardEntry ofMachine(WikiMachineRecipe recipe) {
            return new RecipeCardEntry(null, recipe);
        }

        public boolean isVanilla() {
            return vanillaRecipe != null;
        }

        public VanillaRecipeView vanilla() {
            return vanillaRecipe;
        }

        public WikiMachineRecipe machine() {
            return machineRecipe;
        }
    }

    private volatile List<WikiResource> cachedResources = Collections.emptyList();
    private volatile WikiRepository repository = WikiRepository.EMPTY;
    private volatile String loadedLanguage = "";

    private final NavigationHistory history = new NavigationHistory();
    private BookmarkStore bookmarks = new BookmarkStore();
    private boolean bookmarksLoaded = false;

    private boolean sidebarCollapsed = false;
    private boolean bookmarksTabActive = false;

    private WikiClientRuntime() {}

    public static WikiClientRuntime get() {
        return INSTANCE;
    }

    /** Rebuilds the repository from freshly loaded resource-pack JSON files (supports F3+T). */
    public synchronized void reloadFromResources(List<RawResource> rawResources) {
        List<WikiResource> converted = new ArrayList<>();
        if (rawResources != null) {
            for (RawResource raw : rawResources) {
                if (raw == null || raw.namespace() == null || raw.relativePath() == null) {
                    continue;
                }
                try {
                    converted.add(new WikiResource(raw.namespace(), raw.relativePath(), raw.json()));
                } catch (RuntimeException ex) {
                    LOG.warn(
                            "Skipping invalid era_wiki resource {}:{}: {}",
                            raw.namespace(),
                            raw.relativePath(),
                            ex.getMessage());
                }
            }
        }
        rebuildRepository(List.copyOf(converted));
    }

    private synchronized void rebuildRepository(List<WikiResource> resources) {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        String lang = host != null ? host.currentLanguageCode() : WikiRepository.FALLBACK_LANGUAGE;
        try {
            WikiRepository next = WikiRepository.load(
                    resources, lang, modId -> host == null || host.isModLoaded(modId));
            this.cachedResources = resources;
            this.repository = next;
            this.loadedLanguage = lang;
        } catch (RuntimeException | LinkageError | java.util.ServiceConfigurationError failure) {
            LOG.warn("Keeping the previous Wikiera repository after a failed reload", failure);
            return;
        }
        LOG.info(
                "Loaded Wikiera repository for language '{}': {} books",
                lang,
                repository.getBooks().size());
    }

    /** Returns the active {@link WikiRepository}, refreshing on language changes and new provider data. */
    public WikiRepository repository() {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if ((host != null && !loadedLanguage.isEmpty() && !loadedLanguage.equals(host.currentLanguageCode()))
                || repository.providersChanged()) {
            synchronized (this) {
                rebuildRepository(cachedResources);
            }
        }
        return repository;
    }

    public NavigationHistory history() {
        return history;
    }

    public synchronized BookmarkStore bookmarks() {
        if (!bookmarksLoaded) {
            Path file = bookmarksPath();
            if (file != null) {
                try {
                    bookmarks = BookmarkStore.loadFromFile(file);
                    bookmarksLoaded = true;
                } catch (IOException ex) {
                    LOG.warn("Failed to load bookmarks from {}", file, ex);
                }
            }
        }
        return bookmarks;
    }

    public synchronized void saveBookmarks() {
        Path file = bookmarksPath();
        if (file == null || !bookmarksLoaded) {
            return;
        }
        try {
            bookmarks.saveToFile(file);
        } catch (IOException ex) {
            LOG.warn("Failed to save bookmarks to {}", file, ex);
        }
    }

    private Path bookmarksPath() {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host == null || host.configDirectory() == null) {
            return null;
        }
        return host.configDirectory().resolve(WikiConstants.BOOKMARKS_FILE);
    }

    public boolean isSidebarCollapsed() {
        return sidebarCollapsed;
    }

    public void setSidebarCollapsed(boolean collapsed) {
        this.sidebarCollapsed = collapsed;
    }

    public boolean isBookmarksTabActive() {
        return bookmarksTabActive;
    }

    public void setBookmarksTabActive(boolean active) {
        this.bookmarksTabActive = active;
    }

    /** Resolves an item or block ID to its bound wiki anchor string, or {@code null}. */
    public String anchorForItem(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return null;
        }
        Optional<WikiAnchor> found = repository().resolveItemBinding(itemId);
        return found.map(WikiAnchor::toAnchorString).orElse(null);
    }

    /** Opens the Wiki screen, optionally navigating directly to {@code anchorOrNull}. */
    public void openWiki(String anchorOrNull) {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host != null) {
            host.openWikiScreen(anchorOrNull);
        }
    }

    /** Handles sneak-right-click on a world block: opens its bound entry or notifies on action bar. */
    public void openForBlockOrNotify(Player player, Block block) {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host == null || block == null) {
            return;
        }
        String blockId = host.blockIdOf(block);
        String anchor = anchorForItem(blockId);
        if (anchor != null) {
            host.openWikiScreen(anchor);
            return;
        }
        host.showActionBarMessage(
                Component.translatable("message.wikiera.no_entry_for_block", block.getName()));
    }

    /**
     * Handles pressing the Wiki hotkey while hovering an item inside a container screen.
     *
     * @return {@code true} if an entry was found and opened
     */
    public boolean openForHoveredItem(ItemStack stack) {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host == null || stack == null || stack.isEmpty()) {
            return false;
        }
        String itemId = host.itemIdOf(stack);
        String anchor = anchorForItem(itemId);
        if (anchor != null) {
            host.openWikiScreen(anchor);
            return true;
        }
        return false;
    }

    /**
     * Queries all recipes (vanilla crafting/smelting + SPI/embedded machine recipes)
     * producing ({@code usesMode == false}) or consuming ({@code usesMode == true}) {@code itemId}.
     */
    public List<RecipeCardEntry> queryAllRecipes(String itemId, boolean usesMode) {
        if (itemId == null || itemId.isBlank()) {
            return Collections.emptyList();
        }
        List<RecipeCardEntry> combined = new ArrayList<>();
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host != null) {
            for (VanillaRecipeView v : host.queryVanillaRecipes(itemId, usesMode)) {
                combined.add(RecipeCardEntry.ofVanilla(v));
            }
        }
        List<WikiMachineRecipe> machineRecipes =
                usesMode
                        ? repository().getMachineRecipesForInput(itemId)
                        : repository().getMachineRecipesForOutput(itemId);
        for (WikiMachineRecipe mr : machineRecipes) {
            combined.add(RecipeCardEntry.ofMachine(mr));
        }
        return combined;
    }
}
