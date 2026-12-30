package com.itsbenadooo.perfplus.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfPlusConfigTest {
    @Test
    void sanitizeClampsOutOfRangeValues() {
        PerfPlusConfig cfg = new PerfPlusConfig();
        cfg.unfocusedFpsLimit = -10;
        cfg.minimizedFpsLimit = 500;
        cfg.idleMenuFpsLimit = 2;
        cfg.unfocusedVolumeMultiplier = 3.5f;
        cfg.maxParticleDistance = 999.0;
        cfg.ambientParticleRate = Float.NEGATIVE_INFINITY;
        cfg.maxAmbientParticlesPerSecond = 5000;
        cfg.maxEntityShadowDistance = Double.NaN;
        cfg.maxEntityLabelDistance = 1.0;
        cfg.maxBlockEntityDistance = 999.0;

        cfg.sanitize();

        assertEquals(1, cfg.unfocusedFpsLimit);
        assertEquals(60, cfg.minimizedFpsLimit);
        assertEquals(10, cfg.idleMenuFpsLimit);
        assertEquals(1.0f, cfg.unfocusedVolumeMultiplier);
        assertEquals(128.0, cfg.maxParticleDistance);
        assertEquals(0.0f, cfg.ambientParticleRate);
        assertEquals(1000, cfg.maxAmbientParticlesPerSecond);
        assertEquals(4.0, cfg.maxEntityShadowDistance);
        assertEquals(8.0, cfg.maxEntityLabelDistance);
        assertEquals(128.0, cfg.maxBlockEntityDistance);

        cfg.unfocusedVolumeMultiplier = Float.POSITIVE_INFINITY;
        cfg.maxParticleDistance = Double.POSITIVE_INFINITY;
        cfg.maxEntityShadowDistance = Double.NEGATIVE_INFINITY;
        cfg.sanitize();

        assertEquals(1.0f, cfg.unfocusedVolumeMultiplier);
        assertEquals(128.0, cfg.maxParticleDistance);
        assertEquals(4.0, cfg.maxEntityShadowDistance);
    }

    @Test
    void jsonRoundTripPreservesValidFields(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("perfplus.json");
        PerfPlusConfig cfg = new PerfPlusConfig();
        cfg.unfocusedFpsLimit = 20;
        cfg.maxParticleDistance = 64.0;
        cfg.respectCompanionMods = false;
        cfg.saveTo(file);

        assertTrue(Files.exists(file));
        PerfPlusConfig loaded = PerfPlusConfig.loadFrom(file);
        assertEquals(20, loaded.unfocusedFpsLimit);
        assertEquals(64.0, loaded.maxParticleDistance);
        assertFalse(loaded.respectCompanionMods);
    }

    @Test
    void maxFpsPresetAppliesAggressiveClientLimits() {
        PerfPlusConfig max = PerfPlusConfig.maxFpsPreset();
        assertEquals(24.0, max.maxParticleDistance);
        assertEquals(0.25f, max.ambientParticleRate);
        assertEquals(60, max.maxAmbientParticlesPerSecond);
        assertEquals(16.0, max.maxEntityShadowDistance);
        assertEquals(24.0, max.maxEntityLabelDistance);
        assertEquals(32.0, max.maxBlockEntityDistance);
    }

    @Test
    void blankNullPartialAndCorruptJsonFallbackSafely() {
        PerfPlusConfig blank = PerfPlusConfig.fromJson("   ");
        assertTrue(blank.dynamicFpsEnabled);
        assertEquals(15, blank.unfocusedFpsLimit);

        PerfPlusConfig nullJson = PerfPlusConfig.fromJson("null");
        assertTrue(nullJson.dynamicFpsEnabled);
        assertEquals(15, nullJson.unfocusedFpsLimit);

        PerfPlusConfig partial = PerfPlusConfig.fromJson("{\"unfocusedFpsLimit\": 30}");
        assertEquals(30, partial.unfocusedFpsLimit);
        assertTrue(partial.shadowCullingEnabled);
        assertEquals(48.0, partial.maxParticleDistance);

        PerfPlusConfig corrupt = PerfPlusConfig.fromJson("{not valid json");
        assertTrue(corrupt.dynamicFpsEnabled);
        assertEquals(15, corrupt.unfocusedFpsLimit);
    }

    @Test
    void loadFromCreatesMissingFileAndRecoversFromCorruptFile(@TempDir Path tempDir) throws Exception {
        Path missing = tempDir.resolve("nested/perfplus.json");
        assertFalse(Files.exists(missing));
        PerfPlusConfig created = PerfPlusConfig.loadFrom(missing);
        assertTrue(Files.exists(missing));
        assertTrue(created.dynamicFpsEnabled);
        assertEquals(15, created.unfocusedFpsLimit);

        Path corrupt = tempDir.resolve("corrupt.json");
        Files.writeString(corrupt, "{broken");
        PerfPlusConfig recovered = PerfPlusConfig.loadFrom(corrupt);
        assertTrue(recovered.dynamicFpsEnabled);
        assertEquals(15, recovered.unfocusedFpsLimit);
    }
}
