package com.erawiki.forge;

import com.erawiki.mc.WikiClientRuntime;
import com.erawiki.mc.WikiConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Forge 1.19.2 entrypoint for Wikiera.
 */
@Mod(WikiConstants.MOD_ID)
public final class WikieraForgeMod {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, WikiConstants.MOD_ID);

    public static final CreativeModeTab MAIN_TAB =
            new CreativeModeTab(WikiConstants.MOD_ID) {
                @Override
                public ItemStack makeIcon() {
                    return new ItemStack(ERA_HANDBOOK.get());
                }
            };

    public static final RegistryObject<Item> ERA_HANDBOOK =
            ITEMS.register(
                    WikiConstants.HANDBOOK_ITEM_ID,
                    () ->
                            new Item(new Item.Properties().stacksTo(1).tab(MAIN_TAB)) {
                                @Override
                                public InteractionResultHolder<ItemStack> use(
                                        Level level, Player player, InteractionHand hand) {
                                    ItemStack stack = player.getItemInHand(hand);
                                    if (level.isClientSide()) {
                                        WikiClientRuntime.get().openWiki(null);
                                    }
                                    return InteractionResultHolder.sidedSuccess(
                                            stack, level.isClientSide());
                                }

                                @Override
                                public InteractionResult useOn(UseOnContext context) {
                                    Player player = context.getPlayer();
                                    if (player != null && player.isShiftKeyDown()) {
                                        if (context.getLevel().isClientSide()) {
                                            Block block =
                                                    context.getLevel()
                                                            .getBlockState(context.getClickedPos())
                                                            .getBlock();
                                            WikiClientRuntime.get()
                                                    .openForBlockOrNotify(player, block);
                                        }
                                        return InteractionResult.sidedSuccess(
                                                context.getLevel().isClientSide());
                                    }
                                    return InteractionResult.PASS;
                                }
                            });

    public WikieraForgeMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(modBus);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT, () -> () -> WikieraForgeClient.install(modBus, MinecraftForge.EVENT_BUS));
    }

    private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.level.isClientSide()) {
            return;
        }
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.getBoolean(WikiConstants.PERSISTED_GIVEN_KEY)) {
            persisted.putBoolean(WikiConstants.PERSISTED_GIVEN_KEY, true);
            root.put(Player.PERSISTED_NBT_TAG, persisted);
            ItemStack book = new ItemStack(ERA_HANDBOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
    }
}
