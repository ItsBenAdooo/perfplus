package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caps frame rate when the game window is unfocused, minimized, or idle on menus.
 * Never raises vanilla's configured FPS cap and auto-yields when Dynamic FPS is loaded.
 */
@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {
    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void perfplus$applyDynamicFpsCap(CallbackInfoReturnable<Integer> cir) {
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        Window window = client.getWindow();
        if (window == null) {
            return;
        }

        boolean focused = client.isWindowFocused();
        boolean minimized = window.isMinimized();
        boolean onMenuScreen = client.currentScreen instanceof TitleScreen
                || client.currentScreen instanceof GameMenuScreen;

        if (cfg.adaptiveFrameSmoothing) {
            PerfPlusRuntime.recordFrameNanos(System.nanoTime(), focused, minimized, onMenuScreen);
        }

        if (!cfg.dynamicFpsEnabled || PerfPlusRuntime.shouldYieldDynamicFps(cfg.respectCompanionMods)) {
            return;
        }

        int original = cir.getReturnValueI();
        int effective = PerfPlusRuntime.computeEffectiveFpsLimit(
                original,
                true,
                focused,
                minimized,
                onMenuScreen,
                cfg.unfocusedFpsLimit,
                cfg.minimizedFpsLimit,
                cfg.idleMenuFpsLimit
        );

        if (effective < original) {
            cir.setReturnValue(effective);
        }
    }
}
