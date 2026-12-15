package com.wikiera.neoforge;

import com.wikiera.mc.VanillaRecipeView;
import com.wikiera.mc.WikiClientRuntime;
import com.wikiera.mc.WikiConstants;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NeoForge 26.x (26.1.2 & 26.2) version-specific bindings.
 */
public final class NeoForgeVersion {
    private static final Logger LOG = LoggerFactory.getLogger(NeoForgeVersion.class);

    private NeoForgeVersion() {}

    public static void installCommonHooks(IEventBus gameBus) {
        gameBus.addListener(
                OnDatapackSyncEvent.class,
                event ->
                        event.sendRecipes(
                                RecipeType.CRAFTING,
                                RecipeType.SMELTING,
                                RecipeType.BLASTING,
                                RecipeType.SMOKING));
    }

    public static Item createHandbookItem(Item.Properties properties) {
        return new Item(properties) {
            @Override
            public InteractionResult use(Level level, Player player, InteractionHand hand) {
                if (level.isClientSide()) {
                    WikiClientRuntime.get().openWiki(null);
                } else if (player instanceof ServerPlayer serverPlayer) {
                    awardHandbook(serverPlayer, "read");
                }
                return InteractionResult.SUCCESS;
            }

            @Override
            public InteractionResult useOn(UseOnContext context) {
                Player player = context.getPlayer();
                if (player != null && player.isShiftKeyDown()) {
                    if (context.getLevel().isClientSide()) {
                        Block block =
                                context.getLevel().getBlockState(context.getClickedPos()).getBlock();
                        WikiClientRuntime.get().openForBlockOrNotify(player, block);
                    } else if (player instanceof ServerPlayer serverPlayer) {
                        awardHandbook(serverPlayer, "inspect");
                    }
                    return InteractionResult.SUCCESS;
                }
                return InteractionResult.PASS;
            }
        };
    }

    /** Look up the current data pack entry so a reload or a disabled advancement is safe. */
    private static void awardHandbook(ServerPlayer player, String name) {
        var server = player.level().getServer();
        if (server == null) return;
        var entry = server.getAdvancements().get(
                Identifier.fromNamespaceAndPath("wikiera", "handbook/" + name));
        if (entry != null && entry.value().criteria().containsKey("used")) {
            player.getAdvancements().award(entry, "used");
        }
    }

    public static boolean hasReceivedHandbook(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        return persisted.getBooleanOr(WikiConstants.PERSISTED_GIVEN_KEY, false);
    }

