package com.wikiera.neoforge;

import com.wikiera.mc.VanillaRecipeView;
import com.wikiera.mc.WikiClientRuntime;
import com.wikiera.mc.WikiConstants;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NeoForge 1.21.1 version-specific bindings.
 */
public final class NeoForgeVersion {
    private static final Logger LOG = LoggerFactory.getLogger(NeoForgeVersion.class);

    private NeoForgeVersion() {}

    public static void installCommonHooks(IEventBus gameBus) {
        // 1.21.1 syncs full RecipeManager to clients automatically.
    }

    public static Item createHandbookItem(Item.Properties properties) {
        return new Item(properties) {
            @Override
            public InteractionResultHolder<ItemStack> use(
                    Level level, Player player, InteractionHand hand) {
                ItemStack stack = player.getItemInHand(hand);
                if (level.isClientSide()) {
                    WikiClientRuntime.get().openWiki(null);
                } else if (player instanceof ServerPlayer serverPlayer) {
                    awardHandbook(serverPlayer, "read");
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }

            @Override
            public InteractionResult useOn(UseOnContext context) {
                Player player = context.getPlayer();
                if (player != null && player.isShiftKeyDown()) {
                    if (context.getLevel().isClientSide()) {
                        Block block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
                        WikiClientRuntime.get().openForBlockOrNotify(player, block);
                    } else if (player instanceof ServerPlayer serverPlayer) {
                        awardHandbook(serverPlayer, "inspect");
                    }
                    return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
                }
                return InteractionResult.PASS;
            }
        };
    }

    /** Look up the current data pack entry so a reload or a disabled advancement is safe. */
    private static void awardHandbook(ServerPlayer player, String name) {
        var server = player.getServer();
        if (server == null) return;
        var entry = server.getAdvancements().get(
                ResourceLocation.fromNamespaceAndPath("wikiera", "handbook/" + name));
        if (entry != null && entry.value().criteria().containsKey("used")) {
            player.getAdvancements().award(entry, "used");
        }
    }

    public static boolean hasReceivedHandbook(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return persisted.getBoolean(WikiConstants.PERSISTED_GIVEN_KEY);
    }

    public static void markReceivedHandbook(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(WikiConstants.PERSISTED_GIVEN_KEY, true);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static final class Client {
        private Client() {}

        public static void installClientHooks(IEventBus gameBus) {
            // No extra 1.21.1 client hooks required.
        }

        public static KeyMapping createOpenWikiKey() {
            return new KeyMapping(
                    WikiConstants.KEY_OPEN_WIKI,
                    KeyConflictContext.UNIVERSAL,
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_H,
                    WikiConstants.KEY_CATEGORY);
        }

        public static void registerReloadListener(IEventBus modBus, String listenerId) {
            SimplePreparableReloadListener<List<WikiClientRuntime.RawResource>> listener =
                    new SimplePreparableReloadListener<>() {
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
                    };
            modBus.addListener(
                    RegisterClientReloadListenersEvent.class,
                    event -> event.registerReloadListener(listener));
        }

        public static ItemStack resolveItem(String itemId, int count) {
            if (itemId == null || itemId.isBlank()) {
                return ItemStack.EMPTY;
            }
            ResourceLocation loc = ResourceLocation.tryParse(itemId.trim());
            if (loc == null) {
                return ItemStack.EMPTY;
            }
            return BuiltInRegistries.ITEM
                    .getOptional(loc)
                    .map(item -> new ItemStack(item, Math.max(1, count)))
                    .orElse(ItemStack.EMPTY);
        }

        public static String itemIdOf(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return "";
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return key == null ? "" : key.toString();
        }

        public static String blockIdOf(Block block) {
            if (block == null) {
                return "";
            }
            Item item = block.asItem();
            if (item != null && item != net.minecraft.world.item.Items.AIR) {
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
                if (itemKey != null) {
                    return itemKey.toString();
                }
            }
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            return key == null ? "" : key.toString();
        }

        public static Screen createWikiScreen(String anchorOrNull) {
            return new WikiScreen1211(anchorOrNull);
        }

        public static List<VanillaRecipeView> queryVanillaRecipes(String itemId, boolean usesMode) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.level == null || itemId == null || itemId.isBlank()) {
                return Collections.emptyList();
            }
            ItemStack target = resolveItem(itemId, 1);
            if (target.isEmpty()) {
                return Collections.emptyList();
            }
            RecipeManager manager = mc.level.getRecipeManager();
            var registries = mc.level.registryAccess();
            List<VanillaRecipeView> out = new ArrayList<>();

            for (RecipeHolder<CraftingRecipe> holder :
                    manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                CraftingRecipe recipe = holder.value();
                ItemStack result = recipe.getResultItem(registries);
                if (result.isEmpty()) {
                    continue;
                }
                List<List<ItemStack>> grid = toCraftingGrid(recipe);
                if (matchesMode(target, itemId, result, grid, usesMode)) {
                    VanillaRecipeView.Kind kind =
                            recipe instanceof ShapedRecipe
                                    ? VanillaRecipeView.Kind.CRAFTING_SHAPED
                                    : VanillaRecipeView.Kind.CRAFTING_SHAPELESS;
                    out.add(
                            new VanillaRecipeView(
                                    holder.id().toString(),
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
                    target,
                    itemId,
                    usesMode,
                    out);
            collectCooking(
                    manager.getAllRecipesFor(RecipeType.BLASTING),
                    VanillaRecipeView.Kind.BLASTING,
                    registries,
                    target,
                    itemId,
                    usesMode,
                    out);
            collectCooking(
                    manager.getAllRecipesFor(RecipeType.SMOKING),
                    VanillaRecipeView.Kind.SMOKING,
                    registries,
                    target,
                    itemId,
                    usesMode,
                    out);
            return out;
        }

        private static <T extends AbstractCookingRecipe> void collectCooking(
                List<RecipeHolder<T>> holders,
                VanillaRecipeView.Kind kind,
                net.minecraft.core.RegistryAccess registries,
                ItemStack target,
                String targetId,
                boolean usesMode,
                List<VanillaRecipeView> out) {
            for (RecipeHolder<T> holder : holders) {
                T recipe = holder.value();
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
                if (matchesMode(target, targetId, result, inputs, usesMode)) {
                    out.add(
                            new VanillaRecipeView(
                                    holder.id().toString(),
                                    kind,
                                    inputs,
                                    result.copy(),
                                    recipe.getCookingTime(),
                                    recipe.getExperience()));
                }
            }
        }

        private static List<List<ItemStack>> toCraftingGrid(CraftingRecipe recipe) {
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

        private static List<ItemStack> ingredientStacks(Ingredient ingredient) {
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

        private static boolean matchesMode(
                ItemStack target,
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
    }
}
