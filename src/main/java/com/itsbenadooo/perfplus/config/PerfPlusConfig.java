package com.itsbenadooo.perfplus.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Persistent JSON configuration stored at {@code config/perfplus.json}.
 * All fields are clamped on load/save to prevent invalid runtime values.
 */
public final class PerfPlusConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "perfplus.json";

    // Frame pacing & idle throttling (Dynamic FPS equivalent)
    public boolean dynamicFpsEnabled = true;
    public int unfocusedFpsLimit = 15;
    public int minimizedFpsLimit = 1;
    public int idleMenuFpsLimit = 60;
    public float unfocusedVolumeMultiplier = 0.25f;
    public boolean minimizedMute = true;

    // Cosmetic particle budgeting
    public boolean particleOptimizationEnabled = true;
    public double maxParticleDistance = 48.0;
    public boolean reduceParticlesWhenUnfocused = true;
    public float ambientParticleRate = 0.75f;
    public int maxAmbientParticlesPerSecond = 160;

    // Ground shadow & nameplate culling (entities stay 100% visible)
    public boolean shadowCullingEnabled = true;
    public double maxEntityShadowDistance = 32.0;
    public boolean entityLabelCullingEnabled = true;
    public double maxEntityLabelDistance = 40.0;

    // Distant block entity culling (chests, signs, banners; beacons stay visible)
    public boolean blockEntityCullingEnabled = true;
    public double maxBlockEntityDistance = 48.0;

    // Adaptive frame-drop smoothing during frame spikes
    public boolean adaptiveFrameSmoothing = true;

    // Safe, vanilla-parity client bugfixes
    public boolean fixSpectatorBlockBreakEffects = true;
    public boolean fixLinuxChatKeyLeak = true;
    public boolean fixUnfocusedVolumeLeak = true;

    // Conflict-free companion mod yielding
    public boolean respectCompanionMods = true;

    public void sanitize() {
        this.unfocusedFpsLimit = PerfPlusRuntime.clampInt(this.unfocusedFpsLimit, 1, 120);
        this.minimizedFpsLimit = PerfPlusRuntime.clampInt(this.minimizedFpsLimit, 1, 60);
        this.idleMenuFpsLimit = PerfPlusRuntime.clampInt(this.idleMenuFpsLimit, 10, 260);
        this.unfocusedVolumeMultiplier = PerfPlusRuntime.clampFloat(this.unfocusedVolumeMultiplier, 0.0f, 1.0f);

        this.maxParticleDistance = PerfPlusRuntime.clampDouble(this.maxParticleDistance, 8.0, 128.0);
        this.ambientParticleRate = PerfPlusRuntime.clampFloat(this.ambientParticleRate, 0.0f, 1.0f);
        this.maxAmbientParticlesPerSecond = PerfPlusRuntime.clampInt(this.maxAmbientParticlesPerSecond, 20, 1000);

        this.maxEntityShadowDistance = PerfPlusRuntime.clampDouble(this.maxEntityShadowDistance, 4.0, 128.0);
        this.maxEntityLabelDistance = PerfPlusRuntime.clampDouble(this.maxEntityLabelDistance, 8.0, 128.0);
        this.maxBlockEntityDistance = PerfPlusRuntime.clampDouble(this.maxBlockEntityDistance, 16.0, 128.0);
    }

    public PerfPlusConfig sanitizedCopy() {
        PerfPlusConfig copy = new PerfPlusConfig();
        copy.dynamicFpsEnabled = this.dynamicFpsEnabled;
        copy.unfocusedFpsLimit = this.unfocusedFpsLimit;
        copy.minimizedFpsLimit = this.minimizedFpsLimit;
        copy.idleMenuFpsLimit = this.idleMenuFpsLimit;
        copy.unfocusedVolumeMultiplier = this.unfocusedVolumeMultiplier;
        copy.minimizedMute = this.minimizedMute;
        copy.particleOptimizationEnabled = this.particleOptimizationEnabled;
        copy.maxParticleDistance = this.maxParticleDistance;
        copy.reduceParticlesWhenUnfocused = this.reduceParticlesWhenUnfocused;
        copy.ambientParticleRate = this.ambientParticleRate;
        copy.maxAmbientParticlesPerSecond = this.maxAmbientParticlesPerSecond;
        copy.shadowCullingEnabled = this.shadowCullingEnabled;
        copy.maxEntityShadowDistance = this.maxEntityShadowDistance;
        copy.entityLabelCullingEnabled = this.entityLabelCullingEnabled;
        copy.maxEntityLabelDistance = this.maxEntityLabelDistance;
        copy.blockEntityCullingEnabled = this.blockEntityCullingEnabled;
        copy.maxBlockEntityDistance = this.maxBlockEntityDistance;
        copy.adaptiveFrameSmoothing = this.adaptiveFrameSmoothing;
        copy.fixSpectatorBlockBreakEffects = this.fixSpectatorBlockBreakEffects;
        copy.fixLinuxChatKeyLeak = this.fixLinuxChatKeyLeak;
        copy.fixUnfocusedVolumeLeak = this.fixUnfocusedVolumeLeak;
        copy.respectCompanionMods = this.respectCompanionMods;
        copy.sanitize();
        return copy;
    }

    /**
     * Aggressive client-side preset tuned for maximum FPS on low/mid-end devices.
     */
    public static PerfPlusConfig maxFpsPreset() {
        PerfPlusConfig cfg = new PerfPlusConfig();
        cfg.dynamicFpsEnabled = true;
        cfg.unfocusedFpsLimit = 5;
        cfg.minimizedFpsLimit = 1;
        cfg.idleMenuFpsLimit = 30;
        cfg.unfocusedVolumeMultiplier = 0.25f;
        cfg.minimizedMute = true;
        cfg.particleOptimizationEnabled = true;
        cfg.maxParticleDistance = 24.0;
        cfg.reduceParticlesWhenUnfocused = true;
        cfg.ambientParticleRate = 0.25f;
        cfg.maxAmbientParticlesPerSecond = 60;
        cfg.shadowCullingEnabled = true;
        cfg.maxEntityShadowDistance = 16.0;
        cfg.entityLabelCullingEnabled = true;
        cfg.maxEntityLabelDistance = 24.0;
        cfg.blockEntityCullingEnabled = true;
        cfg.maxBlockEntityDistance = 32.0;
        cfg.adaptiveFrameSmoothing = true;
        cfg.sanitize();
        return cfg;
    }

    public static PerfPlusConfig fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new PerfPlusConfig();
        }
        try {
            PerfPlusConfig parsed = GSON.fromJson(json, PerfPlusConfig.class);
            if (parsed == null) {
                return new PerfPlusConfig();
            }
            parsed.sanitize();
            return parsed;
        } catch (JsonSyntaxException ex) {
            PerfPlusClient.LOGGER.warn("Failed to parse PerfPlus config JSON; using defaults.", ex);
            return new PerfPlusConfig();
        }
    }

    public String toJson() {
        this.sanitize();
        return GSON.toJson(this);
    }

    public static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static PerfPlusConfig load() {
        return loadFrom(getConfigPath());
    }

    public static PerfPlusConfig loadFrom(Path path) {
        if (!Files.exists(path)) {
            PerfPlusConfig defaults = new PerfPlusConfig();
            defaults.saveTo(path);
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            PerfPlusConfig parsed = GSON.fromJson(reader, PerfPlusConfig.class);
            PerfPlusConfig result = parsed != null ? parsed : new PerfPlusConfig();
            result.sanitize();
            return result;
        } catch (IOException | JsonSyntaxException ex) {
            PerfPlusClient.LOGGER.warn("Failed to read PerfPlus config from {}; using defaults.", path, ex);
            return new PerfPlusConfig();
        }
    }

    public void save() {
        saveTo(getConfigPath());
    }

    public void saveTo(Path path) {
        this.sanitize();
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
            PerfPlusClient.LOGGER.warn("Failed to save PerfPlus config to {}.", path, ex);
        }
    }
}
