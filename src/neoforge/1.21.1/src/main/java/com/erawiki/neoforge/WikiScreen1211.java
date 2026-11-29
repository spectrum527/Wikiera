package com.erawiki.neoforge;

import com.erawiki.mc.WikiCanvas;
import com.erawiki.mc.WikiScreenController;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * Thin NeoForge 1.21.1 {@link Screen} shell delegating all layout, rendering, and input to
 * {@link WikiScreenController} via {@link WikiCanvas}.
 */
public final class WikiScreen1211 extends Screen {

    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();
    private final WikiScreenController controller;

    public WikiScreen1211(String initialAnchor) {
        super(Component.translatable("gui.wikiera.title"));
        this.controller = new WikiScreenController(initialAnchor);
    }

    @Override
    protected void init() {
        super.init();
        controller.init(this.width, this.height);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        controller.render(wrapCanvas(g), mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (controller.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (controller.mouseReleased(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(
            double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (controller.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (controller.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (controller.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (controller.isSearchFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (controller.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void onClose() {
        controller.onClose();
        super.onClose();
    }

    private static ResourceLocation texture(String textureId) {
        return TEXTURES.computeIfAbsent(textureId, ResourceLocation::tryParse);
    }

    private WikiCanvas wrapCanvas(GuiGraphics g) {
        return new WikiCanvas() {
            @Override
            public void blit(
                    String textureId,
                    int x,
                    int y,
                    int u,
                    int v,
                    int width,
                    int height,
                    int textureWidth,
                    int textureHeight) {
                ResourceLocation loc = texture(textureId);
                if (loc == null || width <= 0 || height <= 0) {
                    return;
                }
                g.blit(loc, x, y, (float) u, (float) v, width, height, textureWidth, textureHeight);
            }

            @Override
            public void blitStretched(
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
                    int textureHeight) {
                ResourceLocation loc = texture(textureId);
                if (loc == null || drawWidth <= 0 || drawHeight <= 0) {
                    return;
                }
                g.blit(
                        loc,
                        x,
                        y,
                        drawWidth,
                        drawHeight,
                        (float) u,
                        (float) v,
                        regionWidth,
                        regionHeight,
                        textureWidth,
                        textureHeight);
            }

            @Override
            public void fill(int x1, int y1, int x2, int y2, int argbColor) {
                g.fill(x1, y1, x2, y2, argbColor);
            }

            @Override
            public void text(String text, int x, int y, int argbColor, boolean shadow) {
                if (text != null) {
                    g.drawString(font, text, x, y, argbColor, shadow);
                }
            }

            @Override
            public void text(Component text, int x, int y, int argbColor, boolean shadow) {
                if (text != null) {
                    g.drawString(font, text, x, y, argbColor, shadow);
                }
            }

            @Override
            public void scaledText(
                    String text, int x, int y, float scale, int argbColor, boolean shadow) {
                if (text == null || text.isEmpty() || scale <= 0.0F) {
                    return;
                }
                g.pose().pushPose();
                g.pose().translate(x, y, 0.0F);
                g.pose().scale(scale, scale, 1.0F);
                g.drawString(font, text, 0, 0, argbColor, shadow);
                g.pose().popPose();
            }

            @Override
            public void item(ItemStack stack, int x, int y) {
                if (stack != null && !stack.isEmpty()) {
                    g.renderItem(stack, x, y);
                }
            }

            @Override
            public void itemDecorations(ItemStack stack, int x, int y, String countOverride) {
                if (stack != null && !stack.isEmpty()) {
                    g.renderItemDecorations(font, stack, x, y, countOverride);
                }
            }

            @Override
            public void tooltip(List<Component> lines, int mouseX, int mouseY) {
                if (lines != null && !lines.isEmpty()) {
                    g.renderComponentTooltip(font, lines, mouseX, mouseY);
                }
            }

            @Override
            public void itemTooltip(
                    ItemStack stack, List<Component> extraLines, int mouseX, int mouseY) {
                if (stack == null || stack.isEmpty()) {
                    return;
                }
                List<Component> lines =
                        new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
                if (extraLines != null) {
                    lines.addAll(extraLines);
                }
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
            }

            @Override
            public void enableScissor(int x1, int y1, int x2, int y2) {
                g.enableScissor(x1, y1, x2, y2);
            }

            @Override
            public void disableScissor() {
                g.disableScissor();
            }

            @Override
            public int fontWidth(String text) {
                return text == null ? 0 : font.width(text);
            }

            @Override
            public int fontWidth(Component text) {
                return text == null ? 0 : font.width(text);
            }

            @Override
            public int lineHeight() {
                return font.lineHeight;
            }

            @Override
            public String plainSubstrByWidth(String text, int maxWidth) {
                return text == null || maxWidth <= 0 ? "" : font.plainSubstrByWidth(text, maxWidth);
            }
        };
    }
}
