package com.itsbenadooo.perfplus.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfPlusRuntimeTest {
    @BeforeEach
    void resetState() {
        PerfPlusRuntime.updateCompanionState(false, false);
        PerfPlusRuntime.resetChatScreenGuard();
        PerfPlusRuntime.resetParticleBudget();
        PerfPlusRuntime.resetFrameSpikeState();
    }

    @Test
    void effectiveFpsNeverExceedsVanillaCap() {
        assertEquals(60, PerfPlusRuntime.computeEffectiveFpsLimit(60, true, true, false, false, 15, 1, 120));
        assertEquals(60, PerfPlusRuntime.computeEffectiveFpsLimit(60, true, true, false, true, 15, 1, 120));
        assertEquals(30, PerfPlusRuntime.computeEffectiveFpsLimit(120, true, true, false, true, 15, 1, 30));
        assertEquals(15, PerfPlusRuntime.computeEffectiveFpsLimit(120, true, false, false, false, 15, 1, 60));
        assertEquals(1, PerfPlusRuntime.computeEffectiveFpsLimit(120, true, false, true, false, 15, 1, 60));
        assertEquals(120, PerfPlusRuntime.computeEffectiveFpsLimit(120, false, false, true, true, 15, 1, 30));
    }

    @Test
    void volumeMultiplierRespectsFocusAndMinimize() {
        assertEquals(1.0f, PerfPlusRuntime.computeVolumeMultiplier(true, true, false, true, 0.25f));
        assertEquals(0.25f, PerfPlusRuntime.computeVolumeMultiplier(true, false, false, true, 0.25f));
        assertEquals(0.0f, PerfPlusRuntime.computeVolumeMultiplier(true, false, true, true, 0.25f));
        assertEquals(0.25f, PerfPlusRuntime.computeVolumeMultiplier(true, false, true, false, 0.25f));
        assertEquals(1.0f, PerfPlusRuntime.computeVolumeMultiplier(false, false, true, true, 0.0f));
    }

    @Test
    void distanceRateAndClampHelpersHandleBoundsInfinityAndNaN() {
        assertEquals(0.0f, PerfPlusRuntime.clampFloat(Float.NaN, 0.0f, 1.0f));
        assertEquals(0.0f, PerfPlusRuntime.clampFloat(Float.NEGATIVE_INFINITY, 0.0f, 1.0f));
        assertEquals(1.0f, PerfPlusRuntime.clampFloat(Float.POSITIVE_INFINITY, 0.0f, 1.0f));
        assertEquals(4.0, PerfPlusRuntime.clampDouble(Double.NaN, 4.0, 128.0));
        assertEquals(4.0, PerfPlusRuntime.clampDouble(Double.NEGATIVE_INFINITY, 4.0, 128.0));
        assertEquals(128.0, PerfPlusRuntime.clampDouble(Double.POSITIVE_INFINITY, 4.0, 128.0));

        assertFalse(PerfPlusRuntime.isBeyondDistance(16.0 * 16.0, 16.0));
        assertTrue(PerfPlusRuntime.isBeyondDistance(16.1 * 16.1, 16.0));
        assertFalse(PerfPlusRuntime.isBeyondDistance(100.0, Double.NaN));
        assertFalse(PerfPlusRuntime.isBeyondDistance(100.0, Double.POSITIVE_INFINITY));
        assertFalse(PerfPlusRuntime.isBeyondDistance(100.0, Double.NEGATIVE_INFINITY));
        assertTrue(PerfPlusRuntime.isBeyondDistance(Double.POSITIVE_INFINITY, 48.0));
        assertFalse(PerfPlusRuntime.isBeyondDistance(Double.NEGATIVE_INFINITY, 48.0));

        assertTrue(PerfPlusRuntime.shouldAllowByRate(1.0f, 0.999f));
        assertFalse(PerfPlusRuntime.shouldAllowByRate(0.0f, 0.0f));
        assertTrue(PerfPlusRuntime.shouldAllowByRate(0.5f, 0.49f));
        assertFalse(PerfPlusRuntime.shouldAllowByRate(0.5f, 0.5f));
        assertTrue(PerfPlusRuntime.shouldAllowByRate(Float.NaN, 0.0f));
        assertTrue(PerfPlusRuntime.shouldAllowByRate(Float.POSITIVE_INFINITY, 0.99f));
        assertFalse(PerfPlusRuntime.shouldAllowByRate(Float.NEGATIVE_INFINITY, 0.0f));
    }

    @Test
    void ambientParticleFilterExcludesGameplayCriticalAndModdedParticles() {
        assertTrue(PerfPlusRuntime.isAmbientParticle("minecraft", "smoke"));
        assertTrue(PerfPlusRuntime.isAmbientParticle("minecraft", "campfire_cosy_smoke"));
        assertTrue(PerfPlusRuntime.isAmbientParticle("minecraft", "cherry_leaves"));
        assertFalse(PerfPlusRuntime.isAmbientParticle("minecraft", "explosion"));
        assertFalse(PerfPlusRuntime.isAmbientParticle("minecraft", "crit"));
        assertFalse(PerfPlusRuntime.isAmbientParticle("minecraft", "fishing"));
        assertFalse(PerfPlusRuntime.isAmbientParticle("othermod", "smoke"));
        assertFalse(PerfPlusRuntime.isAmbientParticle(null, "smoke"));
        assertFalse(PerfPlusRuntime.isAmbientParticle("minecraft", null));
    }

    @Test
    void companionYieldingRespectsToggle() {
        PerfPlusRuntime.updateCompanionState(true, true);
        assertTrue(PerfPlusRuntime.shouldYieldDynamicFps(true));
        assertTrue(PerfPlusRuntime.shouldYieldBugfixes(true));
        assertFalse(PerfPlusRuntime.shouldYieldDynamicFps(false));
        assertFalse(PerfPlusRuntime.shouldYieldBugfixes(false));
    }

    @Test
    void linuxChatGuardRespectsModeWindowAndNonTriggerReset() {
        long t0 = 1_000_000_000L;
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, false, t0 + 1_000L, 't', false));
        // Guard was cleared by disabled/non-Linux call so a later enabled call does not swallow real input.
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 2_000L, 't', false));

        // Chat mode ('t'/'T') suppresses only 't'/'T', never '/'.
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertTrue(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 1_000L, 't', false));
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 2_000L, 't', false));

        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 1_000L, '/', false));
        // Non-trigger char clears the guard.
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 2_000L, 't', false));

        // Command mode ('/') suppresses only '/', never 't' (so /tp works).
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertTrue(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 1_000L, '/', true));
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 1_000L, 't', true));

        // Out-of-window (expired or negative elapsed) does not suppress.
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 + 90_000_000L, '/', true));
        PerfPlusRuntime.notifyChatScreenOpened(t0);
        assertFalse(PerfPlusRuntime.shouldSuppressInitialChatChar(true, true, t0 - 1_000L, 't', false));
    }

    @Test
    void particleBurstBudgetCapsPerSecondAndResetsNextSecond() {
        long t0 = 5_000_000_000L;
        for (int i = 0; i < 8; i++) {
            assertTrue(PerfPlusRuntime.tryAcquireParticleBudget(t0 + i * 1_000L, 100));
        }
        // Per-frame cap (8) stops particle bursts within a single frame
        assertFalse(PerfPlusRuntime.tryAcquireParticleBudget(t0 + 9_000L, 100));
        // New frame resets per-frame counter cleanly
        PerfPlusRuntime.recordFrameNanos(t0 + 10_000L, true, false, false);
        assertTrue(PerfPlusRuntime.tryAcquireParticleBudget(t0 + 10_000L, 10));
        // Next 1-second window resets per-second counter cleanly
        assertTrue(PerfPlusRuntime.tryAcquireParticleBudget(t0 + 1_000_000_001L, 10));
    }

    @Test
    void adaptiveFrameSmoothingDetectsSpikesAndHalvesDistancesTemporarily() {
        long t0 = 10_000_000_000L;
        PerfPlusRuntime.recordFrameNanos(t0, true, false, false);
        assertFalse(PerfPlusRuntime.isFrameSpikeActive(true));
        assertEquals(48.0, PerfPlusRuntime.effectiveDistance(48.0, true));

        // 25 ms frame spike (>16.7 ms) triggers 500 ms smoothing window
        PerfPlusRuntime.recordFrameNanos(t0 + 25_000_000L, true, false, false);
        assertTrue(PerfPlusRuntime.isFrameSpikeActive(true));
        assertEquals(24.0, PerfPlusRuntime.effectiveDistance(48.0, true));
        assertEquals(48.0, PerfPlusRuntime.effectiveDistance(48.0, false));

        // Normal 10 ms frame after the 500 ms window expires clears the smoothing flag
        PerfPlusRuntime.recordFrameNanos(t0 + 520_000_000L, true, false, false);
        PerfPlusRuntime.recordFrameNanos(t0 + 530_000_000L, true, false, false);
        assertFalse(PerfPlusRuntime.isFrameSpikeActive(true));
        assertEquals(48.0, PerfPlusRuntime.effectiveDistance(48.0, true));
    }
}
