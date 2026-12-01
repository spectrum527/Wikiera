package com.wikiera.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Reads and opens client screens via {@code Minecraft.gui} in NeoForge 26.2+.
 */
public final class WikiScreenAccess {
    private WikiScreenAccess() {}

    public static boolean hasScreenOrOverlay(Minecraft client) {
        var gui = client.gui;
        return gui.screen() != null || gui.overlay() != null;
    }

    public static Screen currentScreen(Minecraft client) {
        return client.gui.screen();
    }

    public static boolean open(Minecraft client, Screen screen) {
        var gui = client.gui;
        gui.setScreen(screen);
        return gui.screen() == screen;
    }

    public static void showActionBarMessage(
            Minecraft client, net.minecraft.network.chat.Component message) {
        if (client != null && client.player != null && message != null) {
            client.player.sendOverlayMessage(message);
        }
    }
}
