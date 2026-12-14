package com.wikiera.mc;

import com.wikiera.core.loader.WikiRepository;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import com.wikiera.core.text.RichTextParser;
import com.wikiera.core.text.RichTextSegment;
import com.wikiera.core.text.TableLayout;
import com.wikiera.core.text.TextStyle;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Renders all 11 {@link WikiBlock} types onto a {@link WikiCanvas}, returning the vertical height
 * consumed and registering interactive click regions and deferred tooltips.
 */
public final class WikiBlockRenderer {

    /** Per-recipe-block interactive state (Recipes vs Uses toggle + pagination index). */
    public static final class RecipeWidgetState {
        public boolean usesMode = false;
        public int pageIndex = 0;
    }

    /** Callback bridge connecting block rendering to {@link WikiScreenController}. */
    public interface Host {
        WikiRepository repository();

        String defaultNamespace();

        int accentColor();

        int mouseX();

        int mouseY();

        boolean isMouseInContentViewport();

        long timeMillis();

        RecipeWidgetState recipeState(String blockKey);

        void registerClick(int x, int y, int w, int h, Runnable action);

        void setTooltip(List<Component> lines);

        void setItemTooltip(ItemStack stack, List<Component> extraLines);

        void navigateToAnchor(WikiAnchor anchor);

        void navigateToItem(String itemId, String explicitTarget);
    }

    private WikiBlockRenderer() {}

    /**
     * Renders a single {@link WikiBlock} starting at {@code (x, y)} with maximum width {@code width},
     * and returns the total vertical pixels consumed (including bottom spacing).
     */
    public static int renderBlock(
            WikiCanvas canvas,
            Host host,
            WikiBlock block,
            String blockKey,
            int x,
            int y,
            int width) {
        if (block == null || width <= 20) {
            return 0;
        }
        if (block instanceof WikiBlock.Heading h) {
            return renderHeading(canvas, host, h, x, y, width);
        }
        if (block instanceof WikiBlock.Paragraph p) {
            int h = renderRichText(canvas, host, p.text(), x, y, width, WikiTheme.CONTENT_TEXT);
            return h + 6;
        }
        if (block instanceof WikiBlock.Bullets b) {
            return renderBullets(canvas, host, b, x, y, width);
        }
        if (block instanceof WikiBlock.Callout c) {
            return renderCallout(canvas, host, c, x, y, width);
        }
        if (block instanceof WikiBlock.Table t) {
            return renderTable(canvas, t, x, y, width);
        }
        if (block instanceof WikiBlock.ItemShowcase s) {
            return renderItemShowcase(canvas, host, s, x, y, width);
        }
        if (block instanceof WikiBlock.Recipe r) {
            return renderRecipeBlock(canvas, host, r, blockKey, x, y, width);
        }
        if (block instanceof WikiBlock.MachineRecipe mr) {
            return renderMachineRecipeCard(canvas, host, mr.toMachineRecipe(), x, y, width);
        }
        if (block instanceof WikiBlock.Code code) {
            return renderCodeBlock(canvas, code, x, y, width);
        }
        if (block instanceof WikiBlock.Image img) {
            return renderImageBlock(canvas, img, x, y, width);
        }
        if (block instanceof WikiBlock.Divider) {
            return renderDivider(canvas, host, x, y, width);
        }
        return 0;
    }

    // -------------------------------------------------------------------------
    // 1. Heading
    // -------------------------------------------------------------------------
    private static int renderHeading(
            WikiCanvas canvas, Host host, WikiBlock.Heading h, int x, int y, int width) {
        int topPad = h.level() == 1 ? 6 : 4;
        int cy = y + topPad;
        if (h.level() == 1) {
            int height = canvas.wrappedHeading(h.text(), x + 8, cy + 1, width - 8, 1.25F);
            canvas.fill(x, cy, x + 3, cy + height, host.accentColor());
            canvas.fill(x, cy + height + 2, x + width, cy + height + 3, WikiTheme.CONTENT_DIVIDER);
            return topPad + height + 8;
        } else if (h.level() == 2) {
            int height = canvas.wrappedHeading(h.text(), x + 6, cy + 1, width - 6, 1.1F);
            canvas.fill(x, cy + 1, x + 2, cy + height - 1, host.accentColor());
            canvas.fill(x, cy + height + 1, x + width, cy + height + 2, 0xFFE2E8F0);
            return topPad + height + 6;
        } else {
            canvas.text(
                    Component.literal(h.text()).withStyle(ChatFormatting.BOLD),
                    x,
                    cy,
                    WikiTheme.CONTENT_HEADING,
                    false);
            return topPad + 13;
        }
    }

