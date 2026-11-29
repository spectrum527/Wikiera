package com.erawiki.neoforge;

import com.erawiki.mc.WikiConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * NeoForge entrypoint for Wikiera (1.21.1, 26.1.2, 26.2).
 */
@Mod(WikiConstants.MOD_ID)
public final class WikieraNeoForgeMod {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(WikiConstants.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WikiConstants.MOD_ID);

    public static final DeferredItem<Item> ERA_HANDBOOK =
            ITEMS.registerItem(
                    WikiConstants.HANDBOOK_ITEM_ID,
                    props -> NeoForgeVersion.createHandbookItem(props.stacksTo(1)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            TABS.register(
                    "main",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.wikiera.main"))
                                    .icon(() -> new ItemStack(ERA_HANDBOOK.get()))
                                    .displayItems(
                                            (params, output) -> output.accept(ERA_HANDBOOK.get()))
                                    .build());

    public WikieraNeoForgeMod(IEventBus modBus, Dist dist) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
        NeoForgeVersion.installCommonHooks(NeoForge.EVENT_BUS);
        if (dist == Dist.CLIENT) {
            WikieraNeoForgeClient.install(modBus, NeoForge.EVENT_BUS);
        }
    }

    private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        if (!NeoForgeVersion.hasReceivedHandbook(player)) {
            NeoForgeVersion.markReceivedHandbook(player);
            ItemStack book = new ItemStack(ERA_HANDBOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
    }
}
