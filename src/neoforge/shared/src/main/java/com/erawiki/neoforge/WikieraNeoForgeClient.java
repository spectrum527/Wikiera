package com.erawiki.neoforge;

import com.erawiki.mc.VanillaRecipeView;
import com.erawiki.mc.WikiClientRuntime;
import com.erawiki.mc.WikiConstants;
import com.erawiki.mc.WikiPlatformHost;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Physical-client wiring shared by NeoForge 1.21.1, 26.1.2, and 26.2.
 */
public final class WikieraNeoForgeClient {

    private final KeyMapping openWikiKey = NeoForgeVersion.Client.createOpenWikiKey();
    private InputConstants.Key handledScreenKey = InputConstants.UNKNOWN;

    private WikieraNeoForgeClient() {}

    public static void install(IEventBus modBus, IEventBus gameBus) {
        WikieraNeoForgeClient client = new WikieraNeoForgeClient();
        WikiPlatformHost.Holder.register(client.createHost());

        modBus.addListener(
                RegisterKeyMappingsEvent.class, event -> event.register(client.openWikiKey));
        NeoForgeVersion.Client.registerReloadListener(modBus, WikiConstants.RELOAD_LISTENER_ID);
        NeoForgeVersion.Client.installClientHooks(gameBus);

        gameBus.addListener(ScreenEvent.KeyPressed.Pre.class, client::onScreenKeyPressed);
        gameBus.addListener(InputEvent.Key.class, client::onWorldKeyInput);
        gameBus.addListener(
                ClientTickEvent.Post.class,
                event -> client.handledScreenKey = InputConstants.UNKNOWN);
    }

    private WikiPlatformHost createHost() {
        return new WikiPlatformHost() {
            @Override
            public boolean isModLoaded(String modId) {
                return modId == null || modId.isEmpty() || ModList.get().isLoaded(modId);
            }

            @Override
            public String currentLanguageCode() {
                Minecraft mc = Minecraft.getInstance();
                if (mc == null || mc.options == null || mc.options.languageCode == null) {
                    return "en_us";
                }
                return mc.options.languageCode.toLowerCase(java.util.Locale.ROOT);
            }

            @Override
            public Path configDirectory() {
                return FMLPaths.CONFIGDIR.get();
            }

            @Override
            public ItemStack resolveItem(String itemId, int count) {
                return NeoForgeVersion.Client.resolveItem(itemId, count);
            }

            @Override
            public String itemIdOf(ItemStack stack) {
                return NeoForgeVersion.Client.itemIdOf(stack);
            }

            @Override
            public String blockIdOf(Block block) {
                return NeoForgeVersion.Client.blockIdOf(block);
            }

            @Override
            public String keyDisplayName(String translationKey) {
                if (translationKey == null || translationKey.isEmpty()) {
                    return "";
                }
                if (WikiConstants.KEY_OPEN_WIKI.equals(translationKey)) {
                    return openWikiKey.getTranslatedKeyMessage().getString();
                }
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.options != null) {
                    for (KeyMapping mapping : mc.options.keyMappings) {
                        if (translationKey.equals(mapping.getName())) {
                            return mapping.getTranslatedKeyMessage().getString();
                        }
                    }
                }
                return translationKey;
            }

            @Override
            public void openWikiScreen(String anchorOrNull) {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null) {
                    WikiScreenAccess.open(mc, NeoForgeVersion.Client.createWikiScreen(anchorOrNull));
                }
            }

            @Override
            public void playClickSound() {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.getSoundManager() != null) {
                    mc.getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
            }

            @Override
            public void showActionBarMessage(net.minecraft.network.chat.Component message) {
                WikiScreenAccess.showActionBarMessage(Minecraft.getInstance(), message);
            }

            @Override
            public List<VanillaRecipeView> queryVanillaRecipes(String itemId, boolean usesMode) {
                return NeoForgeVersion.Client.queryVanillaRecipes(itemId, usesMode);
            }
        };
    }

    private void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        InputConstants.Key key = keyboardKey(event.getKeyCode(), event.getScanCode());
        handledScreenKey = key;
        if (!openWikiKey.isActiveAndMatches(key)) {
            return;
        }
        if (event.getScreen() instanceof AbstractContainerScreen<?> containerScreen) {
            Slot hovered = containerScreen.getSlotUnderMouse();
            if (hovered != null && hovered.hasItem()) {
                ItemStack stack = hovered.getItem();
                if (WikiClientRuntime.get().openForHoveredItem(stack)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    private void onWorldKeyInput(InputEvent.Key event) {
        InputConstants.Key key = keyboardKey(event.getKey(), event.getScanCode());
        boolean fromScreen = handledScreenKey.equals(key);
        handledScreenKey = InputConstants.UNKNOWN;
        if (fromScreen || event.getAction() != InputConstants.PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null
                || mc.level == null
                || WikiScreenAccess.hasScreenOrOverlay(mc)
                || !openWikiKey.isActiveAndMatches(key)) {
            return;
        }
        WikiClientRuntime.get().openWiki(null);
    }

    private static InputConstants.Key keyboardKey(int keyCode, int scanCode) {
        return keyCode == InputConstants.UNKNOWN.getValue()
                ? InputConstants.Type.SCANCODE.getOrCreate(scanCode)
                : InputConstants.Type.KEYSYM.getOrCreate(keyCode);
    }
}