    // -------------------------------------------------------------------------
    // 2. Rich Text (Paragraphs, Bullets, Callout bodies)
    // -------------------------------------------------------------------------
    public static int renderRichText(
            WikiCanvas canvas,
            Host host,
            String rawText,
            int x,
            int y,
            int maxWidth,
            int defaultColor) {
        if (rawText == null || rawText.isEmpty()) {
            return 0;
        }
        List<RichTextSegment> segments = RichTextParser.parse(rawText);
        int lineH = Math.max(12, canvas.lineHeight() + 3);
        int curX = x;
        int curY = y;
        int rightLimit = x + maxWidth;

        for (RichTextSegment seg : segments) {
            if (seg instanceof RichTextSegment.Plain plain) {
                int color = resolveColor(plain.style(), defaultColor);
                String text = plain.text();
                int idx = 0;
                while (idx < text.length()) {
                    char ch = text.charAt(idx);
                    if (ch == '\n') {
                        curX = x;
                        curY += lineH;
                        idx++;
                        continue;
                    }
                    // Extract next token (word or single CJK char) for clean wrapping
                    int end = nextTokenEnd(text, idx);
                    String token = text.substring(idx, end);
                    int tw = canvas.fontWidth(token);
                    if (curX > x && curX + tw > rightLimit) {
                        curX = x;
                        curY += lineH;
                        if (token.equals(" ")) {
                            idx = end;
                            continue;
                        }
                    }
                    Component styled = applyStyle(Component.literal(token), plain.style());
                    canvas.text(styled, curX, curY + 1, color, false);
                    curX += tw;
                    idx = end;
                }
            } else if (seg instanceof RichTextSegment.Link link) {
                String label = link.label();
                int lw = canvas.fontWidth(label);
                if (curX > x && curX + lw > rightLimit) {
                    curX = x;
                    curY += lineH;
                }
                boolean hovered =
                        host.isMouseInContentViewport()
                                && isInside(host.mouseX(), host.mouseY(), curX, curY, lw, lineH);
                int linkColor = hovered ? WikiTheme.LINK_HOVER : WikiTheme.LINK_COLOR;
                canvas.text(
                        Component.literal(label).withStyle(ChatFormatting.UNDERLINE),
                        curX,
                        curY + 1,
                        linkColor,
                        false);
                Optional<WikiAnchor> target = link.anchor(host.defaultNamespace());
                if (target.isPresent()) {
                    WikiAnchor anchor = target.get();
                    host.registerClick(curX, curY, lw, lineH, () -> host.navigateToAnchor(anchor));
                    if (hovered) {
                        host.setTooltip(
                                List.of(
                                        Component.translatable("gui.wikiera.entry.click_to_view")
                                                .withStyle(ChatFormatting.AQUA),
                                        Component.literal(anchor.toAnchorString())
                                                .withStyle(ChatFormatting.GRAY)));
                    }
                }
                curX += lw;
            } else if (seg instanceof RichTextSegment.Keybind keybind) {
                String keyLabel = keyLabel(keybind.keyName());
                int kw = canvas.fontWidth(keyLabel) + 8;
                if (curX > x && curX + kw > rightLimit) {
                    curX = x;
                    curY += lineH;
                }
                canvas.fill(curX, curY, curX + kw, curY + 11, WikiTheme.KEY_BADGE_BG);
                canvas.outline(curX, curY, kw, 11, WikiTheme.KEY_BADGE_BORDER);
                canvas.text(keyLabel, curX + 4, curY + 2, WikiTheme.KEY_BADGE_TEXT, false);
                curX += kw + 2;
            } else if (seg instanceof RichTextSegment.ItemRef itemRef) {
                WikiPlatformHost platform = WikiPlatformHost.Holder.get();
                ItemStack stack =
                        platform != null
                                ? platform.resolveItem(itemRef.itemId(), 1)
                                : ItemStack.EMPTY;
                String label =
                        stack.isEmpty() ? itemRef.itemId() : stack.getHoverName().getString();
                int pillW = (stack.isEmpty() ? 0 : 12) + canvas.fontWidth(label) + 6;
                if (curX > x && curX + pillW > rightLimit) {
                    curX = x;
                    curY += lineH;
                }
                boolean hovered =
                        host.isMouseInContentViewport()
                                && isInside(host.mouseX(), host.mouseY(), curX, curY, pillW, lineH);
                canvas.fill(
                        curX,
                        curY,
                        curX + pillW,
                        curY + 11,
                        hovered ? 0xFFDCEEFB : WikiTheme.CONTENT_CARD_BG);
                canvas.outline(
                        curX,
                        curY,
                        pillW,
                        11,
                        hovered ? host.accentColor() : WikiTheme.CONTENT_CARD_BORDER);
                int tx = curX + 3;
                if (!stack.isEmpty()) {
                    canvas.fill(tx + 1, curY + 2, tx + 8, curY + 9, host.accentColor());
                    tx += 11;
                }
                canvas.text(label, tx, curY + 2, WikiTheme.LINK_COLOR, false);
                String itemId = itemRef.itemId();
                host.registerClick(
                        curX, curY, pillW, lineH, () -> host.navigateToItem(itemId, ""));
                if (hovered) {
                    if (!stack.isEmpty()) {
                        host.setItemTooltip(
                                stack,
                                List.of(
                                        Component.translatable("gui.wikiera.entry.click_to_view")
                                                .withStyle(ChatFormatting.AQUA)));
                    } else {
                        host.setTooltip(List.of(Component.literal(itemId)));
                    }
                }
                curX += pillW + 2;
            }
        }
        return (curY - y) + lineH;
    }

    // -------------------------------------------------------------------------
    // 3. Bullets
    // -------------------------------------------------------------------------
    private static int renderBullets(
            WikiCanvas canvas, Host host, WikiBlock.Bullets bullets, int x, int y, int width) {
        int cy = y;
        for (String item : bullets.items()) {
            canvas.fill(x + 4, cy + 4, x + 7, cy + 7, host.accentColor());
            int h = renderRichText(canvas, host, item, x + 13, cy, width - 13, WikiTheme.CONTENT_TEXT);
            cy += Math.max(13, h + 2);
        }
        return (cy - y) + 4;
    }

