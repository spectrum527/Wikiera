package com.wikiera.mc;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Platform-specific hooks supplied by Forge 1.19.2, NeoForge 1.21.1, and NeoForge 26.x
 * so {@code src/minecraft/shared} remains 100% Java 17 and version-agnostic.
 */
public interface WikiPlatformHost {

    /** Returns {@code true} if the given mod ID is currently loaded. */
    boolean isModLoaded(String modId);

    /** Returns the active Minecraft client language code in lowercase (e.g. {@code zh_cn}). */
    String currentLanguageCode();

    /** Returns the Minecraft {@code config/} directory path. */
    Path configDirectory();

    /** Resolves a {@code namespace:path} item ID to an {@link ItemStack} (empty if unknown). */
    ItemStack resolveItem(String itemId, int count);

    /** Returns the canonical {@code namespace:path} ID of an {@link ItemStack}, or empty string. */
    String itemIdOf(ItemStack stack);

    /** Returns the canonical {@code namespace:path} item/block ID of a {@link Block}, or empty string. */
    String blockIdOf(Block block);

    /** Resolves a Minecraft key mapping translation key (e.g. {@code key.wikiera.open_wiki}) to its display label. */
    String keyDisplayName(String translationKey);

    /** Opens the native Wiki screen, optionally navigating immediately to {@code anchor}. */
    void openWikiScreen(String anchorOrNull);

    /** Plays the standard UI click sound. */
    void playClickSound();

    /** Displays a short status message in the client action bar / overlay. */
    void showActionBarMessage(net.minecraft.network.chat.Component message);

    /**
     * Queries vanilla crafting (3x3 shaped/shapeless) and smelting/blasting/smoking recipes
     * from the active client world.
     *
     * @param itemId canonical item ID
     * @param usesMode {@code false} to find recipes producing {@code itemId}, {@code true} to find recipes consuming it
     */
    default List<VanillaRecipeView> queryVanillaRecipes(String itemId, boolean usesMode) {
        return Collections.emptyList();
    }

    /** Holder for the active platform host registered at client initialization. */
    final class Holder {
        private static volatile WikiPlatformHost active;

        private Holder() {}

        public static void register(WikiPlatformHost host) {
            active = host;
        }

        public static WikiPlatformHost get() {
            return active;
        }
    }
}
