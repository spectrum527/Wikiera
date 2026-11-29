package com.erawiki.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Reads and opens client screens in NeoForge 1.21.1 and 26.1.2.
 */
public final class WikiScreenAccess {
    private WikiScreenAccess() {}

    public static boolean hasScreenOrOverlay(Minecraft client) {
        return client.screen != null || client.getOverlay() != null;
    }

    public static Screen currentScreen(Minecraft client) {
        return client.screen;
    }

    public static boolean open(Minecraft client, Screen screen) {
        client.setScreen(screen);
        return client.screen == screen;
    }

    public static void showActionBarMessage(
            Minecraft client, net.minecraft.network.chat.Component message) {
        if (client != null && client.gui != null && message != null) {
            client.gui.setOverlayMessage(message, false);
        }
    }
}