    // -------------------------------------------------------------------------
    // 4. Callout
    // -------------------------------------------------------------------------
    private static int renderCallout(
            WikiCanvas canvas, Host host, WikiBlock.Callout callout, int x, int y, int width) {
        int bg;
        int border;
        int iconU;
        String defaultTitleKey;
        switch (callout.style()) {
            case TIP:
                bg = WikiTheme.CALLOUT_TIP_BG;
                border = WikiTheme.CALLOUT_TIP_BORDER;
                iconU = WikiTheme.ICON_TIP_U;
                defaultTitleKey = "gui.wikiera.callout.tip";
                break;
            case WARNING:
                bg = WikiTheme.CALLOUT_WARN_BG;
                border = WikiTheme.CALLOUT_WARN_BORDER;
                iconU = WikiTheme.ICON_WARN_U;
                defaultTitleKey = "gui.wikiera.callout.warning";
                break;
            case DANGER:
                bg = WikiTheme.CALLOUT_DANGER_BG;
                border = WikiTheme.CALLOUT_DANGER_BORDER;
                iconU = WikiTheme.ICON_DANGER_U;
                defaultTitleKey = "gui.wikiera.callout.danger";
                break;
            default:
                bg = WikiTheme.CALLOUT_INFO_BG;
                border = WikiTheme.CALLOUT_INFO_BORDER;
                iconU = WikiTheme.ICON_INFO_U;
                defaultTitleKey = "gui.wikiera.callout.info";
                break;
        }
        int innerX = x + 26;
        int innerW = Math.max(40, width - 34);
        int bodyH = measurePlainWrappedHeight(canvas, RichTextParser.toPlainText(callout.text()), innerW);
        int boxH = Math.max(30, 18 + bodyH + 6);

        canvas.fill(x, y, x + width, y + boxH, bg);
        canvas.outline(x, y, width, boxH, border);
        canvas.fill(x, y, x + 3, y + boxH, border);
        canvas.blitGui(WikiConstants.TEX_WIDGETS, x + 7, y + 6, iconU, WikiTheme.ROW1_V, 16, 16);

        String title =
                callout.title().isEmpty()
                        ? Component.translatable(defaultTitleKey).getString()
                        : callout.title();
        canvas.text(
                Component.literal(title).withStyle(ChatFormatting.BOLD),
                innerX,
                y + 6,
                border,
                false);
        int actualBodyH =
                renderRichText(
                        canvas, host, callout.text(), innerX, y + 18, innerW, WikiTheme.CONTENT_TEXT);
        int finalH = Math.max(boxH, 18 + actualBodyH + 6);
        if (finalH > boxH) {
            canvas.fill(x, y + boxH, x + width, y + finalH, bg);
            canvas.fill(x, y + boxH, x + 3, y + finalH, border);
            canvas.outline(x, y, width, finalH, border);
            renderRichText(
                    canvas, host, callout.text(), innerX, y + 18, innerW, WikiTheme.CONTENT_TEXT);
        }
        return finalH + 6;
    }

    // -------------------------------------------------------------------------
    // 5. Table
    // -------------------------------------------------------------------------
    private static String keyLabel(String key) {
        WikiPlatformHost platform = WikiPlatformHost.Holder.get();
        String label = platform != null ? platform.keyDisplayName(key) : key;
        return label.isEmpty() ? key : label;
    }

    private static String itemLabel(String id) {
        WikiPlatformHost platform = WikiPlatformHost.Holder.get();
        ItemStack stack = platform != null ? platform.resolveItem(id, 1) : ItemStack.EMPTY;
        return stack.isEmpty() ? id : stack.getHoverName().getString();
    }

    private static String cellLabel(String cell) {
        if (cell.indexOf('§') < 0) {
            return cell;
        }
        return RichTextParser.toPlainText(
                cell, WikiBlockRenderer::itemLabel, WikiBlockRenderer::keyLabel);
    }

    private static int renderTable(
            WikiCanvas canvas, WikiBlock.Table table, int x, int y, int width) {
        TableLayout layout = new TableLayout(canvas, table, width, WikiBlockRenderer::cellLabel);
        if (layout.columns() == 0) {
            return 0;
        }
        int cy = y;
        if (!table.headers().isEmpty()) {
            cy += renderRow(canvas, layout, x, cy, width, -1);
        }
        for (int r = 0; r < table.rows().size(); r++) {
            cy += renderRow(canvas, layout, x, cy, width, r);
        }
        canvas.outline(x, y, width, cy - y, WikiTheme.TABLE_BORDER);
        return (cy - y) + 8;
    }

    private static int renderRow(
            WikiCanvas canvas, TableLayout layout, int x, int y, int width, int index) {
        boolean header = index < 0;
        TableLayout.Row row = header ? layout.header() : layout.row(index);
        int bg =
                header
                        ? WikiTheme.TABLE_HEADER_BG
                        : (index % 2 == 0 ? WikiTheme.TABLE_ROW_EVEN : WikiTheme.TABLE_ROW_ODD);
        int color = header ? WikiTheme.TABLE_HEADER_TEXT : WikiTheme.CONTENT_TEXT;
        int bottom = y + row.height();
        canvas.fill(x, y, x + width, bottom, bg);
        int cx = x;
        for (int c = 0; c < layout.columns(); c++) {
            if (c > 0 && !header) {
                canvas.fill(cx, y, cx + 1, bottom, WikiTheme.TABLE_BORDER);
            }
            if (c < row.cells().size()) {
                int lineY = y + TableLayout.PADDING;
                for (String line : row.cells().get(c)) {
                    canvas.text(line, cx + TableLayout.PADDING, lineY, color, false);
                    lineY += row.lineStep();
                }
            }
            cx += layout.columnWidth(c);
        }
        if (!header) {
            canvas.fill(x, bottom - 1, x + width, bottom, WikiTheme.TABLE_BORDER);
        }
        return row.height();
    }

