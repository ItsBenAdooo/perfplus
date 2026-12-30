package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.Channel;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.util.Window;
import net.minecraft.sound.SoundCategory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Applies unfocused/minimized audio attenuation transiently at volume evaluation time
 * and updates already-playing sound sources on focus/minimize transitions so the user's
 * saved GameOptions volume sliders are never overwritten or leaked.
 */
@Mixin(SoundSystem.class)
public abstract class SoundSystemMixin {
    @Shadow
    @Final
    private Map<SoundInstance, Channel.SourceManager> sources;

    @Unique
    private float perfplus$lastVolumeMultiplier = 1.0f;

    @Shadow
    private float getAdjustedVolume(float volume, SoundCategory category) {
        throw new AssertionError();
    }

    @Inject(
            method = "getAdjustedVolume(FLnet/minecraft/sound/SoundCategory;)F",
            at = @At("RETURN"),
            cancellable = true
    )
    private void perfplus$applyTransientVolumeMultiplier(
            float volume,
            SoundCategory category,
            CallbackInfoReturnable<Float> cir
    ) {
        float mult = perfplus$computeCurrentMultiplier();
        if (mult < 1.0f) {
            float adjusted = PerfPlusRuntime.clampFloat(cir.getReturnValueF() * mult, 0.0f, 1.0f);
            cir.setReturnValue(adjusted);
        }
    }

    @Inject(method = "tick(Z)V", at = @At("TAIL"))
    private void perfplus$refreshActiveSoundVolumes(boolean paused, CallbackInfo ci) {
        float mult = perfplus$computeCurrentMultiplier();
        if (Float.compare(mult, this.perfplus$lastVolumeMultiplier) == 0) {
            return;
        }
        this.perfplus$lastVolumeMultiplier = mult;

        if (this.sources == null || this.sources.isEmpty()) {
            return;
        }
        List<Map.Entry<SoundInstance, Channel.SourceManager>> snapshot = new ArrayList<>(this.sources.entrySet());
        for (Map.Entry<SoundInstance, Channel.SourceManager> entry : snapshot) {
            SoundInstance sound = entry.getKey();
            Channel.SourceManager sourceManager = entry.getValue();
            if (sound == null || sourceManager == null) {
                continue;
            }
            float adjusted = this.getAdjustedVolume(sound.getVolume(), sound.getCategory());
            sourceManager.run(source -> source.setVolume(adjusted));
        }
    }

    @Unique
    private static float perfplus$computeCurrentMultiplier() {
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.fixUnfocusedVolumeLeak || PerfPlusRuntime.shouldYieldDynamicFps(cfg.respectCompanionMods)) {
            return 1.0f;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return 1.0f;
        }
        Window window = client.getWindow();
        if (window == null) {
            return 1.0f;
        }
        return PerfPlusRuntime.computeVolumeMultiplier(
                cfg.dynamicFpsEnabled,
                client.isWindowFocused(),
                window.isMinimized(),
                cfg.minimizedMute,
                cfg.unfocusedVolumeMultiplier
        );
    }
}
