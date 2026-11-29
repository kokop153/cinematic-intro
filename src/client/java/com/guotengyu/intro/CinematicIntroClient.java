package com.guotengyu.intro;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.TitleScreen;

import java.io.File;

public final class CinematicIntroClient implements ClientModInitializer {
    public static final String MOD_ID = "cinematic_intro";

    private static boolean played = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (played) return;

            if (client.player != null || client.level != null) {
                played = true;
                IntroLock.unlock();
                return;
            }

            // 必须等真正的主菜单，太早切屏会打断资源加载
            if (!(client.screen instanceof TitleScreen)) return;

            File disable = new File(client.gameDirectory, "config/cinematic-intro/disable.txt");
            if (disable.isFile()) {
                played = true;
                IntroLock.unlock();
                return;
            }

            played = true;
            client.setScreen(new IntroScreen(client.screen));
            IntroLock.lock();
            client.setOverlay(null);
        });
    }
}