    // -------------------------------------------------------------------------
    // 6. Item Showcase
    // -------------------------------------------------------------------------
    private static int renderItemShowcase(
            WikiCanvas canvas,
            Host host,
            WikiBlock.ItemShowcase showcase,
            int x,
            int y,
            int width) {
        int cy = y;
        if (!showcase.title().isEmpty()) {
            canvas.text(
                    Component.literal(showcase.title()).withStyle(ChatFormatting.BOLD),
                    x,
                    cy,
                    WikiTheme.CONTENT_HEADING,
                    false);
            cy += 13;
        }
        int cellW = 76;
        int cellH = 38;
        int gap = 6;
        int cols = Math.max(1, (width + gap) / (cellW + gap));
        int items = showcase.items().size();
        for (int i = 0; i < items; i++) {
            WikiBlock.ShowcaseItem si = showcase.items().get(i);
            int col = i % cols;
            int row = i / cols;
            int cx = x + col * (cellW + gap);
            int ry = cy + row * (cellH + gap);

            boolean hovered =
                    host.isMouseInContentViewport()
                            && isInside(host.mouseX(), host.mouseY(), cx, ry, cellW, cellH);
            canvas.fill(
                    cx,
                    ry,
                    cx + cellW,
                    ry + cellH,
                    hovered ? 0xFFE0F2FE : WikiTheme.CONTENT_CARD_BG);
            canvas.outline(
                    cx,
                    ry,
                    cellW,
                    cellH,
                    hovered ? host.accentColor() : WikiTheme.CONTENT_CARD_BORDER);

            int slotX = cx + (cellW - 18) / 2;
            int slotY = ry + 3;
            canvas.blitGui(
                    WikiConstants.TEX_SLOTS,
                    slotX,
                    slotY,
                    hovered ? WikiTheme.SLOT_HOVER_U : WikiTheme.SLOT_STD_U,
                    0,
                    18,
                    18);

            WikiPlatformHost platform = WikiPlatformHost.Holder.get();
            ItemStack stack =
                    platform != null ? platform.resolveItem(si.item(), 1) : ItemStack.EMPTY;
            if (!stack.isEmpty()) {
                canvas.item(stack, slotX + 1, slotY + 1);
            }
            String label =
                    !si.label().isEmpty()
                            ? si.label()
                            : (stack.isEmpty() ? si.item() : stack.getHoverName().getString());
            int lw = Math.min(cellW - 6, canvas.fontWidth(label));
            canvas.clippedText(
                    label,
                    cx + (cellW - lw) / 2,
                    ry + 24,
                    cellW - 6,
                    WikiTheme.CONTENT_TEXT,
                    false);

            host.registerClick(
                    cx, ry, cellW, cellH, () -> host.navigateToItem(si.item(), si.target()));
            if (hovered) {
                List<Component> extra =
                        List.of(
                                Component.translatable("gui.wikiera.entry.click_to_view")
                                        .withStyle(ChatFormatting.AQUA));
                if (!stack.isEmpty()) {
                    host.setItemTooltip(stack, extra);
                } else {
                    host.setTooltip(List.of(Component.literal(si.item()), extra.get(0)));
                }
            }
        }
        int rows = (items + cols - 1) / cols;
        return (cy - y) + rows * (cellH + gap) + 4;
    }

    // -------------------------------------------------------------------------
    // 7. Live Recipe Block (Vanilla Crafting/Smelting + SPI/Embedded Machine Recipes)
    // -------------------------------------------------------------------------
    private static int renderRecipeHeader(
            WikiCanvas canvas,
            String title,
            int x,
            int y,
            int width,
            int left,
            int right,
            int bodyH) {
        List<String> lines = canvas.wrapText(title, width - left - right);
        int step = canvas.lineHeight() + 3;
        int headerH = lines.size() * step + 10;
        int totalH = headerH + bodyH;
        canvas.fill(x, y, x + width, y + totalH, WikiTheme.CONTENT_CARD_BG);
        canvas.outline(x, y, width, totalH, WikiTheme.CONTENT_CARD_BORDER);
        canvas.fill(x, y, x + width, y + headerH, WikiTheme.TABLE_HEADER_BG);
        int lineY = y + 7;
        for (String line : lines) {
            canvas.text(line, x + left, lineY, WikiTheme.TABLE_HEADER_TEXT, false);
            lineY += step;
        }
        return headerH;
    }

