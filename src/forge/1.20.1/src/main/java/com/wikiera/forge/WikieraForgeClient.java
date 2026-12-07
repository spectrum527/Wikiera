package com.wikiera.forge;

import com.mojang.blaze3d.platform.InputConstants;
import com.wikiera.mc.VanillaRecipeView;
import com.wikiera.mc.WikiClientRuntime;
import com.wikiera.mc.WikiConstants;
import com.wikiera.mc.WikiPlatformHost;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Physical-client wiring for Forge 1.20.1.
 */
public final class WikieraForgeClient {
    private static final Logger LOG = LoggerFactory.getLogger(WikieraForgeClient.class);

    private KeyMapping openWikiKey;
    private InputConstants.Key handledScreenKey = InputConstants.UNKNOWN;

    private WikieraForgeClient() {}

    public static void install(IEventBus modBus, IEventBus gameBus) {
        WikieraForgeClient client = new WikieraForgeClient();
        WikiPlatformHost.Holder.register(client.createHost());

        modBus.addListener(client::onRegisterKeys);
        modBus.addListener(client::onRegisterReloadListeners);
        gameBus.addListener(client::onScreenKeyPressed);
        gameBus.addListener(client::onWorldKeyInput);
        gameBus.addListener(
                (TickEvent.ClientTickEvent event) -> {
                    if (event.phase == TickEvent.Phase.END) {
                        client.handledScreenKey = InputConstants.UNKNOWN;
                    }
                });
    }

    private void onRegisterKeys(RegisterKeyMappingsEvent event) {
        openWikiKey =
                new KeyMapping(
                        WikiConstants.KEY_OPEN_WIKI,
                        KeyConflictContext.UNIVERSAL,
                        InputConstants.Type.KEYSYM,
                        GLFW.GLFW_KEY_H,
                        WikiConstants.KEY_CATEGORY);
        event.register(openWikiKey);
    }

