package com.itsbenadooo.perfplus;

import com.itsbenadooo.perfplus.compat.FoStackDetector;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.ref.WeakReference;

/**
 * Client-only entrypoint for PerfPlus.
 *
 * <p>PerfPlus applies strictly client-side, vanilla-parity optimizations and
 * cosmetic bugfixes so it remains safe for multiplayer servers.</p>
 */
public final class PerfPlusClient implements ClientModInitializer {
    public static final String MOD_ID = "perfplus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile PerfPlusConfig config = new PerfPlusConfig();
    private static volatile FoStackDetector foStack = FoStackDetector.empty();
    private static WeakReference<Screen> lastChatScreen = new WeakReference<>(null);

    @Override
    public void onInitializeClient() {
        config = PerfPlusConfig.load();
        foStack = FoStackDetector.detect();

        PerfPlusRuntime.updateCompanionState(
                foStack.isDynamicFpsLoaded(),
                foStack.isDebugifyLoaded()
        );

        int loaded = foStack.countLoaded();
        int total = foStack.getEntries().size();
        LOGGER.info("PerfPlus initialized (client-only, server-safe). FO stack detected: {}/{}", loaded, total);

        if (config.respectCompanionMods && foStack.isDynamicFpsLoaded()) {
            LOGGER.info("Dynamic FPS detected: PerfPlus Dynamic FPS throttling auto-yielded.");
        }
        if (config.respectCompanionMods && foStack.isDebugifyLoaded()) {
            LOGGER.info("Debugify detected: PerfPlus overlapping bugfix mixins auto-yielded.");
        }

        // Notify the Linux MC-122477 guard only when a new ChatScreen instance opens
        // (window resizes re-run AFTER_INIT on the same instance and must not re-arm it).
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof ChatScreen) {
                if (lastChatScreen.get() != screen) {
                    lastChatScreen = new WeakReference<>(screen);
                    PerfPlusRuntime.notifyChatScreenOpened(System.nanoTime());
                }
            } else {
                lastChatScreen = new WeakReference<>(null);
                PerfPlusRuntime.resetChatScreenGuard();
            }
        });
    }

    public static PerfPlusConfig getConfig() {
        return config;
    }

    public static void setConfig(PerfPlusConfig newConfig) {
        config = newConfig.sanitizedCopy();
        config.save();
    }

    public static FoStackDetector getFoStack() {
        return foStack;
    }
}