    private static int renderRecipeBlock(
            WikiCanvas canvas,
            Host host,
            WikiBlock.Recipe block,
            String blockKey,
            int x,
            int y,
            int width) {
        RecipeWidgetState state = host.recipeState(blockKey);
        List<WikiClientRuntime.RecipeCardEntry> recipes =
                WikiClientRuntime.get().queryAllRecipes(block.item(), state.usesMode);
        if (!recipes.isEmpty() && state.pageIndex >= recipes.size()) {
            state.pageIndex = 0;
        }
        if (state.pageIndex < 0) {
            state.pageIndex = 0;
        }

        int cardW = Math.min(width, 280);
        String title =
                !block.title().isEmpty()
                        ? block.title()
                        : Component.translatable(
                                        state.usesMode
                                                ? "gui.wikiera.recipe.mode.uses"
                                                : "gui.wikiera.recipe.mode.crafting")
                                .getString();
        WikiClientRuntime.RecipeCardEntry active = recipes.isEmpty() ? null : recipes.get(state.pageIndex);
        List<String> footer = active == null || active.isVanilla()
                ? List.of() : recipeFooter(canvas, active.machine(), cardW - 16);
        int bodyH = Math.max(74, footerHeight(canvas, footer));
        int headerH = renderRecipeHeader(canvas, title, x, y, cardW, 6, 104, bodyH);
        int totalH = headerH + bodyH;

        // Mode toggle buttons: Recipes | Uses
        int btnY = y + (headerH - 16) / 2;
        int craftBtnX = x + cardW - 96;
        int usesBtnX = x + cardW - 76;
        renderMiniIconButton(
                canvas,
                host,
                craftBtnX,
                btnY,
                WikiTheme.ICON_RECIPE_CRAFT_U,
                WikiTheme.ROW0_V,
                !state.usesMode,
                Component.translatable("gui.wikiera.recipe.mode.crafting"),
                () -> {
                    state.usesMode = false;
                    state.pageIndex = 0;
                });
        renderMiniIconButton(
                canvas,
                host,
                usesBtnX,
                btnY,
                WikiTheme.ICON_RECIPE_USES_U,
                WikiTheme.ROW0_V,
                state.usesMode,
                Component.translatable("gui.wikiera.recipe.mode.uses"),
                () -> {
                    state.usesMode = true;
                    state.pageIndex = 0;
                });

        // Pagination controls (< 1/N >)
        if (recipes.size() > 1) {
            int prevX = x + cardW - 54;
            int nextX = x + cardW - 16;
            boolean prevHov =
                    host.isMouseInContentViewport()
                            && isInside(host.mouseX(), host.mouseY(), prevX, btnY, 14, 16);
            boolean nextHov =
                    host.isMouseInContentViewport()
                            && isInside(host.mouseX(), host.mouseY(), nextX, btnY, 14, 16);
            canvas.fill(prevX, btnY, prevX + 14, btnY + 16, prevHov ? WikiTheme.BTN_HOVER : WikiTheme.BTN_BG);
            canvas.text("<", prevX + 4, btnY + 4, 0xFFE2E8F0, false);
            host.registerClick(
                    prevX,
                    btnY,
                    14,
                    16,
                    () ->
                            state.pageIndex =
                                    (state.pageIndex - 1 + recipes.size()) % recipes.size());

            String pageLabel = (state.pageIndex + 1) + "/" + recipes.size();
            int pw = canvas.fontWidth(pageLabel);
            canvas.text(pageLabel, prevX + 14 + (24 - pw) / 2, btnY + 4, 0xFFCBD5E1, false);

            canvas.fill(nextX, btnY, nextX + 14, btnY + 16, nextHov ? WikiTheme.BTN_HOVER : WikiTheme.BTN_BG);
            canvas.text(">", nextX + 4, btnY + 4, 0xFFE2E8F0, false);
            host.registerClick(
                    nextX,
                    btnY,
                    14,
                    16,
                    () -> state.pageIndex = (state.pageIndex + 1) % recipes.size());
        }

        int bodyY = y + headerH + 6;
        if (recipes.isEmpty()) {
            String emptyMsg =
                    Component.translatable(
                                    state.usesMode
                                            ? "gui.wikiera.recipe.no_uses"
                                            : "gui.wikiera.recipe.none")
                            .getString();
            canvas.text(emptyMsg, x + 10, bodyY + 24, WikiTheme.CONTENT_TEXT_MUTED, false);
            return totalH + 8;
        }

        if (active.isVanilla()) {
            renderVanillaRecipeBody(canvas, host, active.vanilla(), x + 10, bodyY);
        } else {
            renderMachineRecipeInner(canvas, host, active.machine(), footer, x + 8, bodyY, cardW - 16);
        }
        return totalH + 8;
    }