    private void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(
                new SimplePreparableReloadListener<List<WikiClientRuntime.RawResource>>() {
                    @Override
                    protected List<WikiClientRuntime.RawResource> prepare(
                            ResourceManager manager, ProfilerFiller profiler) {
                        List<WikiClientRuntime.RawResource> loaded = new ArrayList<>();
                        Map<ResourceLocation, Resource> found =
                                manager.listResources(
                                        "era_wiki", loc -> loc.getPath().endsWith(".json"));
                        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                            ResourceLocation loc = entry.getKey();
                            String rel = loc.getPath();
                            if (rel.startsWith("era_wiki/")) {
                                rel = rel.substring("era_wiki/".length());
                            }
                            try (BufferedReader reader = entry.getValue().openAsReader()) {
                                StringBuilder sb = new StringBuilder();
                                String line;
                                while ((line = reader.readLine()) != null) {
                                    sb.append(line).append('\n');
                                }
                                loaded.add(
                                        new WikiClientRuntime.RawResource(
                                                loc.getNamespace(), rel, sb.toString()));
                            } catch (IOException ex) {
                                LOG.warn("Failed to read era_wiki resource {}", loc, ex);
                            }
                        }
                        return loaded;
                    }

                    @Override
                    protected void apply(
                            List<WikiClientRuntime.RawResource> prepared,
                            ResourceManager manager,
                            ProfilerFiller profiler) {
                        WikiClientRuntime.get().reloadFromResources(prepared);
                    }
                });
    }

    private void onScreenKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        InputConstants.Key key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        handledScreenKey = key;
        if (openWikiKey == null || !openWikiKey.isActiveAndMatches(key)) {
            return;
        }
        if (event.getScreen() instanceof AbstractContainerScreen<?> containerScreen) {
            Slot hovered = containerScreen.getSlotUnderMouse();
            if (hovered != null && hovered.hasItem()) {
                if (WikiClientRuntime.get().openForHoveredItem(hovered.getItem())) {
                    event.setCanceled(true);
                }
            }
        }
    }

    private void onWorldKeyInput(InputEvent.Key event) {
        InputConstants.Key key = InputConstants.getKey(event.getKey(), event.getScanCode());
        boolean fromScreen = key.equals(handledScreenKey);
        handledScreenKey = InputConstants.UNKNOWN;
        if (fromScreen || event.getAction() != InputConstants.PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null
                || mc.level == null
                || mc.screen != null
                || mc.getOverlay() != null
                || openWikiKey == null
                || !openWikiKey.isActiveAndMatches(key)) {
            return;
        }
        WikiClientRuntime.get().openWiki(null);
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
                return mc.options.languageCode.toLowerCase(Locale.ROOT);
            }

            @Override
            public Path configDirectory() {
                return FMLPaths.CONFIGDIR.get();
            }

            @Override
            public ItemStack resolveItem(String itemId, int count) {
                if (itemId == null || itemId.isBlank()) {
                    return ItemStack.EMPTY;
                }
                ResourceLocation loc = ResourceLocation.tryParse(itemId.trim());
                if (loc == null) {
                    return ItemStack.EMPTY;
                }
                Item item = ForgeRegistries.ITEMS.getValue(loc);
                if (item == null || item == Items.AIR) {
                    return ItemStack.EMPTY;
                }
                return new ItemStack(item, Math.max(1, count));
            }

            @Override
            public String itemIdOf(ItemStack stack) {
                if (stack == null || stack.isEmpty()) {
                    return "";
                }
                ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
                return key == null ? "" : key.toString();
            }

            @Override
            public String blockIdOf(Block block) {
                if (block == null) {
                    return "";
                }
                Item item = block.asItem();
                if (item != null && item != Items.AIR) {
                    ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(item);
                    if (itemKey != null) {
                        return itemKey.toString();
                    }
                }
                ResourceLocation key = ForgeRegistries.BLOCKS.getKey(block);
                return key == null ? "" : key.toString();
            }

            @Override
            public String keyDisplayName(String translationKey) {
                if (translationKey == null || translationKey.isEmpty()) {
                    return "";
                }
                if (openWikiKey != null && WikiConstants.KEY_OPEN_WIKI.equals(translationKey)) {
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
                    mc.setScreen(new WikiScreen1201(anchorOrNull));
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
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.gui != null && message != null) {
                    mc.gui.setOverlayMessage(message, false);
                }
            }

            @Override
            public List<VanillaRecipeView> queryVanillaRecipes(String itemId, boolean usesMode) {
                Minecraft mc = Minecraft.getInstance();
                if (mc == null || mc.level == null || itemId == null || itemId.isBlank()) {
                    return Collections.emptyList();
                }
                RecipeManager manager = mc.level.getRecipeManager();
                RegistryAccess registries = mc.level.registryAccess();
                List<VanillaRecipeView> out = new ArrayList<>();

                for (CraftingRecipe recipe : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                    ItemStack result = recipe.getResultItem(registries);
                    if (result.isEmpty()) {
                        continue;
                    }
                    List<List<ItemStack>> grid = toCraftingGrid(recipe);
                    if (matchesMode(itemId, result, grid, usesMode)) {
                        VanillaRecipeView.Kind kind =
                                recipe instanceof ShapedRecipe
                                        ? VanillaRecipeView.Kind.CRAFTING_SHAPED
                                        : VanillaRecipeView.Kind.CRAFTING_SHAPELESS;
                        out.add(
                                new VanillaRecipeView(
                                        recipe.getId().toString(),
                                        kind,
                                        grid,
                                        result.copy(),
                                        0,
                                        0.0F));
                    }
                }

                collectCooking(
                        manager.getAllRecipesFor(RecipeType.SMELTING),
                        VanillaRecipeView.Kind.SMELTING,
                        registries,
                        itemId,
                        usesMode,
                        out);
                collectCooking(
                        manager.getAllRecipesFor(RecipeType.BLASTING),
                        VanillaRecipeView.Kind.BLASTING,
                        registries,
                        itemId,
                        usesMode,
                        out);
                collectCooking(
                        manager.getAllRecipesFor(RecipeType.SMOKING),
                        VanillaRecipeView.Kind.SMOKING,
                        registries,
                        itemId,
                        usesMode,
                        out);
                return out;
            }

            private <T extends AbstractCookingRecipe> void collectCooking(
                    List<T> recipes,
                    VanillaRecipeView.Kind kind,
                    RegistryAccess registries,
                    String targetId,
                    boolean usesMode,
                    List<VanillaRecipeView> out) {
                for (T recipe : recipes) {
                    ItemStack result = recipe.getResultItem(registries);
                    if (result.isEmpty()) {
                        continue;
                    }
                    List<List<ItemStack>> inputs = new ArrayList<>(1);
                    if (!recipe.getIngredients().isEmpty()) {
                        inputs.add(ingredientStacks(recipe.getIngredients().get(0)));
                    } else {
                        inputs.add(Collections.emptyList());
                    }
                    if (matchesMode(targetId, result, inputs, usesMode)) {
                        out.add(
                                new VanillaRecipeView(
                                        recipe.getId().toString(),
                                        kind,
                                        inputs,
                                        result.copy(),
                                        recipe.getCookingTime(),
                                        recipe.getExperience()));
                    }
                }
            }

            private List<List<ItemStack>> toCraftingGrid(CraftingRecipe recipe) {
                List<List<ItemStack>> grid = new ArrayList<>(9);
                for (int i = 0; i < 9; i++) {
                    grid.add(Collections.emptyList());
                }
                var ingredients = recipe.getIngredients();
                if (recipe instanceof ShapedRecipe shaped) {
                    int w = shaped.getWidth();
                    int h = shaped.getHeight();
                    for (int r = 0; r < h && r < 3; r++) {
                        for (int c = 0; c < w && c < 3; c++) {
                            int idx = r * w + c;
                            if (idx < ingredients.size()) {
                                grid.set(r * 3 + c, ingredientStacks(ingredients.get(idx)));
                            }
                        }
                    }
                } else {
                    for (int i = 0; i < ingredients.size() && i < 9; i++) {
                        grid.set(i, ingredientStacks(ingredients.get(i)));
                    }
                }
                return grid;
            }

            private List<ItemStack> ingredientStacks(Ingredient ingredient) {
                if (ingredient == null || ingredient.isEmpty()) {
                    return Collections.emptyList();
                }
                ItemStack[] items = ingredient.getItems();
                List<ItemStack> list = new ArrayList<>(items.length);
                for (ItemStack s : items) {
                    if (s != null && !s.isEmpty()) {
                        list.add(s.copy());
                    }
                }
                return list;
            }

            private boolean matchesMode(
                    String targetId,
                    ItemStack result,
                    List<List<ItemStack>> inputs,
                    boolean usesMode) {
                if (!usesMode) {
                    return targetId.equals(itemIdOf(result));
                }
                for (List<ItemStack> slot : inputs) {
                    for (ItemStack candidate : slot) {
                        if (targetId.equals(itemIdOf(candidate))) {
                            return true;
                        }
                    }
                }
                return false;
            }
        };
    }
}
