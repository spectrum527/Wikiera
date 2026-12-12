package com.wikiera.mc;

import com.wikiera.core.loader.CategoryNode;
import com.wikiera.core.loader.SearchResult;
import com.wikiera.core.loader.WikiRepository;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiBook;
import com.wikiera.core.model.WikiCategory;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiSection;
import com.wikiera.core.nav.Bookmark;
import com.wikiera.core.nav.BookmarkStore;
import com.wikiera.core.nav.HistoryEntry;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Version-neutral controller for the modern industrial blueprint / engineering manual Wiki screen.
 * Shared across Forge 1.19.2, NeoForge 1.21.1, NeoForge 26.1.2, and NeoForge 26.2.
 */
public final class WikiScreenController {

    private static final class ClickRegion {
        final int x;
        final int y;
        final int w;
        final int h;
        final Runnable action;

        ClickRegion(int x, int y, int w, int h, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.action = action;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final WikiClientRuntime runtime = WikiClientRuntime.get();
    private final String initialAnchorRaw;

    // Responsive layout bounds
    private int screenW = 480;
    private int screenH = 270;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    private static final int BOOK_TABS_H = 22;
    private static final int TOOLBAR_H = 26;
    private static final int TOP_CHROME_H = BOOK_TABS_H + TOOLBAR_H;

    private int sidebarX;
    private int sidebarY;
    private int sidebarW;
    private int sidebarH;
    private int contentX;
    private int contentY;
    private int contentW;
    private int contentH;

    // Search box geometry
    private int searchX;
    private int searchY;
    private int searchW;
    private int searchH = 18;
    private int dropdownX;
    private int dropdownY;
    private int dropdownW;
    private int dropdownH;

    // Navigation & view state
    private String activeBookId = "";
    private WikiAnchor activeAnchor;
    private String pendingScrollToSection;
    private double contentScroll = 0.0;
    private int contentTotalHeight = 0;
    private double sidebarScroll = 0.0;
    private int sidebarTotalHeight = 0;

    // Scrollbar dragging
    private boolean draggingContentScroll = false;
    private boolean draggingSidebarScroll = false;
    private double dragStartY = 0.0;
    private double dragStartScroll = 0.0;

    // Tree expansion state (key: "namespace:categoryId")
    private final Set<String> expandedCategories = new HashSet<>();
    private final Map<String, WikiBlockRenderer.RecipeWidgetState> recipeStates = new HashMap<>();
    private final Map<String, Integer> sectionYOffsets = new HashMap<>();

    // Search state
    private boolean searchFocused = false;
    private String searchQuery = "";
    private List<SearchResult> searchResults = List.of();
    private double searchScroll = 0.0;
    private int searchSelectedIndex = 0;

    // Per-frame interactive regions & deferred tooltips
    private final List<ClickRegion> chromeClicks = new ArrayList<>();
    private final List<ClickRegion> sidebarClicks = new ArrayList<>();
    private final List<ClickRegion> contentClicks = new ArrayList<>();
    private final List<ClickRegion> overlayClicks = new ArrayList<>();

    private List<Component> pendingTooltip;
    private ItemStack pendingTooltipItem;
    private List<Component> pendingTooltipItemExtra;

    public WikiScreenController(String initialAnchorRaw) {
        this.initialAnchorRaw = initialAnchorRaw;
    }

    public void init(int width, int height) {
        this.screenW = Math.max(320, width);
        this.screenH = Math.max(200, height);
        recomputeLayout();
        if (activeAnchor == null) {
            resolveInitialNavigation();
        }
    }

    private void recomputeLayout() {
        int marginX = Math.max(8, Math.min(20, screenW / 24));
        int marginY = Math.max(8, Math.min(16, screenH / 24));
        panelW = Math.min(screenW - marginX * 2, Math.max(340, (int) (screenW * 0.92)));
        panelH = Math.min(screenH - marginY * 2, Math.max(200, (int) (screenH * 0.92)));
        panelX = (screenW - panelW) / 2;
        panelY = (screenH - panelH) / 2;

        boolean collapsed = runtime.isSidebarCollapsed() || panelW < 420;
        sidebarW = collapsed ? 0 : Math.max(136, Math.min(188, (int) (panelW * 0.27)));
        sidebarX = panelX + 6;
        sidebarY = panelY + TOP_CHROME_H + 4;
        sidebarH = Math.max(60, panelH - TOP_CHROME_H - 10);

        contentX = collapsed ? panelX + 6 : sidebarX + sidebarW + 6;
        contentY = sidebarY;
        contentW = Math.max(140, (panelX + panelW - 6) - contentX);
        contentH = sidebarH;

        searchW = Math.max(100, Math.min(176, (int) (panelW * 0.28)));
        searchX = panelX + panelW - 8 - searchW;
        searchY = panelY + BOOK_TABS_H + 4;
        dropdownW = Math.max(searchW, 210);
        dropdownX = Math.max(panelX + 8, searchX + searchW - dropdownW);
        dropdownY = searchY + searchH + 2;
        dropdownH = Math.min(180, Math.max(80, panelH - TOP_CHROME_H - 24));
    }

    private void resolveInitialNavigation() {
        WikiRepository repo = runtime.repository();
        if (initialAnchorRaw != null && !initialAnchorRaw.isBlank()) {
            Optional<WikiAnchor> parsed = WikiAnchor.tryParse(initialAnchorRaw);
            if (parsed.isPresent() && repo.getEntry(parsed.get()).isPresent()) {
                navigateTo(parsed.get(), true);
                return;
            }
        }
        Optional<HistoryEntry> existing = runtime.history().current();
        if (existing.isPresent() && repo.getEntry(existing.get().anchor()).isPresent()) {
            applyHistoryEntry(existing.get());
            return;
        }
        List<WikiBook> books = repo.getBooks();
        if (!books.isEmpty()) {
            openBook(books.get(0));
        }
    }

    private void openBook(WikiBook book) {
        if (book == null) {
            return;
        }
        activeBookId = book.id();
        WikiRepository repo = runtime.repository();
        if (book.landingEntry() != null && repo.getEntry(book.landingEntry()).isPresent()) {
            navigateTo(book.landingEntry(), true);
            return;
        }
        List<WikiEntry> entries = repo.getEntries(book.id());
        if (!entries.isEmpty()) {
            navigateTo(entries.get(0).anchor(), true);
        } else {
            activeAnchor = null;
            contentScroll = 0.0;
        }
    }

    private void navigateTo(WikiAnchor anchor, boolean recordHistory) {
        if (anchor == null) {
            return;
        }
        WikiRepository repo = runtime.repository();
        Optional<WikiEntry> entryOpt = repo.getEntry(anchor);
        if (entryOpt.isEmpty()) {
            return;
        }
        WikiEntry entry = entryOpt.get();
        if (recordHistory) {
            runtime.history().navigate(anchor, contentScroll);
        }
        activeBookId = entry.namespace();
        activeAnchor = anchor;
        contentScroll = 0.0;
        pendingScrollToSection = anchor.hasSection() ? anchor.sectionId() : null;
        expandCategoryPathFor(entry);
        playClick();
    }

    private void applyHistoryEntry(HistoryEntry hist) {
        WikiRepository repo = runtime.repository();
        Optional<WikiEntry> entryOpt = repo.getEntry(hist.anchor());
        if (entryOpt.isEmpty()) {
            return;
        }
        WikiEntry entry = entryOpt.get();
        activeBookId = entry.namespace();
        activeAnchor = hist.anchor();
        contentScroll = hist.scrollOffset();
        pendingScrollToSection = null;
        expandCategoryPathFor(entry);
    }

    private void expandCategoryPathFor(WikiEntry entry) {
        if (entry == null || entry.category().isEmpty()) {
            return;
        }
        List<CategoryNode> roots = runtime.repository().getCategoryTree(entry.namespace());
        expandIfContains(roots, entry.category());
    }

    private boolean expandIfContains(List<CategoryNode> nodes, String targetCatId) {
        for (CategoryNode node : nodes) {
            if (node.category().id().equals(targetCatId)) {
                expandedCategories.add(node.category().fullId());
                return true;
            }
            if (expandIfContains(node.children(), targetCatId)) {
                expandedCategories.add(node.category().fullId());
                return true;
            }
        }
        return false;
    }

    private void playClick() {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        if (host != null) {
            host.playClickSound();
        }
    }

    public boolean isSearchFocused() {
        return searchFocused;
    }

    public void onClose() {
        runtime.history().updateCurrentScroll(contentScroll);
        runtime.saveBookmarks();
    }

    // =========================================================================
    // Rendering
    // =========================================================================

    public void render(WikiCanvas canvas, int mouseX, int mouseY, float partialTick) {
        recomputeLayout();
        chromeClicks.clear();
        sidebarClicks.clear();
        contentClicks.clear();
        overlayClicks.clear();
        pendingTooltip = null;
        pendingTooltipItem = null;
        pendingTooltipItemExtra = null;

        WikiRepository repo = runtime.repository();
        if (activeAnchor == null && !repo.getBooks().isEmpty()) {
            resolveInitialNavigation();
        }
        WikiBook activeBook = repo.getBook(activeBookId).orElse(repo.getBooks().isEmpty() ? null : repo.getBooks().get(0));
        int accentColor = activeBook != null ? (0xFF000000 | activeBook.accentRgb()) : WikiTheme.ACCENT_DEFAULT;

        // 1. Dimmed screen backdrop
        canvas.fill(0, 0, screenW, screenH, WikiTheme.BACKDROP_DIM);

        // 2. Outer industrial steel 9-slice bezel
        canvas.nineSlice(
                WikiConstants.TEX_FRAME,
                panelX,
                panelY,
                panelW,
                panelH,
                WikiTheme.FRAME_OUTER_U,
                0,
                WikiTheme.FRAME_PATCH_SIZE,
                WikiTheme.FRAME_PATCH_BORDER);

        // 3. Top Book Tabs + Toolbar
        renderBookTabs(canvas, repo, activeBook, mouseX, mouseY);
        renderToolbar(canvas, repo, activeBook, accentColor, mouseX, mouseY);

        // 4. Left Collapsible Sidebar
        if (sidebarW > 0) {
            renderSidebar(canvas, repo, activeBook, accentColor, mouseX, mouseY);
        }

        // 5. Right Scrollable Content Area
        renderContentPane(canvas, repo, activeBook, accentColor, mouseX, mouseY);

        // 6. Search Results Dropdown Overlay (on top of sidebar/content, below tooltips)
        if (shouldShowSearchDropdown()) {
            renderSearchDropdown(canvas, accentColor, mouseX, mouseY);
        }

        // 7. Deferred Hover Tooltips (always rendered unclipped on top)
        if (pendingTooltipItem != null && !pendingTooltipItem.isEmpty()) {
            canvas.itemTooltip(pendingTooltipItem, pendingTooltipItemExtra, mouseX, mouseY);
        } else if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
            canvas.tooltip(pendingTooltip, mouseX, mouseY);
        }
    }