    public static void markReceivedHandbook(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(WikiConstants.PERSISTED_GIVEN_KEY, true);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static final class Client {
        private record SyncedRecipes(net.minecraft.client.multiplayer.ClientPacketListener connection, RecipeMap recipes) {}
        private static volatile SyncedRecipes syncedRecipes;

        private Client() {}

        public static void installClientHooks(IEventBus gameBus) {
            gameBus.addListener(RecipesReceivedEvent.class, event -> {
                var connection = Minecraft.getInstance().getConnection();
                syncedRecipes = connection == null ? null : new SyncedRecipes(connection, event.getRecipeMap());
            });
            gameBus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> syncedRecipes = null);
        }

        public static KeyMapping createOpenWikiKey() {
            return new KeyMapping(
                    WikiConstants.KEY_OPEN_WIKI,
                    KeyConflictContext.UNIVERSAL,
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_H,
                    KeyMapping.Category.MISC);
        }

        public static void registerReloadListener(IEventBus modBus, String listenerId) {
            SimplePreparableReloadListener<List<WikiClientRuntime.RawResource>> listener =
                    new SimplePreparableReloadListener<>() {
                        @Override
                        protected List<WikiClientRuntime.RawResource> prepare(
                                ResourceManager manager, ProfilerFiller profiler) {
                            List<WikiClientRuntime.RawResource> loaded = new ArrayList<>();
                            Map<Identifier, Resource> found =
                                    manager.listResources(
                                            "era_wiki", id -> id.getPath().endsWith(".json"));
                            for (Map.Entry<Identifier, Resource> entry : found.entrySet()) {
                                Identifier loc = entry.getKey();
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
            Identifier id = Identifier.parse(listenerId);
            modBus.addListener(
                    AddClientReloadListenersEvent.class,
                    event -> event.addListener(id, listener));
        }

        public static ItemStack resolveItem(String itemId, int count) {
            if (itemId == null || itemId.isBlank()) {
                return ItemStack.EMPTY;
            }
            Identifier id = Identifier.tryParse(itemId.trim());
            if (id == null) {
                return ItemStack.EMPTY;
            }
            return BuiltInRegistries.ITEM
                    .getOptional(id)
                    .map(item -> new ItemStack(item, Math.max(1, count)))
                    .orElse(ItemStack.EMPTY);
        }

        public static String itemIdOf(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return "";
            }
            Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return key == null ? "" : key.toString();
        }

        public static String blockIdOf(Block block) {
            if (block == null) {
                return "";
            }
            Item item = block.asItem();
            if (item != null && item != Items.AIR) {
                Identifier itemKey = BuiltInRegistries.ITEM.getKey(item);
                if (itemKey != null) {
                    return itemKey.toString();
                }
            }
            Identifier key = BuiltInRegistries.BLOCK.getKey(block);
            return key == null ? "" : key.toString();
        }

        public static Screen createWikiScreen(String anchorOrNull) {
            return new WikiScreen26x(anchorOrNull);
        }

        public static List<VanillaRecipeView> queryVanillaRecipes(String itemId, boolean usesMode) {
            if (itemId == null || itemId.isBlank()) {
                return Collections.emptyList();
            }
            Collection<RecipeHolder<?>> all = activeRecipes();
            if (all.isEmpty()) {
                return Collections.emptyList();
            }
            List<VanillaRecipeView> out = new ArrayList<>();
            for (RecipeHolder<?> holder : all) {
                Recipe<?> recipe = holder.value();
                String recipeId = holder.id().identifier().toString();
                if (recipe instanceof ShapedRecipe shaped) {
                    ItemStack result = safeAssembleCrafting(shaped);
                    if (result.isEmpty()) {
                        continue;
                    }
                    List<List<ItemStack>> grid = shapedGrid(shaped);
                    if (matchesMode(itemId, result, grid, usesMode)) {
                        out.add(
                                new VanillaRecipeView(
                                        recipeId,
                                        VanillaRecipeView.Kind.CRAFTING_SHAPED,
                                        grid,
                                        result,
                                        0,
                                        0.0F));
                    }
                } else if (recipe instanceof ShapelessRecipe shapeless) {
                    ItemStack result = safeAssembleCrafting(shapeless);
                    if (result.isEmpty()) {
                        continue;
                    }
                    List<List<ItemStack>> grid = shapelessGrid(shapeless);
                    if (matchesMode(itemId, result, grid, usesMode)) {
                        out.add(
                                new VanillaRecipeView(
                                        recipeId,
                                        VanillaRecipeView.Kind.CRAFTING_SHAPELESS,
                                        grid,
                                        result,
                                        0,
                                        0.0F));
                    }
                } else if (recipe instanceof AbstractCookingRecipe cooking) {
                    ItemStack result = safeAssembleCooking(cooking);
                    if (result.isEmpty()) {
                        continue;
                    }
                    VanillaRecipeView.Kind kind = cookingKind(cooking.getType());
                    if (kind == null) {
                        continue;
                    }
                    List<List<ItemStack>> inputs = List.of(ingredientStacks(cooking.input()));
                    if (matchesMode(itemId, result, inputs, usesMode)) {
                        out.add(
                                new VanillaRecipeView(
                                        recipeId,
                                        kind,
                                        inputs,
                                        result,
                                        cooking.cookingTime(),
                                        cooking.experience()));
                    }
                }
            }
            return out;
        }

        private static Collection<RecipeHolder<?>> activeRecipes() {
            Minecraft mc = Minecraft.getInstance();
            var snapshot = syncedRecipes;
            if (snapshot != null && mc != null && snapshot.connection() == mc.getConnection()
                    && !snapshot.recipes().values().isEmpty()) {
                return snapshot.recipes().values();
            }
            if (mc != null && mc.getSingleplayerServer() != null) {
                return mc.getSingleplayerServer().getRecipeManager().getRecipes();
            }
            return Collections.emptyList();
        }

        private static ItemStack safeAssembleCrafting(Recipe<CraftingInput> recipe) {
            try {
                ItemStack stack = recipe.assemble(CraftingInput.EMPTY);
                return stack == null ? ItemStack.EMPTY : stack.copy();
            } catch (RuntimeException ignored) {
                return ItemStack.EMPTY;
            }
        }

        private static ItemStack safeAssembleCooking(AbstractCookingRecipe recipe) {
            try {
                ItemStack stack = recipe.assemble(new SingleRecipeInput(ItemStack.EMPTY));
                return stack == null ? ItemStack.EMPTY : stack.copy();
            } catch (RuntimeException ignored) {
                return ItemStack.EMPTY;
            }
        }

        private static VanillaRecipeView.Kind cookingKind(RecipeType<?> type) {
            if (type == RecipeType.SMELTING) {
                return VanillaRecipeView.Kind.SMELTING;
            }
            if (type == RecipeType.BLASTING) {
                return VanillaRecipeView.Kind.BLASTING;
            }
            if (type == RecipeType.SMOKING) {
                return VanillaRecipeView.Kind.SMOKING;
            }
            return null;
        }

        private static List<List<ItemStack>> shapedGrid(ShapedRecipe shaped) {
            List<List<ItemStack>> grid = new ArrayList<>(9);
            for (int i = 0; i < 9; i++) {
                grid.add(Collections.emptyList());
            }
            List<Optional<Ingredient>> ingredients = shaped.getIngredients();
            int w = shaped.getWidth();
            int h = shaped.getHeight();
            for (int r = 0; r < h && r < 3; r++) {
                for (int c = 0; c < w && c < 3; c++) {
                    int idx = r * w + c;
                    if (idx < ingredients.size()) {
                        Optional<Ingredient> opt = ingredients.get(idx);
                        if (opt.isPresent()) {
                            grid.set(r * 3 + c, ingredientStacks(opt.get()));
                        }
                    }
                }
            }
            return grid;
        }

        private static List<List<ItemStack>> shapelessGrid(ShapelessRecipe shapeless) {
            List<List<ItemStack>> grid = new ArrayList<>(9);
            for (int i = 0; i < 9; i++) {
                grid.add(Collections.emptyList());
            }
            List<Ingredient> ingredients = shapeless.placementInfo().ingredients();
            for (int i = 0; i < ingredients.size() && i < 9; i++) {
                grid.set(i, ingredientStacks(ingredients.get(i)));
            }
            return grid;
        }

        private static List<ItemStack> ingredientStacks(Ingredient ingredient) {
            if (ingredient == null || ingredient.isEmpty()) {
                return Collections.emptyList();
            }
            List<ItemStack> list = new ArrayList<>();
            ingredient.items().forEach(holder -> list.add(new ItemStack(holder.value())));
            return list;
        }

        private static boolean matchesMode(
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
