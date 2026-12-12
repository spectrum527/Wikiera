package com.wikiera.mc;

import com.wikiera.core.text.TextMetrics;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Version-neutral 2D drawing surface bridged to Forge 1.19.2 ({@code PoseStack}), NeoForge 1.21.1
 * ({@code GuiGraphics}), and NeoForge 26.x ({@code GuiGraphicsExtractor}). All coordinates passed
 * to drawing methods are screen-space pixels unless noted otherwise.
 */
public interface WikiCanvas extends TextMetrics {

    /**
     * Draws a textured region from a 256x256 GUI atlas located at
     * {@code assets/wikiera/textures/gui/<guiName>.png}.
     */
    default void blitGui(String guiName, int x, int y, int u, int v, int width, int height) {
        blit("wikiera:textures/gui/" + guiName + ".png", x, y, u, v, width, height, 256, 256);
    }

    /**
     * Draws a textured region from an arbitrary {@code namespace:path} texture.
     */
    void blit(
            String textureId,
            int x,
            int y,
            int u,
            int v,
            int width,
            int height,
            int textureWidth,
            int textureHeight);

    /**
     * Draws a scaled/stretched textured region from an arbitrary {@code namespace:path} texture.
     */
    void blitStretched(
            String textureId,
            int x,
            int y,
            int drawWidth,
            int drawHeight,
            int u,
            int v,
            int regionWidth,
            int regionHeight,
            int textureWidth,
            int textureHeight);

    /**
     * Draws a 9-slice panel from a 256x256 GUI atlas where the source patch is
     * {@code patchSize x patchSize} at {@code (u, v)} with {@code border}-pixel corners/edges.
     */
    default void nineSlice(
            String guiName,
            int x,
            int y,
            int width,
            int height,
            int u,
            int v,
            int patchSize,
            int border) {
        if (width <= 0 || height <= 0) {
            return;
        }
        String tex = "wikiera:textures/gui/" + guiName + ".png";
        int b = Math.min(border, Math.min(width / 2, height / 2));
        int srcCenter = patchSize - border * 2;
        int dstCenterW = width - b * 2;
        int dstCenterH = height - b * 2;

        // 4 corners
        blitStretched(tex, x, y, b, b, u, v, border, border, 256, 256);
        blitStretched(
                tex, x + width - b, y, b, b, u + patchSize - border, v, border, border, 256, 256);
        blitStretched(
                tex, x, y + height - b, b, b, u, v + patchSize - border, border, border, 256, 256);
        blitStretched(
                tex,
                x + width - b,
                y + height - b,
                b,
                b,
                u + patchSize - border,
                v + patchSize - border,
                border,
                border,
                256,
                256);

        // Top & bottom edges
        if (dstCenterW > 0) {
            blitStretched(tex, x + b, y, dstCenterW, b, u + border, v, srcCenter, border, 256, 256);
            blitStretched(
                    tex,
                    x + b,
                    y + height - b,
                    dstCenterW,
                    b,
                    u + border,
                    v + patchSize - border,
                    srcCenter,
                    border,
                    256,
                    256);
        }
        // Left & right edges
        if (dstCenterH > 0) {
            blitStretched(tex, x, y + b, b, dstCenterH, u, v + border, border, srcCenter, 256, 256);
            blitStretched(
                    tex,
                    x + width - b,
                    y + b,
                    b,
                    dstCenterH,
                    u + patchSize - border,
                    v + border,
                    border,
                    srcCenter,
                    256,
                    256);
        }
        // Center fill
        if (dstCenterW > 0 && dstCenterH > 0) {
            blitStretched(
                    tex,
                    x + b,
                    y + b,
                    dstCenterW,
                    dstCenterH,
                    u + border,
                    v + border,
                    srcCenter,
                    srcCenter,
                    256,
                    256);
        }
    }

    /** Fills rectangle {@code [x1, y1) .. [x2, y2)} with an ARGB color. */
    void fill(int x1, int y1, int x2, int y2, int argbColor);

    /** Draws a 1-pixel rectangle outline. */
    default void outline(int x, int y, int width, int height, int argbColor) {
        if (width <= 0 || height <= 0) {
            return;
        }
        fill(x, y, x + width, y + 1, argbColor);
        fill(x, y + height - 1, x + width, y + height, argbColor);
        fill(x, y, x + 1, y + height, argbColor);
        fill(x + width - 1, y, x + width, y + height, argbColor);
    }

    /** Draws a plain string at {@code (x, y)}. */
    void text(String text, int x, int y, int argbColor, boolean shadow);

    /** Draws a formatted {@link Component} at {@code (x, y)}. */
    void text(Component text, int x, int y, int argbColor, boolean shadow);

    /** Draws a plain string clipped cleanly to {@code maxWidth} pixels with an ellipsis if needed. */
    default void clippedText(
            String text, int x, int y, int maxWidth, int argbColor, boolean shadow) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return;
        }
        if (fontWidth(text) <= maxWidth) {
            text(text, x, y, argbColor, shadow);
            return;
        }
        int ellW = fontWidth("...");
        if (maxWidth <= ellW) {
            text(plainSubstrByWidth(text, maxWidth), x, y, argbColor, shadow);
            return;
        }
        text(plainSubstrByWidth(text, maxWidth - ellW) + "...", x, y, argbColor, shadow);
    }

    /** Draws a plain string scaled by {@code scale} at {@code (x, y)}. */
    void scaledText(String text, int x, int y, float scale, int argbColor, boolean shadow);

    /** Draws a heading at its display scale and returns the space occupied by all lines. */
    default int wrappedHeading(String title, int x, int y, int width, float scale) {
        int step = (int) Math.ceil(lineHeight() * scale) + 2;
        int height = 0;
        for (String line : wrapText(title, (int) (width / scale))) {
            scaledText(line, x, y + height, scale, WikiTheme.CONTENT_HEADING, false);
            height += step;
        }
        return height;
    }

    /** Renders an {@link ItemStack} icon at {@code (x, y)}. */
    void item(ItemStack stack, int x, int y);

    /** Renders count/durability overlay decorations for an {@link ItemStack}. */
    void itemDecorations(ItemStack stack, int x, int y, String countOverride);

    /** Queues or renders a multi-line component tooltip at {@code (mouseX, mouseY)}. */
    void tooltip(List<Component> lines, int mouseX, int mouseY);

    /** Queues or renders a full item tooltip (with optional extra lines) at {@code (mouseX, mouseY)}. */
    void itemTooltip(ItemStack stack, List<Component> extraLines, int mouseX, int mouseY);

    /** Enables scissor clipping to {@code [x1, y1) .. [x2, y2)} in GUI coordinates. */
    void enableScissor(int x1, int y1, int x2, int y2);

    /** Disables the active scissor clip. */
    void disableScissor();

    /** Returns pixel width of a {@link Component} in the active Minecraft font. */
    int fontWidth(Component text);
}