    private void renderBookTabs(
            WikiCanvas canvas,
            WikiRepository repo,
            WikiBook activeBook,
            int mouseX,
            int mouseY) {
        int barX = panelX + 4;
        int barY = panelY + 2;
        int barW = panelW - 8;
        canvas.fill(barX, barY, barX + barW, barY + BOOK_TABS_H, WikiTheme.TOPBAR_BG);
        canvas.fill(barX, barY + BOOK_TABS_H - 1, barX + barW, barY + BOOK_TABS_H, WikiTheme.TOPBAR_DIVIDER);

        List<WikiBook> books = repo.getBooks();
        if (books.isEmpty()) {
            canvas.text(
                    Component.translatable("gui.wikiera.title"),
                    barX + 8,
                    barY + 7,
                    0xFFE2E8F0,
                    false);
            return;
        }

        int tx = barX + 4;
        int maxTabW = Math.max(56, Math.min(118, (barW - 12) / Math.max(1, books.size()) - 3));
        WikiPlatformHost host = WikiPlatformHost.Holder.get();

        for (WikiBook book : books) {
            String title = book.resolveTitle(repo.getLanguage());
            int desiredW = Math.min(maxTabW, Math.max(52, 26 + canvas.fontWidth(title) + 10));
            if (tx + desiredW > barX + barW - 4) {
                break;
            }
            boolean isActive = activeBook != null && activeBook.id().equals(book.id());
            boolean hovered = !shouldShowSearchDropdown() && isInside(mouseX, mouseY, tx, barY + 2, desiredW, BOOK_TABS_H - 2);
            int bookAccent = 0xFF000000 | book.accentRgb();

            int bg = isActive ? WikiTheme.FRAME_BG : (hovered ? WikiTheme.BTN_HOVER : 0xFF0E141D);
            canvas.fill(tx, barY + 2, tx + desiredW, barY + BOOK_TABS_H, bg);
            canvas.outline(tx, barY + 2, desiredW, BOOK_TABS_H - 2, isActive ? WikiTheme.FRAME_BORDER : 0xFF1F2B3D);
            if (isActive) {
                canvas.fill(tx + 1, barY + 2, tx + desiredW - 1, barY + 4, bookAccent);
            } else if (hovered) {
                canvas.fill(tx + 1, barY + 2, tx + desiredW - 1, barY + 3, bookAccent);
            }

            ItemStack icon = host != null ? host.resolveItem(book.icon(), 1) : ItemStack.EMPTY;
            int labelX = tx + 6;
            if (!icon.isEmpty()) {
                canvas.item(icon, tx + 4, barY + 4);
                labelX = tx + 22;
            }
            canvas.clippedText(
                    title,
                    labelX,
                    barY + 8,
                    desiredW - (labelX - tx) - 4,
                    isActive ? 0xFFF8FAFC : 0xFF94A3B8,
                    false);

            WikiBook targetBook = book;
            chromeClicks.add(new ClickRegion(tx, barY + 2, desiredW, BOOK_TABS_H - 2, () -> openBook(targetBook)));
            if (hovered) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal(title).withStyle(ChatFormatting.BOLD));
                String sub = book.resolveSubtitle(repo.getLanguage());
                if (!sub.isEmpty()) {
                    tip.add(Component.literal(sub).withStyle(ChatFormatting.GRAY));
                }
                pendingTooltip = tip;
            }
            tx += desiredW + 3;
        }
    }

    private void renderToolbar(
            WikiCanvas canvas,
            WikiRepository repo,
            WikiBook activeBook,
            int accentColor,
            int mouseX,
            int mouseY) {
        int barX = panelX + 4;
        int barY = panelY + BOOK_TABS_H + 1;
        int barW = panelW - 8;
        canvas.fill(barX, barY, barX + barW, barY + TOOLBAR_H, WikiTheme.FRAME_BG);
        canvas.fill(barX, barY + TOOLBAR_H - 1, barX + barW, barY + TOOLBAR_H, WikiTheme.TOPBAR_DIVIDER);

        int bx = barX + 6;
        int by = barY + 4;

        // 1. Sidebar toggle button
        renderToolbarIconButton(
                canvas,
                bx,
                by,
                WikiTheme.ICON_SIDEBAR_U,
                WikiTheme.ROW0_V,
                true,
                !runtime.isSidebarCollapsed(),
                accentColor,
                Component.translatable("gui.wikiera.button.toggle_sidebar"),
                mouseX,
                mouseY,
                () -> {
                    runtime.setSidebarCollapsed(!runtime.isSidebarCollapsed());
                    playClick();
                });
        bx += 21;

        // 2. Back button
        boolean canBack = runtime.history().canGoBack();
        renderToolbarIconButton(
                canvas,
                bx,
                by,
                canBack ? WikiTheme.ICON_BACK_U : WikiTheme.ICON_BACK_DISABLED_U,
                WikiTheme.ROW0_V,
                canBack,
                false,
                accentColor,
                Component.translatable("gui.wikiera.button.back"),
                mouseX,
                mouseY,
                this::goBack);
        bx += 20;

        // 3. Forward button
        boolean canFwd = runtime.history().canGoForward();
        renderToolbarIconButton(
                canvas,
                bx,
                by,
                canFwd ? WikiTheme.ICON_FWD_U : WikiTheme.ICON_FWD_DISABLED_U,
                WikiTheme.ROW0_V,
                canFwd,
                false,
                accentColor,
                Component.translatable("gui.wikiera.button.forward"),
                mouseX,
                mouseY,
                this::goForward);
        bx += 20;

        // 4. Home button
        renderToolbarIconButton(
                canvas,
                bx,
                by,
                WikiTheme.ICON_HOME_U,
                WikiTheme.ROW0_V,
                activeBook != null,
                false,
                accentColor,
                Component.translatable("gui.wikiera.button.home"),
                mouseX,
                mouseY,
                () -> {
                    if (activeBook != null) {
                        openBook(activeBook);
                    }
                });
        bx += 22;

        // 5. Bookmark toggle button (placed left of search box)
        int bmBtnX = searchX - 24;
        boolean isBookmarked =
                activeAnchor != null && runtime.bookmarks().contains(activeAnchor);
        renderToolbarIconButton(
                canvas,
                bmBtnX,
                by,
                isBookmarked ? WikiTheme.ICON_BOOKMARK_FILLED_U : WikiTheme.ICON_BOOKMARK_EMPTY_U,
                WikiTheme.ROW0_V,
                activeAnchor != null,
                isBookmarked,
                accentColor,
                Component.translatable(
                        isBookmarked
                                ? "gui.wikiera.button.bookmark_remove"
                                : "gui.wikiera.button.bookmark_add"),
                mouseX,
                mouseY,
                this::toggleCurrentBookmark);

        // 6. Breadcrumb path between Home and Bookmark button
        int crumbMaxW = bmBtnX - bx - 8;
        if (crumbMaxW > 30) {
            String breadcrumb = buildBreadcrumb(repo, activeBook);
            canvas.clippedText(breadcrumb, bx + 2, by + 5, crumbMaxW, 0xFFCBD5E1, false);
        }

        // 7. Search Input Box
        renderSearchBox(canvas, accentColor, mouseX, mouseY);
    }

    private void renderToolbarIconButton(
            WikiCanvas canvas,
            int x,
            int y,
            int iconU,
            int iconV,
            boolean enabled,
            boolean active,
            int accentColor,
            Component tooltip,
            int mouseX,
            int mouseY,
            Runnable onClick) {
        boolean hovered =
                enabled
                        && !shouldShowSearchDropdown()
                        && isInside(mouseX, mouseY, x, y, 18, 18);
        int bg =
                active
                        ? WikiTheme.BTN_ACTIVE
                        : (hovered ? WikiTheme.BTN_HOVER : WikiTheme.BTN_BG);
        canvas.fill(x, y, x + 18, y + 18, bg);
        canvas.outline(x, y, 18, 18, active ? accentColor : WikiTheme.BTN_BORDER);
        canvas.blitGui(WikiConstants.TEX_WIDGETS, x + 1, y + 1, iconU, iconV, 16, 16);
        if (enabled) {
            chromeClicks.add(new ClickRegion(x, y, 18, 18, onClick));
        }
        if (hovered && tooltip != null) {
            pendingTooltip = List.of(tooltip);
        }
    }

    private void renderSearchBox(WikiCanvas canvas, int accentColor, int mouseX, int mouseY) {
        canvas.fill(searchX, searchY, searchX + searchW, searchY + searchH, WikiTheme.SEARCH_BG);
        canvas.outline(
                searchX,
                searchY,
                searchW,
                searchH,
                searchFocused ? accentColor : WikiTheme.BTN_BORDER);
        canvas.blitGui(
                WikiConstants.TEX_WIDGETS,
                searchX + 1,
                searchY + 1,
                WikiTheme.ICON_SEARCH_U,
                WikiTheme.ROW0_V,
                16,
                16);

        int textX = searchX + 19;
        int clearW = searchQuery.isEmpty() ? 0 : 16;
        int availW = Math.max(10, searchW - 22 - clearW);

        if (searchQuery.isEmpty() && !searchFocused) {
            String placeholder =
                    Component.translatable("gui.wikiera.search.placeholder").getString();
            canvas.clippedText(placeholder, textX, searchY + 5, availW, WikiTheme.SIDEBAR_TEXT_MUTED, false);
        } else {
            String display = searchQuery;
            while (canvas.fontWidth(display) > availW && display.length() > 1) {
                display = display.substring(1);
            }
            canvas.text(display, textX, searchY + 5, 0xFFF8FAFC, false);
            if (searchFocused && ((System.currentTimeMillis() / 500L) % 2L == 0L)) {
                int cx = textX + canvas.fontWidth(display);
                canvas.fill(cx, searchY + 3, cx + 1, searchY + searchH - 3, accentColor);
            }
        }

        if (!searchQuery.isEmpty()) {
            int cx = searchX + searchW - 17;
            int cy = searchY + 1;
            boolean hov = isInside(mouseX, mouseY, cx, cy, 16, 16);
            if (hov) {
                canvas.fill(cx, cy, cx + 16, cy + 16, WikiTheme.BTN_HOVER);
                pendingTooltip = List.of(Component.translatable("gui.wikiera.button.clear_search"));
            }
            canvas.blitGui(
                    WikiConstants.TEX_WIDGETS,
                    cx,
                    cy,
                    WikiTheme.ICON_CLEAR_U,
                    WikiTheme.ROW0_V,
                    16,
                    16);
            chromeClicks.add(
                    new ClickRegion(
                            cx,
                            cy,
                            16,
                            16,
                            () -> {
                                searchQuery = "";
                                updateSearchResults();
                                playClick();
                            }));
        }

        chromeClicks.add(
                new ClickRegion(
                        searchX,
                        searchY,
                        searchW - clearW,
                        searchH,
                        () -> {
                            searchFocused = true;
                            updateSearchResults();
                        }));
    }

    // -------------------------------------------------------------------------
    // Sidebar (Contents Tree + Bookmarks Tab)
    // -------------------------------------------------------------------------
    private void renderSidebar(
            WikiCanvas canvas,
            WikiRepository repo,
            WikiBook activeBook,
            int accentColor,
            int mouseX,
            int mouseY) {
        canvas.nineSlice(
                WikiConstants.TEX_FRAME,
                sidebarX,
                sidebarY,
                sidebarW,
                sidebarH,
                WikiTheme.FRAME_SIDEBAR_U,
                0,
                WikiTheme.FRAME_PATCH_SIZE,
                WikiTheme.FRAME_PATCH_BORDER);

        // Dual tab header: Contents | Bookmarks
        int tabH = 20;
        int halfW = (sidebarW - 4) / 2;
        int tabY = sidebarY + 2;
        boolean bmActive = runtime.isBookmarksTabActive();

        renderSidebarSubTab(
                canvas,
                sidebarX + 2,
                tabY,
                halfW,
                tabH,
                Component.translatable("gui.wikiera.tab.contents").getString(),
                !bmActive,
                accentColor,
                mouseX,
                mouseY,
                () -> {
                    runtime.setBookmarksTabActive(false);
                    sidebarScroll = 0.0;
                    playClick();
                });
        renderSidebarSubTab(
                canvas,
                sidebarX + 2 + halfW,
                tabY,
                sidebarW - 4 - halfW,
                tabH,
                Component.translatable("gui.wikiera.tab.bookmarks").getString(),
                bmActive,
                accentColor,
                mouseX,
                mouseY,
                () -> {
                    runtime.setBookmarksTabActive(true);
                    sidebarScroll = 0.0;
                    playClick();
                });

        int listX = sidebarX + 4;
        int listY = sidebarY + tabH + 4;
        int listW = sidebarW - 12;
        int listH = Math.max(20, sidebarH - tabH - 8);
        boolean mouseInList =
                !shouldShowSearchDropdown() && isInside(mouseX, mouseY, listX, listY, listW, listH);

        canvas.enableScissor(listX, listY, listX + listW, listY + listH);
        int startY = listY - (int) sidebarScroll;
        int curY = startY;

        if (!bmActive) {
            if (activeBook != null) {
                List<CategoryNode> roots = repo.getCategoryTree(activeBook.id());
                for (CategoryNode root : roots) {
                    curY = renderCategoryNode(canvas, repo, root, 0, listX, curY, listW, accentColor, mouseInList, mouseX, mouseY);
                }
                for (WikiEntry uncat : repo.getUncategorizedEntries(activeBook.id())) {
                    curY = renderEntryRow(canvas, uncat, 0, listX, curY, listW, accentColor, mouseInList, mouseX, mouseY);
                }
            }
        } else {
            curY = renderBookmarksList(canvas, repo, listX, curY, listW, accentColor, mouseInList, mouseX, mouseY);
        }

        sidebarTotalHeight = Math.max(0, curY - startY + 8);
        clampSidebarScroll(listH);
        canvas.disableScissor();

        // Sidebar scrollbar
        renderScrollbar(
                canvas,
                sidebarX + sidebarW - 6,
                listY,
                4,
                listH,
                sidebarScroll,
                sidebarTotalHeight);
    }

    private void renderSidebarSubTab(
            WikiCanvas canvas,
            int x,
            int y,
            int w,
            int h,
            String label,
            boolean active,
            int accentColor,
            int mouseX,
            int mouseY,
            Runnable onClick) {
        boolean hovered = !shouldShowSearchDropdown() && isInside(mouseX, mouseY, x, y, w, h);
        canvas.fill(x, y, x + w, y + h, active ? WikiTheme.SIDEBAR_ROW_ACTIVE : (hovered ? WikiTheme.SIDEBAR_ROW_HOVER : 0xFF0E141D));
        if (active) {
            canvas.fill(x, y + h - 2, x + w, y + h, accentColor);
        }
        int tw = Math.min(w - 6, canvas.fontWidth(label));
        canvas.clippedText(label, x + (w - tw) / 2, y + 6, w - 6, active ? 0xFFF8FAFC : WikiTheme.SIDEBAR_TEXT_MUTED, false);
        chromeClicks.add(new ClickRegion(x, y, w, h, onClick));
    }

    private void renderListLabel(
            WikiCanvas canvas, String label, int x, int y, int width, int color, boolean hovered) {
        canvas.clippedText(label, x, y, width, color, false);
        if (hovered && canvas.fontWidth(label) > width) {
            pendingTooltip = List.of(Component.literal(label));
        }
    }

    private int renderCategoryNode(
            WikiCanvas canvas,
            WikiRepository repo,
            CategoryNode node,
            int depth,
            int x,
            int y,
            int width,
            int accentColor,
            boolean mouseInList,
            int mouseX,
            int mouseY) {
        WikiCategory cat = node.category();
        boolean expanded = expandedCategories.contains(cat.fullId());
        int rowH = 18;
        int indent = depth * 10;
        boolean hovered = mouseInList && isInside(mouseX, mouseY, x, y, width, rowH);
        if (hovered) {
            canvas.fill(x, y, x + width, y + rowH, WikiTheme.SIDEBAR_ROW_HOVER);
        }
        canvas.blitGui(
                WikiConstants.TEX_WIDGETS,
                x + indent,
                y + 1,
                expanded ? WikiTheme.ICON_CHEVRON_DOWN_U : WikiTheme.ICON_CHEVRON_RIGHT_U,
                WikiTheme.ROW1_V,
                16,
                16);

        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        ItemStack icon = host != null ? host.resolveItem(cat.icon(), 1) : ItemStack.EMPTY;
        int tx = x + indent + 16;
        if (!icon.isEmpty()) {
            canvas.item(icon, tx, y + 1);
            tx += 18;
        }
        renderListLabel(
                canvas,
                cat.resolveTitle(repo.getLanguage()),
                tx,
                y + 5,
                Math.max(10, x + width - tx - 2),
                0xFFF1F5F9,
                hovered);

        String key = cat.fullId();
        sidebarClicks.add(
                new ClickRegion(
                        x,
                        y,
                        width,
                        rowH,
                        () -> {
                            if (expandedCategories.contains(key)) {
                                expandedCategories.remove(key);
                            } else {
                                expandedCategories.add(key);
                            }
                            playClick();
                        }));

        int curY = y + rowH + 1;
        if (expanded) {
            for (CategoryNode child : node.children()) {
                curY = renderCategoryNode(canvas, repo, child, depth + 1, x, curY, width, accentColor, mouseInList, mouseX, mouseY);
            }
            for (WikiEntry entry : node.entries()) {
                curY = renderEntryRow(canvas, entry, depth + 1, x, curY, width, accentColor, mouseInList, mouseX, mouseY);
            }
        }
        return curY;
    }

    private int renderEntryRow(
            WikiCanvas canvas,
            WikiEntry entry,
            int depth,
            int x,
            int y,
            int width,
            int accentColor,
            boolean mouseInList,
            int mouseX,
            int mouseY) {
        boolean isActive =
                activeAnchor != null && activeAnchor.entryKey().equals(entry.anchor().entryKey());
        int rowH = 18;
        int indent = depth * 10 + 4;
        boolean hovered = mouseInList && isInside(mouseX, mouseY, x, y, width, rowH);
        if (isActive) {
            canvas.fill(x, y, x + width, y + rowH, WikiTheme.SIDEBAR_ROW_ACTIVE);
            canvas.fill(x, y, x + 2, y + rowH, accentColor);
        } else if (hovered) {
            canvas.fill(x, y, x + width, y + rowH, WikiTheme.SIDEBAR_ROW_HOVER);
        }

        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        ItemStack icon = host != null ? host.resolveItem(entry.icon(), 1) : ItemStack.EMPTY;
        int tx = x + indent;
        if (!icon.isEmpty()) {
            canvas.item(icon, tx, y + 1);
            tx += 18;
        }
        renderListLabel(
                canvas,
                entry.title(),
                tx,
                y + 5,
                Math.max(10, x + width - tx - 2),
                isActive ? WikiTheme.SIDEBAR_TEXT_ACTIVE : WikiTheme.SIDEBAR_TEXT,
                hovered);

        sidebarClicks.add(new ClickRegion(x, y, width, rowH, () -> navigateTo(entry.anchor(), true)));
        int curY = y + rowH + 1;

        // Inline section TOC under the active entry
        if (isActive && entry.sections().size() > 1) {
            for (WikiSection sec : entry.sections()) {
                if (sec.title().isEmpty()) {
                    continue;
                }
                int secH = 14;
                boolean secActive = activeAnchor.hasSection() && activeAnchor.sectionId().equals(sec.id());
                boolean secHov = mouseInList && isInside(mouseX, mouseY, x, curY, width, secH);
                if (secHov) {
                    canvas.fill(x + indent + 8, curY, x + width, curY + secH, WikiTheme.SIDEBAR_ROW_HOVER);
                }
                int dotX = x + indent + 12;
                canvas.fill(dotX, curY + 5, dotX + 3, curY + 8, secActive ? accentColor : WikiTheme.SIDEBAR_TEXT_MUTED);
                renderListLabel(
                        canvas,
                        sec.title(),
                        dotX + 6,
                        curY + 3,
                        Math.max(10, x + width - dotX - 8),
                        secActive ? WikiTheme.SIDEBAR_TEXT_ACTIVE : WikiTheme.SIDEBAR_TEXT_MUTED,
                        secHov);
                WikiAnchor secAnchor = entry.sectionAnchor(sec.id());
                sidebarClicks.add(new ClickRegion(x, curY, width, secH, () -> navigateTo(secAnchor, true)));
                curY += secH + 1;
            }
        }
        return curY;
    }

    private int renderBookmarksList(
            WikiCanvas canvas,
            WikiRepository repo,
            int x,
            int y,
            int width,
            int accentColor,
            boolean mouseInList,
            int mouseX,
            int mouseY) {
        List<Bookmark> list = runtime.bookmarks().list();
        if (list.isEmpty()) {
            canvas.clippedText(
                    Component.translatable("gui.wikiera.bookmarks.empty").getString(),
                    x + 4,
                    y + 8,
                    width - 8,
                    WikiTheme.SIDEBAR_TEXT_MUTED,
                    false);
            return y + 28;
        }
        int curY = y;
        for (Bookmark bm : list) {
            int rowH = 20;
            boolean isActive = activeAnchor != null && activeAnchor.equals(bm.anchor());
            boolean hovered = mouseInList && isInside(mouseX, mouseY, x, curY, width - 16, rowH);
            if (isActive) {
                canvas.fill(x, curY, x + width, curY + rowH, WikiTheme.SIDEBAR_ROW_ACTIVE);
            } else if (hovered) {
                canvas.fill(x, curY, x + width, curY + rowH, WikiTheme.SIDEBAR_ROW_HOVER);
            }
            int ribbonColor = 0xFF000000 | bm.color();
            canvas.fill(x, curY + 2, x + 3, curY + rowH - 2, ribbonColor);

            String label = resolveBookmarkLabel(repo, bm);
            renderListLabel(
                    canvas,
                    label,
                    x + 7,
                    curY + 6,
                    Math.max(10, width - 25),
                    isActive ? WikiTheme.SIDEBAR_TEXT_ACTIVE : WikiTheme.SIDEBAR_TEXT,
                    hovered);

            sidebarClicks.add(new ClickRegion(x, curY, width - 16, rowH, () -> navigateTo(bm.anchor(), true)));

            // Remove 'X' button
            int delX = x + width - 15;
            int delY = curY + 2;
            boolean delHov = mouseInList && isInside(mouseX, mouseY, delX, delY, 14, 16);
            if (delHov) {
                canvas.fill(delX, delY, delX + 14, delY + 16, 0xFF7F1D1D);
            }
            canvas.text(
                    "x",
                    delX + 4,
                    delY + 4,
                    delHov ? 0xFFFFFFFF : WikiTheme.SIDEBAR_TEXT_MUTED,
                    false);
            WikiAnchor bmAnchor = bm.anchor();
            sidebarClicks.add(
                    new ClickRegion(
                            delX,
                            delY,
                            14,
                            16,
                            () -> {
                                runtime.bookmarks().remove(bmAnchor);
                                runtime.saveBookmarks();
                                playClick();
                            }));
            curY += rowH + 2;
        }
        return curY;
    }

    // -------------------------------------------------------------------------
    // Right Scrollable Content Pane
    // -------------------------------------------------------------------------
    private void renderContentPane(
            WikiCanvas canvas,
            WikiRepository repo,
            WikiBook activeBook,
            int accentColor,
            int mouseX,
            int mouseY) {
        canvas.nineSlice(
                WikiConstants.TEX_FRAME,
                contentX,
                contentY,
                contentW,
                contentH,
                WikiTheme.FRAME_CONTENT_U,
                0,
                WikiTheme.FRAME_PATCH_SIZE,
                WikiTheme.FRAME_PATCH_BORDER);

        int padX = 12;
        int padY = 8;
        int innerX = contentX + padX;
        int innerY = contentY + padY;
        int innerW = Math.max(80, contentW - padX * 2 - 8);
        int innerH = Math.max(40, contentH - padY * 2);

        boolean mouseInViewport =
                !shouldShowSearchDropdown()
                        && isInside(mouseX, mouseY, contentX + 2, contentY + 2, contentW - 10, contentH - 4);

        Optional<WikiEntry> entryOpt = activeAnchor == null ? Optional.empty() : repo.getEntry(activeAnchor);
        if (entryOpt.isEmpty()) {
            String msg = Component.translatable("gui.wikiera.entry.empty").getString();
            canvas.text(msg, innerX, innerY + 12, WikiTheme.CONTENT_TEXT_MUTED, false);
            contentTotalHeight = 0;
            return;
        }
        WikiEntry entry = entryOpt.get();
        sectionYOffsets.clear();

        canvas.enableScissor(contentX + 3, contentY + 3, contentX + contentW - 9, contentY + contentH - 3);
        int startY = innerY - (int) contentScroll;
        int curY = startY;

        // Entry Header Banner
        curY += renderEntryHeader(canvas, entry, accentColor, innerX, curY, innerW);

        WikiBlockRenderer.Host blockHost =
                new WikiBlockRenderer.Host() {
                    @Override
                    public WikiRepository repository() {
                        return repo;
                    }

                    @Override
                    public String defaultNamespace() {
                        return entry.namespace();
                    }

                    @Override
                    public int accentColor() {
                        return accentColor;
                    }

                    @Override
                    public int mouseX() {
                        return mouseX;
                    }

                    @Override
                    public int mouseY() {
                        return mouseY;
                    }

                    @Override
                    public boolean isMouseInContentViewport() {
                        return mouseInViewport;
                    }

                    @Override
                    public long timeMillis() {
                        return System.currentTimeMillis();
                    }

                    @Override
                    public WikiBlockRenderer.RecipeWidgetState recipeState(String blockKey) {
                        return recipeStates.computeIfAbsent(
                                blockKey, k -> new WikiBlockRenderer.RecipeWidgetState());
                    }

                    @Override
                    public void registerClick(int x, int y, int w, int h, Runnable action) {
                        contentClicks.add(new ClickRegion(x, y, w, h, action));
                    }

                    @Override
                    public void setTooltip(List<Component> lines) {
                        pendingTooltip = lines;
                    }

                    @Override
                    public void setItemTooltip(ItemStack stack, List<Component> extraLines) {
                        pendingTooltipItem = stack;
                        pendingTooltipItemExtra = extraLines;
                    }

                    @Override
                    public void navigateToAnchor(WikiAnchor anchor) {
                        navigateTo(anchor, true);
                    }

                    @Override
                    public void navigateToItem(String itemId, String explicitTarget) {
                        handleItemNavigation(entry.namespace(), itemId, explicitTarget);
                    }
                };

        // Render all sections & blocks
        int sectionIdx = 0;
        for (WikiSection section : entry.sections()) {
            sectionYOffsets.put(section.id(), curY - startY);
            if (!section.title().isEmpty()) {
                curY += 4;
                int titleH =
                        canvas.wrappedHeading(
                                section.title(), innerX + 7, curY + 1, innerW - 7, 1.15F);
                canvas.fill(innerX, curY, innerX + 3, curY + titleH, accentColor);
                curY += titleH;
                canvas.fill(innerX, curY + 2, innerX + innerW, curY + 3, WikiTheme.CONTENT_DIVIDER);
                curY += 8;
            }
            int blockIdx = 0;
            for (WikiBlock block : section.blocks()) {
                String blockKey = entry.anchor().entryKey() + "#" + sectionIdx + ":" + blockIdx;
                curY += WikiBlockRenderer.renderBlock(canvas, blockHost, block, blockKey, innerX, curY, innerW);
                blockIdx++;
            }
            curY += 6;
            sectionIdx++;
        }

        contentTotalHeight = Math.max(0, curY - startY + 16);
        if (pendingScrollToSection != null) {
            Integer targetOff = sectionYOffsets.get(pendingScrollToSection);
            if (targetOff != null) {
                contentScroll = Math.max(0.0, targetOff - 4.0);
            }
            pendingScrollToSection = null;
        }
        clampContentScroll(innerH);
        canvas.disableScissor();

        // Content scrollbar
        renderScrollbar(
                canvas,
                contentX + contentW - 7,
                contentY + 6,
                4,
                contentH - 12,
                contentScroll,
                contentTotalHeight);
    }

    private int renderEntryHeader(
            WikiCanvas canvas,
            WikiEntry entry,
            int accentColor,
            int x,
            int y,
            int width) {
        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        ItemStack icon = host != null ? host.resolveItem(entry.icon(), 1) : ItemStack.EMPTY;
        int tx = x;
        if (!icon.isEmpty()) {
            canvas.blitGui(WikiConstants.TEX_SLOTS, x, y, WikiTheme.SLOT_STD_U, 0, 18, 18);
            canvas.item(icon, x + 1, y + 1);
            tx = x + 24;
        }
        int textW = width - (tx - x);
        int h = 4 + canvas.wrappedHeading(entry.title(), tx, y + 2, textW, 1.3F);
        if (entry.summary().isEmpty()) {
            h += 4;
        } else {
            for (String line : canvas.wrapText(entry.summary(), textW)) {
                canvas.text(line, tx, y + h, WikiTheme.CONTENT_TEXT_MUTED, false);
                h += canvas.lineHeight() + 3;
            }
        }
        canvas.fill(x, y + h, x + width, y + h + 2, accentColor);
        return h + 8;
    }

    // -------------------------------------------------------------------------
    // Search Dropdown Overlay (with scroll-offset exact hit testing)
    // -------------------------------------------------------------------------
    private boolean shouldShowSearchDropdown() {
        return searchFocused && !searchQuery.isBlank();
    }

    private void renderSearchDropdown(WikiCanvas canvas, int accentColor, int mouseX, int mouseY) {
        int headerH = 16;
        int rowH = 26;
        int totalRowsH = searchResults.size() * rowH;
        int bodyH = Math.min(dropdownH - headerH, Math.max(28, totalRowsH + 6));
        int totalH = headerH + bodyH;

        canvas.fill(dropdownX, dropdownY, dropdownX + dropdownW, dropdownY + totalH, WikiTheme.SEARCH_DROPDOWN_BG);
        canvas.outline(dropdownX, dropdownY, dropdownW, totalH, accentColor);

        String hdr =
                Component.translatable("gui.wikiera.search.results", searchResults.size())
                        .getString();
        canvas.fill(dropdownX + 1, dropdownY + 1, dropdownX + dropdownW - 1, dropdownY + headerH, WikiTheme.TABLE_HEADER_BG);
        canvas.clippedText(hdr, dropdownX + 6, dropdownY + 4, dropdownW - 12, 0xFFCBD5E1, false);

        int listX = dropdownX + 2;
        int listY = dropdownY + headerH + 2;
        int listW = dropdownW - 8;
        int listH = bodyH - 4;

        if (searchResults.isEmpty()) {
            canvas.clippedText(
                    Component.translatable("gui.wikiera.search.no_results").getString(),
                    listX + 6,
                    listY + 6,
                    listW - 12,
                    WikiTheme.SIDEBAR_TEXT_MUTED,
                    false);
            return;
        }

        double maxScroll = Math.max(0.0, totalRowsH - listH);
        if (searchScroll > maxScroll) {
            searchScroll = maxScroll;
        }
        if (searchScroll < 0.0) {
            searchScroll = 0.0;
        }

        WikiPlatformHost host = WikiPlatformHost.Holder.get();
        canvas.enableScissor(listX, listY, listX + listW, listY + listH);
        int startY = listY - (int) searchScroll;
        for (int i = 0; i < searchResults.size(); i++) {
            SearchResult sr = searchResults.get(i);
            int ry = startY + i * rowH;
            if (ry + rowH < listY || ry > listY + listH) {
                continue;
            }
            boolean hovered = isInside(mouseX, mouseY, listX, listY, listW, listH)
                    && isInside(mouseX, mouseY, listX, ry, listW, rowH);
            boolean selected = (i == searchSelectedIndex);
            if (hovered || selected) {
                canvas.fill(listX, ry, listX + listW, ry + rowH - 1, WikiTheme.SIDEBAR_ROW_ACTIVE);
                canvas.fill(listX, ry, listX + 2, ry + rowH - 1, accentColor);
            }
            ItemStack icon = host != null ? host.resolveItem(sr.entry().icon(), 1) : ItemStack.EMPTY;
            int tx = listX + 6;
            if (!icon.isEmpty()) {
                canvas.item(icon, listX + 4, ry + 4);
                tx = listX + 24;
            }
            String title = sr.entry().title();
            if (!sr.matchedSectionTitle().isEmpty()) {
                title = title + " > " + sr.matchedSectionTitle();
            }
            renderListLabel(
                    canvas, title, tx, ry + 3, listW - (tx - listX) - 4, 0xFFF8FAFC, hovered);
            canvas.clippedText(
                    sr.snippet().isEmpty() ? sr.entry().summary() : sr.snippet(),
                    tx,
                    ry + 14,
                    listW - (tx - listX) - 4,
                    WikiTheme.SIDEBAR_TEXT_MUTED,
                    false);

            WikiAnchor hitAnchor = sr.anchor();
            overlayClicks.add(
                    new ClickRegion(
                            listX,
                            Math.max(listY, ry),
                            listW,
                            Math.min(listY + listH, ry + rowH) - Math.max(listY, ry),
                            () -> {
                                searchFocused = false;
                                navigateTo(hitAnchor, true);
                            }));
        }
        canvas.disableScissor();

        if (totalRowsH > listH) {
            renderScrollbar(
                    canvas,
                    dropdownX + dropdownW - 5,
                    listY,
                    3,
                    listH,
                    searchScroll,
                    totalRowsH);
        }
    }

    private void renderScrollbar(
            WikiCanvas canvas,
            int x,
            int y,
            int w,
            int trackH,
            double scroll,
            int totalHeight) {
        if (totalHeight <= trackH || trackH <= 16) {
            return;
        }
        canvas.fill(x, y, x + w, y + trackH, WikiTheme.SCROLL_TRACK);
        int thumbH = Math.max(18, (int) ((long) trackH * trackH / totalHeight));
        int maxScroll = Math.max(1, totalHeight - trackH);
        int thumbY = y + (int) ((scroll / maxScroll) * (trackH - thumbH));
        canvas.fill(x, thumbY, x + w, thumbY + thumbH, WikiTheme.SCROLL_THUMB);
    }

    // =========================================================================
    // Input Handling
    // =========================================================================

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }

        // 1. Search dropdown overlay has highest priority
        if (shouldShowSearchDropdown()) {
            for (ClickRegion r : overlayClicks) {
                if (r.contains(mouseX, mouseY)) {
                    r.action.run();
                    return true;
                }
            }
            if (!isInside((int) mouseX, (int) mouseY, searchX, searchY, searchW, searchH)) {
                searchFocused = false;
            }
        }

        // 2. Top chrome & toolbar buttons
        for (ClickRegion r : chromeClicks) {
            if (r.contains(mouseX, mouseY)) {
                r.action.run();
                return true;
            }
        }
        // Clicking outside search box unfocuses it
        if (!isInside((int) mouseX, (int) mouseY, searchX, searchY, searchW, searchH)) {
            searchFocused = false;
        }

        // 3. Scrollbar drag detection
        if (isInside((int) mouseX, (int) mouseY, contentX + contentW - 10, contentY, 10, contentH)
                && contentTotalHeight > contentH) {
            draggingContentScroll = true;
            dragStartY = mouseY;
            dragStartScroll = contentScroll;
            return true;
        }
        if (sidebarW > 0
                && isInside((int) mouseX, (int) mouseY, sidebarX + sidebarW - 10, sidebarY + 20, 10, sidebarH - 20)
                && sidebarTotalHeight > sidebarH - 24) {
            draggingSidebarScroll = true;
            dragStartY = mouseY;
            dragStartScroll = sidebarScroll;
            return true;
        }

        // 4. Sidebar items (clipped check)
        if (sidebarW > 0 && isInside((int) mouseX, (int) mouseY, sidebarX, sidebarY + 22, sidebarW - 8, sidebarH - 22)) {
            for (ClickRegion r : sidebarClicks) {
                if (r.contains(mouseX, mouseY)) {
                    r.action.run();
                    return true;
                }
            }
        }

        // 5. Content interactive elements (clipped check)
        if (isInside((int) mouseX, (int) mouseY, contentX + 2, contentY + 2, contentW - 10, contentH - 4)) {
            for (ClickRegion r : contentClicks) {
                if (r.contains(mouseX, mouseY)) {
                    r.action.run();
                    return true;
                }
            }
        }
        return false;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingContentScroll = false;
        draggingSidebarScroll = false;
        return false;
    }

    public boolean mouseDragged(
            double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingContentScroll && contentTotalHeight > contentH) {
            int trackH = Math.max(20, contentH - 12);
            double ratio = (double) contentTotalHeight / trackH;
            contentScroll = dragStartScroll + (mouseY - dragStartY) * ratio;
            clampContentScroll(Math.max(40, contentH - 16));
            return true;
        }
        if (draggingSidebarScroll && sidebarTotalHeight > sidebarH - 24) {
            int trackH = Math.max(20, sidebarH - 28);
            double ratio = (double) sidebarTotalHeight / trackH;
            sidebarScroll = dragStartScroll + (mouseY - dragStartY) * ratio;
            clampSidebarScroll(Math.max(20, sidebarH - 28));
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double deltaY) {
        double step = -deltaY * 22.0;
        if (shouldShowSearchDropdown()
                && isInside((int) mouseX, (int) mouseY, dropdownX, dropdownY, dropdownW, dropdownH)) {
            searchScroll = Math.max(0.0, searchScroll + step);
            return true;
        }
        if (sidebarW > 0 && isInside((int) mouseX, (int) mouseY, sidebarX, sidebarY, sidebarW, sidebarH)) {
            sidebarScroll += step;
            clampSidebarScroll(Math.max(20, sidebarH - 28));
            return true;
        }
        if (isInside((int) mouseX, (int) mouseY, contentX, contentY, contentW, contentH)) {
            contentScroll += step;
            clampContentScroll(Math.max(40, contentH - 16));
            return true;
        }
        return false;
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0 || (modifiers & GLFW.GLFW_MOD_SUPER) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;

        if (ctrl && keyCode == GLFW.GLFW_KEY_F) {
            searchFocused = true;
            updateSearchResults();
            return true;
        }

        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                    updateSearchResults();
                }
                return true;
            }
            if (ctrl && (keyCode == GLFW.GLFW_KEY_U || keyCode == GLFW.GLFW_KEY_A)) {
                searchQuery = "";
                updateSearchResults();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DOWN && !searchResults.isEmpty()) {
                searchSelectedIndex = (searchSelectedIndex + 1) % searchResults.size();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_UP && !searchResults.isEmpty()) {
                searchSelectedIndex = (searchSelectedIndex - 1 + searchResults.size()) % searchResults.size();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (!searchResults.isEmpty()) {
                    int idx = Math.max(0, Math.min(searchSelectedIndex, searchResults.size() - 1));
                    WikiAnchor hit = searchResults.get(idx).anchor();
                    searchFocused = false;
                    navigateTo(hit, true);
                }
                return true;
            }
            // Swallow all other keys while typing so inventory key (E) never closes the wiki
            return true;
        }

        if ((alt && keyCode == GLFW.GLFW_KEY_LEFT) || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (runtime.history().canGoBack()) {
                goBack();
                return true;
            }
        }
        if (alt && keyCode == GLFW.GLFW_KEY_RIGHT) {
            if (runtime.history().canGoForward()) {
                goForward();
                return true;
            }
        }
        return false;
    }

    public boolean charTyped(char codePoint, int modifiers) {
        if (!searchFocused) {
            return false;
        }
        if (!Character.isISOControl(codePoint) && searchQuery.length() < 64) {
            searchQuery += codePoint;
            updateSearchResults();
            return true;
        }
        return false;
    }

    // =========================================================================
    // Actions & Helpers
    // =========================================================================

    private void goBack() {
        runtime.history().goBack(contentScroll).ifPresent(e -> {
            applyHistoryEntry(e);
            playClick();
        });
    }

    private void goForward() {
        runtime.history().goForward(contentScroll).ifPresent(e -> {
            applyHistoryEntry(e);
            playClick();
        });
    }

    private void toggleCurrentBookmark() {
        if (activeAnchor == null) {
            return;
        }
        BookmarkStore store = runtime.bookmarks();
        WikiBook book = runtime.repository().getBook(activeAnchor.namespace()).orElse(null);
        int color = book != null ? book.accentRgb() : Bookmark.DEFAULT_COLOR;
        store.toggle(activeAnchor, "", color);
        runtime.saveBookmarks();
        playClick();
    }

    private void updateSearchResults() {
        searchScroll = 0.0;
        searchSelectedIndex = 0;
        if (searchQuery.isBlank()) {
            searchResults = List.of();
        } else {
            searchResults = runtime.repository().search(searchQuery);
        }
    }

    private void handleItemNavigation(String defaultNs, String itemId, String explicitTarget) {
        if (explicitTarget != null && !explicitTarget.isBlank()) {
            Optional<WikiAnchor> parsed = WikiAnchor.tryParse(explicitTarget, defaultNs);
            if (parsed.isPresent() && runtime.repository().getEntry(parsed.get()).isPresent()) {
                navigateTo(parsed.get(), true);
                return;
            }
        }
        if (itemId != null && !itemId.isBlank()) {
            Optional<WikiAnchor> bound = runtime.repository().resolveItemBinding(itemId);
            if (bound.isPresent()) {
                navigateTo(bound.get(), true);
            }
        }
    }

    private String buildBreadcrumb(WikiRepository repo, WikiBook activeBook) {
        if (activeBook == null) {
            return Component.translatable("gui.wikiera.title").getString();
        }
        StringBuilder sb = new StringBuilder(activeBook.resolveTitle(repo.getLanguage()));
        if (activeAnchor != null) {
            repo.getEntry(activeAnchor)
                    .ifPresent(
                            entry -> {
                                sb.append("  >  ").append(entry.title());
                                if (activeAnchor.hasSection()) {
                                    entry.findSection(activeAnchor.sectionId())
                                            .ifPresent(
                                                    sec -> {
                                                        if (!sec.title().isEmpty()) {
                                                            sb.append("  #  ").append(sec.title());
                                                        }
                                                    });
                                }
                            });
        }
        return sb.toString();
    }

    private String resolveBookmarkLabel(WikiRepository repo, Bookmark bm) {
        if (!bm.customName().isEmpty()) {
            return bm.customName();
        }
        Optional<WikiEntry> entryOpt = repo.getEntry(bm.anchor());
        if (entryOpt.isEmpty()) {
            return bm.anchor().toAnchorString();
        }
        WikiEntry entry = entryOpt.get();
        if (bm.anchor().hasSection()) {
            Optional<WikiSection> secOpt = entry.findSection(bm.anchor().sectionId());
            if (secOpt.isPresent() && !secOpt.get().title().isEmpty()) {
                return entry.title() + " - " + secOpt.get().title();
            }
        }
        return entry.title();
    }

    private void clampContentScroll(int viewportH) {
        double max = Math.max(0.0, contentTotalHeight - viewportH);
        if (contentScroll > max) {
            contentScroll = max;
        }
        if (contentScroll < 0.0) {
            contentScroll = 0.0;
        }
    }

    private void clampSidebarScroll(int viewportH) {
        double max = Math.max(0.0, sidebarTotalHeight - viewportH);
        if (sidebarScroll > max) {
            sidebarScroll = max;
        }
        if (sidebarScroll < 0.0) {
            sidebarScroll = 0.0;
        }
    }

    private static boolean isInside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