    private static void renderVanillaRecipeBody(
            WikiCanvas canvas, Host host, VanillaRecipeView recipe, int x, int y) {
        long cycleStep = (host.timeMillis() / 1200L);
        if (recipe.isCrafting()) {
            // 3x3 crafting grid frame
            canvas.blitGui(
                    WikiConstants.TEX_SLOTS,
                    x,
                    y,
                    WikiTheme.GRID_3X3_U,
                    WikiTheme.GRID_3X3_V,
                    62,
                    62);
            List<List<ItemStack>> inputs = recipe.inputs();
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int idx = r * 3 + c;
                    int sx = x + 4 + c * 18;
                    int sy = y + 4 + r * 18;
                    ItemStack stack = ItemStack.EMPTY;
                    if (idx < inputs.size() && !inputs.get(idx).isEmpty()) {
                        List<ItemStack> alts = inputs.get(idx);
                        stack = alts.get((int) (cycleStep % alts.size()));
                    }
                    renderInteractiveSlot(canvas, host, stack, sx, sy, false, "");
                }
            }
            // Animated arrow
            int arrowX = x + 74;
            int arrowY = y + 23;
            renderAnimatedProgress(canvas, host, arrowX, arrowY, "arrow");
            // Large output slot
            renderInteractiveSlot(canvas, host, recipe.output(), x + 110, y + 18, true, "");
            // Recipe type badge
            canvas.text(
                    Component.translatable("gui.wikiera.recipe.crafting"),
                    x + 146,
                    y + 26,
                    WikiTheme.CONTENT_TEXT_MUTED,
                    false);
        } else {
            // Furnace / Blasting / Smoking
            ItemStack inStack = ItemStack.EMPTY;
            if (!recipe.inputs().isEmpty() && !recipe.inputs().get(0).isEmpty()) {
                List<ItemStack> alts = recipe.inputs().get(0);
                inStack = alts.get((int) (cycleStep % alts.size()));
            }
            renderInteractiveSlot(canvas, host, inStack, x + 12, y + 20, false, "");
            renderAnimatedProgress(canvas, host, x + 44, y + 21, "smelt");
            renderInteractiveSlot(canvas, host, recipe.output(), x + 80, y + 16, true, "");

            String kindKey =
                    recipe.kind() == VanillaRecipeView.Kind.BLASTING
                            ? "gui.wikiera.recipe.blasting"
                            : recipe.kind() == VanillaRecipeView.Kind.SMOKING
                                    ? "gui.wikiera.recipe.smoking"
                                    : "gui.wikiera.recipe.smelting";
            canvas.text(
                    Component.translatable(kindKey),
                    x + 118,
                    y + 18,
                    WikiTheme.CONTENT_HEADING,
                    false);
            String dur =
                    String.format(
                            Locale.ROOT,
                            "%.1fs (%dt)",
                            recipe.cookingTime() / 20.0F,
                            recipe.cookingTime());
            canvas.text(dur, x + 118, y + 32, WikiTheme.CONTENT_TEXT_MUTED, false);
        }
    }

    // -------------------------------------------------------------------------
    // 8. Machine Recipe Card
    // -------------------------------------------------------------------------
    private static int renderMachineRecipeCard(
            WikiCanvas canvas, Host host, WikiMachineRecipe recipe, int x, int y, int width) {
        int cardW = Math.min(width, 290);
        // Machine icon + clickable header
        WikiPlatformHost platform = WikiPlatformHost.Holder.get();
        ItemStack machineStack =
                platform != null ? platform.resolveItem(recipe.machine(), 1) : ItemStack.EMPTY;
        String name =
                !recipe.machineName().isEmpty()
                        ? recipe.machineName()
                        : (!machineStack.isEmpty()
                                ? machineStack.getHoverName().getString()
                                : Component.translatable("gui.wikiera.recipe.machine").getString());
        List<String> footer = recipeFooter(canvas, recipe, cardW - 16);
        int bodyH = Math.max(68, footerHeight(canvas, footer));
        int headerH =
                renderRecipeHeader(
                        canvas, name, x, y, cardW, machineStack.isEmpty() ? 6 : 24, 8, bodyH);
        int totalH = headerH + bodyH;
        if (!machineStack.isEmpty()) {
            int iconY = y + (headerH - 16) / 2;
            canvas.item(machineStack, x + 4, iconY);
            boolean mh =
                    host.isMouseInContentViewport()
                            && isInside(host.mouseX(), host.mouseY(), x + 4, iconY, 16, 16);
            host.registerClick(
                    x + 4, iconY, 16, 16, () -> host.navigateToItem(recipe.machine(), ""));
            if (mh) {
                host.setItemTooltip(
                        machineStack,
                        List.of(
                                Component.translatable("gui.wikiera.entry.click_to_view")
                                        .withStyle(ChatFormatting.AQUA)));
            }
        }
        renderMachineRecipeInner(canvas, host, recipe, footer, x + 8, y + headerH + 6, cardW - 16);
        return totalH + 8;
    }

    private static void renderMachineRecipeInner(
            WikiCanvas canvas,
            Host host,
            WikiMachineRecipe recipe,
            List<String> footer,
            int x,
            int y,
            int innerW) {
        WikiPlatformHost platform = WikiPlatformHost.Holder.get();
        int curX = x;
        int slotY = y + 6;

        // Inputs
        for (int i = 0; i < recipe.inputs().size() && i < 4; i++) {
            WikiItemStack wis = recipe.inputs().get(i);
            ItemStack st =
                    platform != null
                            ? platform.resolveItem(wis.item(), wis.count())
                            : ItemStack.EMPTY;
            renderInteractiveSlot(canvas, host, st, curX, slotY, false, wis.target());
            curX += 20;
        }
        if (!recipe.fluidInput().isEmpty()) {
            canvas.blitGui(
                    WikiConstants.TEX_WIDGETS,
                    curX,
                    slotY + 1,
                    WikiTheme.ICON_FLUID_DROP_U,
                    WikiTheme.ROW1_V,
                    16,
                    16);
            canvas.clippedText(
                    recipe.fluidInput(), curX + 16, slotY + 5, 56, WikiTheme.LINK_COLOR, false);
            curX += Math.min(72, 20 + canvas.fontWidth(recipe.fluidInput()));
        }

        // Animated progress icon
        curX += 6;
        renderAnimatedProgress(
                canvas, host, curX, slotY + 1, recipe.progressStyle().id());
        curX += WikiTheme.PROG_W + 8;

        // Outputs
        for (int i = 0; i < recipe.outputs().size() && i < 4; i++) {
            WikiItemStack wis = recipe.outputs().get(i);
            ItemStack st =
                    platform != null
                            ? platform.resolveItem(wis.item(), wis.count())
                            : ItemStack.EMPTY;
            boolean large = (i == 0 && recipe.outputs().size() == 1);
            renderInteractiveSlot(
                    canvas, host, st, curX, large ? slotY - 4 : slotY, large, wis.target());
            curX += large ? 28 : 20;
        }
        if (!recipe.fluidOutput().isEmpty()) {
            canvas.blitGui(
                    WikiConstants.TEX_WIDGETS,
                    curX,
                    slotY + 1,
                    WikiTheme.ICON_FLUID_DROP_U,
                    WikiTheme.ROW1_V,
                    16,
                    16);
            canvas.clippedText(
                    recipe.fluidOutput(), curX + 16, slotY + 5, 56, WikiTheme.LINK_COLOR, false);
        }

        int footY = y + 38;
        int offset = 0;
        if (recipe.energyPerTickLong() > 0 || recipe.totalEnergy() > 0) {
            canvas.blitGui(WikiConstants.TEX_WIDGETS, x, footY - 3,
                    WikiTheme.ICON_ENERGY_BOLT_U, WikiTheme.ROW1_V, 16, 16);
            offset = 18;
        }
        for (String line : footer) {
            canvas.text(line, x + offset, footY, WikiTheme.CONTENT_HEADING, false);
            footY += canvas.lineHeight() + 2;
        }
    }

    private static int footerHeight(WikiCanvas canvas, List<String> lines) {
        return 52 + lines.size() * (canvas.lineHeight() + 2);
    }

    private static List<String> recipeFooter(WikiCanvas canvas, WikiMachineRecipe recipe, int width) {
        List<String> labels = new ArrayList<>();
        if (recipe.energyPerTickLong() > 0) {
            labels.add(Component.translatable("gui.wikiera.recipe.energy_rate",
                    recipe.energyPerTickLong(), recipe.energyUnit()).getString());
        }
        if (recipe.durationTicks() > 0) {
            String sec = String.format(Locale.ROOT, "%.2f", recipe.durationTicks() / 20.0);
            labels.add(Component.translatable("gui.wikiera.recipe.duration",
                    sec, recipe.durationTicks()).getString());
        }
        if (recipe.totalEnergy() > 0) {
            labels.add(Component.translatable("gui.wikiera.recipe.total_energy",
                    recipe.totalEnergy(), recipe.energyUnit()).getString());
        }
        List<String> lines = new ArrayList<>();
        int maxWidth = Math.max(1, width - 18);
        String pending = "";
        for (String label : labels) {
            String joined = pending.isEmpty() ? label : pending + "   " + label;
            if (!pending.isEmpty() && canvas.fontWidth(joined) > maxWidth) {
                lines.addAll(canvas.wrapText(pending, maxWidth));
                pending = label;
            } else {
                pending = joined;
            }
        }
        if (!pending.isEmpty()) lines.addAll(canvas.wrapText(pending, maxWidth));
        return lines;
    }

    // -------------------------------------------------------------------------
    // 9. Code Block
    // -------------------------------------------------------------------------
    private static int renderCodeBlock(
            WikiCanvas canvas, WikiBlock.Code code, int x, int y, int width) {
        int headerH = (!code.title().isEmpty() || !code.language().isEmpty()) ? 16 : 0;
        int lineH = 11;
        int bodyH = Math.max(lineH, code.lines().size() * lineH) + 8;
        int totalH = headerH + bodyH;

        canvas.fill(x, y, x + width, y + totalH, WikiTheme.CODE_BG);
        if (headerH > 0) {
            canvas.fill(x, y, x + width, y + headerH, WikiTheme.CODE_HEADER_BG);
            String label =
                    !code.title().isEmpty()
                            ? code.title()
                            : code.language().toUpperCase(Locale.ROOT);
            canvas.clippedText(label, x + 6, y + 4, width - 50, 0xFFCBD5E1, false);
            if (!code.language().isEmpty() && !code.title().isEmpty()) {
                String lang = code.language().toUpperCase(Locale.ROOT);
                int lw = canvas.fontWidth(lang);
                canvas.text(lang, x + width - lw - 6, y + 4, WikiTheme.ACCENT_DEFAULT, false);
            }
        }
        int cy = y + headerH + 4;
        for (int i = 0; i < code.lines().size(); i++) {
            String ln = String.format(Locale.ROOT, "%2d", i + 1);
            canvas.text(ln, x + 5, cy, WikiTheme.CODE_LINENO, false);
            canvas.clippedText(
                    code.lines().get(i), x + 22, cy, width - 28, WikiTheme.CODE_TEXT, false);
            cy += lineH;
        }
        canvas.outline(x, y, width, totalH, WikiTheme.CODE_BORDER);
        return totalH + 8;
    }

    // -------------------------------------------------------------------------
    // 10. Image Block
    // -------------------------------------------------------------------------
    private static int renderImageBlock(
            WikiCanvas canvas, WikiBlock.Image img, int x, int y, int width) {
        int drawW = Math.min(width - 8, img.width());
        int drawH =
                img.width() > 0
                        ? Math.max(16, (int) ((long) img.height() * drawW / img.width()))
                        : img.height();
        int ix = x + (width - drawW) / 2;
        canvas.fill(ix - 2, y, ix + drawW + 2, y + drawH + 4, WikiTheme.CONTENT_CARD_BG);
        canvas.outline(ix - 2, y, drawW + 4, drawH + 4, WikiTheme.CONTENT_CARD_BORDER);
        canvas.blitStretched(
                img.texture(),
                ix,
                y + 2,
                drawW,
                drawH,
                0,
                0,
                img.width(),
                img.height(),
                img.width(),
                img.height());
        int h = drawH + 6;
        if (!img.caption().isEmpty()) {
            for (String line : canvas.wrapText(img.caption(), width)) {
                int lineX = x + (width - canvas.fontWidth(line)) / 2;
                canvas.text(line, lineX, y + h + 1, WikiTheme.CONTENT_TEXT_MUTED, false);
                h += canvas.lineHeight() + 3;
            }
        }
        return h + 6;
    }

    // -------------------------------------------------------------------------
    // 11. Divider
    // -------------------------------------------------------------------------
    private static int renderDivider(WikiCanvas canvas, Host host, int x, int y, int width) {
        int midY = y + 5;
        canvas.fill(x, midY, x + width, midY + 1, WikiTheme.CONTENT_DIVIDER);
        int cx = x + width / 2;
        canvas.fill(cx - 12, midY, cx + 12, midY + 1, host.accentColor());
        return 12;
    }

    // -------------------------------------------------------------------------
    // Shared visual helpers
    // -------------------------------------------------------------------------
    private static void renderInteractiveSlot(
            WikiCanvas canvas,
            Host host,
            ItemStack stack,
            int x,
            int y,
            boolean large,
            String explicitTarget) {
        int size = large ? 26 : 18;
        boolean hovered =
                host.isMouseInContentViewport()
                        && isInside(host.mouseX(), host.mouseY(), x, y, size, size);
        int u =
                large
                        ? (hovered ? WikiTheme.SLOT_OUT_HOVER_U : WikiTheme.SLOT_OUT_U)
                        : (hovered ? WikiTheme.SLOT_HOVER_U : WikiTheme.SLOT_STD_U);
        canvas.blitGui(WikiConstants.TEX_SLOTS, x, y, u, 0, size, size);

        if (stack != null && !stack.isEmpty()) {
            int itemOff = large ? 5 : 1;
            canvas.item(stack, x + itemOff, y + itemOff);
            if (stack.getCount() > 1) {
                canvas.itemDecorations(stack, x + itemOff, y + itemOff, String.valueOf(stack.getCount()));
            }
            WikiPlatformHost platform = WikiPlatformHost.Holder.get();
            String itemId = platform != null ? platform.itemIdOf(stack) : "";
            host.registerClick(
                    x, y, size, size, () -> host.navigateToItem(itemId, explicitTarget));
            if (hovered) {
                List<Component> extra = new ArrayList<>();
                boolean hasBinding =
                        (explicitTarget != null && !explicitTarget.isEmpty())
                                || WikiClientRuntime.get().anchorForItem(itemId) != null;
                if (hasBinding) {
                    extra.add(
                            Component.translatable("gui.wikiera.entry.click_to_view")
                                    .withStyle(ChatFormatting.AQUA));
                }
                host.setItemTooltip(stack, extra);
            }
        }
    }

    private static void renderAnimatedProgress(
            WikiCanvas canvas, Host host, int x, int y, String style) {
        int u = WikiTheme.progressStyleU(style);
        canvas.blitGui(
                WikiConstants.TEX_WIDGETS,
                x,
                y,
                u,
                WikiTheme.PROG_EMPTY_V,
                WikiTheme.PROG_W,
                WikiTheme.PROG_H);
        float progress = ((host.timeMillis() % 2400L) / 2400.0F);
        int fillW = Math.max(1, (int) (WikiTheme.PROG_W * progress));
        canvas.blitGui(
                WikiConstants.TEX_WIDGETS,
                x,
                y,
                u,
                WikiTheme.PROG_FILLED_V,
                fillW,
                WikiTheme.PROG_H);
    }

    private static void renderMiniIconButton(
            WikiCanvas canvas,
            Host host,
            int x,
            int y,
            int iconU,
            int iconV,
            boolean active,
            Component tooltip,
            Runnable onClick) {
        boolean hovered =
                host.isMouseInContentViewport()
                        && isInside(host.mouseX(), host.mouseY(), x, y, 16, 16);
        int bg =
                active
                        ? WikiTheme.BTN_ACTIVE
                        : (hovered ? WikiTheme.BTN_HOVER : WikiTheme.BTN_BG);
        canvas.fill(x, y, x + 16, y + 16, bg);
        canvas.outline(x, y, 16, 16, active ? host.accentColor() : WikiTheme.BTN_BORDER);
        canvas.blitGui(WikiConstants.TEX_WIDGETS, x, y, iconU, iconV, 16, 16);
        host.registerClick(x, y, 16, 16, onClick);
        if (hovered && tooltip != null) {
            host.setTooltip(List.of(tooltip));
        }
    }

    private static int nextTokenEnd(String text, int start) {
        char first = text.charAt(start);
        if (Character.isWhitespace(first) || isCjkOrPunct(first)) {
            return start + 1;
        }
        int i = start + 1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c) || isCjkOrPunct(c)) {
                break;
            }
            i++;
        }
        return i;
    }

    private static boolean isCjkOrPunct(char c) {
        Character.UnicodeBlock ub = Character.UnicodeBlock.of(c);
        return ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || ub == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
                || ub == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || ub == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS;
    }

    private static int measurePlainWrappedHeight(WikiCanvas canvas, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return 12;
        }
        int lineH = Math.max(12, canvas.lineHeight() + 3);
        int lines = 1;
        int curW = 0;
        int idx = 0;
        while (idx < text.length()) {
            if (text.charAt(idx) == '\n') {
                lines++;
                curW = 0;
                idx++;
                continue;
            }
            int end = nextTokenEnd(text, idx);
            int tw = canvas.fontWidth(text.substring(idx, end));
            if (curW > 0 && curW + tw > maxWidth) {
                lines++;
                curW = tw;
            } else {
                curW += tw;
            }
            idx = end;
        }
        return lines * lineH;
    }

    private static int resolveColor(TextStyle style, int defaultColor) {
        if (style == null || !style.hasColor()) {
            return defaultColor;
        }
        return 0xFF000000 | style.resolveRgb(defaultColor & 0xFFFFFF);
    }

    private static Component applyStyle(MutableComponent base, TextStyle style) {
        if (style == null || style.isEmpty()) {
            return base;
        }
        if (style.bold()) {
            base = base.withStyle(ChatFormatting.BOLD);
        }
        if (style.italic()) {
            base = base.withStyle(ChatFormatting.ITALIC);
        }
        if (style.underlined()) {
            base = base.withStyle(ChatFormatting.UNDERLINE);
        }
        if (style.strikethrough()) {
            base = base.withStyle(ChatFormatting.STRIKETHROUGH);
        }
        if (style.obfuscated()) {
            base = base.withStyle(ChatFormatting.OBFUSCATED);
        }
        return base;
    }

    private static boolean isInside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
