package com.wikiera.neoforge;

import com.wikiera.mc.WikiCanvas;
import com.wikiera.mc.WikiScreenController;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * Thin NeoForge 26.x (26.1.2 & 26.2) {@link Screen} shell delegating all layout, rendering,
 * and input to {@link WikiScreenController} via {@link WikiCanvas}.
 */
public final class WikiScreen26x extends Screen {

    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private final WikiScreenController controller;

    public WikiScreen26x(String initialAnchor) {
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        controller.render(wrapCanvas(g), mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (controller.mouseClicked(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (controller.mouseReleased(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (controller.mouseDragged(event.x(), event.y(), event.button(), dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (controller.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (controller.keyPressed(event.key(), event.scancode(), event.modifiers())) {
            return true;
        }
        if (controller.isSearchFocused() && event.key() != GLFW.GLFW_KEY_ESCAPE) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (controller.charTyped((char) event.codepoint(), 0)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        controller.onClose();
        super.onClose();
    }

    private static Identifier texture(String textureId) {
        return TEXTURES.computeIfAbsent(textureId, Identifier::tryParse);
    }

    private WikiCanvas wrapCanvas(GuiGraphicsExtractor g) {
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
                Identifier id = texture(textureId);
                if (id == null || width <= 0 || height <= 0) {
                    return;
                }
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        id,
                        x,
                        y,
                        (float) u,
                        (float) v,
                        width,
                        height,
                        textureWidth,
                        textureHeight);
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
                Identifier id = texture(textureId);
                if (id == null || drawWidth <= 0 || drawHeight <= 0) {
                    return;
                }
                g.blit(
                        RenderPipelines.GUI_TEXTURED,
                        id,
                        x,
                        y,
                        (float) u,
                        (float) v,
                        drawWidth,
                        drawHeight,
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
                    g.text(font, text, x, y, argbColor, shadow);
                }
            }

            @Override
            public void text(Component text, int x, int y, int argbColor, boolean shadow) {
                if (text != null) {
                    g.text(font, text, x, y, argbColor, shadow);
                }
            }

            @Override
            public void scaledText(
                    String text, int x, int y, float scale, int argbColor, boolean shadow) {
                if (text == null || text.isEmpty() || scale <= 0.0F) {
                    return;
                }
                g.pose().pushMatrix();
                g.pose().translate((float) x, (float) y);
                g.pose().scale(scale, scale);
                g.text(font, text, 0, 0, argbColor, shadow);
                g.pose().popMatrix();
            }

            @Override
            public void item(ItemStack stack, int x, int y) {
                if (stack != null && !stack.isEmpty()) {
                    g.item(stack, x, y);
                }
            }

            @Override
            public void itemDecorations(ItemStack stack, int x, int y, String countOverride) {
                if (stack != null && !stack.isEmpty()) {
                    g.itemDecorations(font, stack, x, y, countOverride);
                }
            }

            @Override
            public void tooltip(List<Component> lines, int mouseX, int mouseY) {
                if (lines != null && !lines.isEmpty()) {
                    g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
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
                g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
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
