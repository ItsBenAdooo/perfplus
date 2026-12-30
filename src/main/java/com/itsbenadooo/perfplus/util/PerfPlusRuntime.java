package com.itsbenadooo.perfplus.util;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-Java runtime helpers shared by Mixins and unit tests.
 * Keeping decision logic free of Minecraft classes allows direct JUnit testing.
 */
public final class PerfPlusRuntime {
    private static final boolean LINUX = detectLinux();
    private static final long CHAT_KEY_GUARD_WINDOW_NANOS = 80_000_000L; // 80 ms
    private static final Set<String> AMBIENT_MINECRAFT_PARTICLES = Set.of(
            "smoke",
            "large_smoke",
            "white_smoke",
            "campfire_cosy_smoke",
            "campfire_signal_smoke",
            "flame",
            "small_flame",
            "soul_fire_flame",
            "ash",
            "white_ash",
            "crimson_spore",
            "warped_spore",
            "spore_blossom_air",
            "falling_spore_blossom",
            "mycelium",
            "dripping_water",
            "falling_water",
            "dripping_lava",
            "falling_lava",
            "dripping_honey",
            "falling_honey",
            "falling_nectar",
            "dripping_obsidian_tear",
            "falling_obsidian_tear",
            "rain",
            "cloud",
            "bubble",
            "bubble_pop",
            "underwater",
            "ambient_entity_effect",
            "dust_plume",
            "cherry_leaves",
            "pale_oak_leaves",
            "portal",
            "reverse_portal",
            "enchant"
    );

    private static volatile boolean dynamicFpsLoaded = false;
    private static volatile boolean debugifyLoaded = false;
    private static volatile long chatOpenedAtNanos = 0L;
    private static volatile boolean chatFirstCharGuarded = false;
    private static final long FRAME_SPIKE_THRESHOLD_NANOS = 16_700_000L; // >16.7 ms (<60 FPS)
    private static final long FRAME_SPIKE_HOLD_NANOS = 500_000_000L; // 500 ms recovery window
    private static final int MAX_AMBIENT_PER_FRAME = 8;
    private static volatile long lastFrameNanos = 0L;
    private static volatile long frameSpikeUntilNanos = 0L;
    private static volatile boolean frameSpikeNow = false;
    private static volatile long particleWindowStartNanos = 0L;
    private static final AtomicInteger PARTICLE_WINDOW_COUNT = new AtomicInteger(0);
    private static final AtomicInteger FRAME_PARTICLE_COUNT = new AtomicInteger(0);

    private PerfPlusRuntime() {
    }

    private static boolean detectLinux() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return osName.contains("linux") || osName.contains("unix");
    }

    public static boolean isLinux() {
        return LINUX;
    }

    public static void updateCompanionState(boolean hasDynamicFps, boolean hasDebugify) {
        dynamicFpsLoaded = hasDynamicFps;
        debugifyLoaded = hasDebugify;
    }

    public static boolean shouldYieldDynamicFps(boolean respectCompanionMods) {
        return respectCompanionMods && dynamicFpsLoaded;
    }

    public static boolean shouldYieldBugfixes(boolean respectCompanionMods) {
        return respectCompanionMods && debugifyLoaded;
    }

    public static void notifyChatScreenOpened(long nowNanos) {
        chatOpenedAtNanos = nowNanos;
        chatFirstCharGuarded = true;
    }

    public static void resetChatScreenGuard() {
        chatOpenedAtNanos = 0L;
        chatFirstCharGuarded = false;
    }

    /**
     * Guards against the Linux GLFW quirk (MC-122477) where opening chat with a key
     * immediately emits a spurious char event for the same key into the chat field.
     *
     * <p>When {@code commandMode} is {@code true} (field initialized with {@code "/"}),
     * only a duplicate {@code '/'} is suppressed; otherwise only {@code 't'}/{@code 'T'}
     * is suppressed so typing {@code /tp} or {@code /time} right after opening chat works.</p>
     */
    public static boolean shouldSuppressInitialChatChar(
            boolean fixEnabled,
            boolean isLinuxOs,
            long nowNanos,
            int codepoint,
            boolean commandMode
    ) {
        if (!fixEnabled || !isLinuxOs) {
            chatFirstCharGuarded = false;
            return false;
        }
        if (!chatFirstCharGuarded) {
            return false;
        }
        long elapsed = nowNanos - chatOpenedAtNanos;
        if (elapsed < 0 || elapsed > CHAT_KEY_GUARD_WINDOW_NANOS) {
            chatFirstCharGuarded = false;
            return false;
        }
        chatFirstCharGuarded = false;
        if (commandMode) {
            return codepoint == '/';
        }
        return codepoint == 't' || codepoint == 'T';
    }

    public static boolean shouldSuppressInitialChatChar(boolean fixEnabled, int codepoint, boolean commandMode) {
        return shouldSuppressInitialChatChar(fixEnabled, LINUX, System.nanoTime(), codepoint, commandMode);
    }

    public static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clampFloat(float value, float min, float max) {
        if (Float.isNaN(value) || value == Float.NEGATIVE_INFINITY) {
            return min;
        }
        if (value == Float.POSITIVE_INFINITY) {
            return max;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static double clampDouble(double value, double min, double max) {
        if (Double.isNaN(value) || value == Double.NEGATIVE_INFINITY) {
            return min;
        }
        if (value == Double.POSITIVE_INFINITY) {
            return max;
        }
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Computes an effective FPS cap that can only lower (never raise) vanilla's cap.
     */
    public static int computeEffectiveFpsLimit(
            int vanillaLimit,
            boolean enabled,
            boolean focused,
            boolean minimized,
            boolean onMenuScreen,
            int unfocusedLimit,
            int minimizedLimit,
            int idleMenuLimit
    ) {
        if (!enabled) {
            return vanillaLimit;
        }
        int target = vanillaLimit;
        if (minimized) {
            target = Math.min(target, clampInt(minimizedLimit, 1, 60));
        } else if (!focused) {
            target = Math.min(target, clampInt(unfocusedLimit, 1, 120));
        } else if (onMenuScreen) {
            target = Math.min(target, clampInt(idleMenuLimit, 10, 260));
        }
        return Math.max(1, target);
    }

    public static float computeVolumeMultiplier(
            boolean enabled,
            boolean focused,
            boolean minimized,
            boolean minimizedMute,
            float unfocusedVolumeMultiplier
    ) {
        if (!enabled) {
            return 1.0f;
        }
        if (minimized && minimizedMute) {
            return 0.0f;
        }
        if (!focused) {
            return clampFloat(unfocusedVolumeMultiplier, 0.0f, 1.0f);
        }
        return 1.0f;
    }

    public static boolean isBeyondDistance(double squaredDistance, double maxDistance) {
        if (Double.isNaN(squaredDistance) || Double.isNaN(maxDistance) || maxDistance <= 0.0 || maxDistance == Double.POSITIVE_INFINITY) {
            return false;
        }
        double safeMax = clampDouble(maxDistance, 0.0, 4096.0);
        return squaredDistance > (safeMax * safeMax);
    }

    public static boolean isAmbientParticle(String namespace, String path) {
        if (namespace == null || path == null || !"minecraft".equals(namespace)) {
            return false;
        }
        return AMBIENT_MINECRAFT_PARTICLES.contains(path);
    }

    public static boolean shouldAllowByRate(float rate, float sampleZeroToOne) {
        if (Float.isNaN(rate) || Float.isNaN(sampleZeroToOne)) {
            return true;
        }
        float clampedRate = clampFloat(rate, 0.0f, 1.0f);
        if (clampedRate >= 1.0f) {
            return true;
        }
        if (clampedRate <= 0.0f) {
            return false;
        }
        return sampleZeroToOne < clampedRate;
    }

    /**
     * Enforces a per-second cap on cosmetic ambient particles to prevent FPS spikes
     * during dense portal/fire/weather particle bursts.
     */
    public static boolean tryAcquireParticleBudget(long nowNanos, int maxPerSecond) {
        if (FRAME_PARTICLE_COUNT.incrementAndGet() > MAX_AMBIENT_PER_FRAME) {
            return false;
        }
        if (maxPerSecond <= 0) {
            return true;
        }
        int cap = clampInt(maxPerSecond, 10, 10000);
        long start = particleWindowStartNanos;
        long elapsed = nowNanos - start;
        if (start == 0L || elapsed < 0L || elapsed >= 1_000_000_000L) {
            particleWindowStartNanos = nowNanos;
            PARTICLE_WINDOW_COUNT.set(1);
            return true;
        }
        return PARTICLE_WINDOW_COUNT.incrementAndGet() <= cap;
    }

    public static void resetParticleBudget() {
        particleWindowStartNanos = 0L;
        PARTICLE_WINDOW_COUNT.set(0);
        FRAME_PARTICLE_COUNT.set(0);
    }

    /**
     * Tracks focused in-game frame durations once per frame (avoiding per-entity nanoTime syscalls)
     * and activates a 500 ms smoothing window whenever a frame exceeds 16.7 ms (&lt;60 FPS).
     */
    public static void recordFrameNanos(long nowNanos, boolean focused, boolean minimized, boolean onMenuScreen) {
        FRAME_PARTICLE_COUNT.set(0);
        if (!focused || minimized || onMenuScreen) {
            lastFrameNanos = 0L;
            frameSpikeUntilNanos = 0L;
            frameSpikeNow = false;
            return;
        }
        long prev = lastFrameNanos;
        lastFrameNanos = nowNanos;
        if (prev != 0L && (nowNanos - prev) > FRAME_SPIKE_THRESHOLD_NANOS) {
            frameSpikeUntilNanos = nowNanos + FRAME_SPIKE_HOLD_NANOS;
        }
        long until = frameSpikeUntilNanos;
        frameSpikeNow = until != 0L && nowNanos <= until;
    }

    public static boolean isFrameSpikeActive(boolean adaptiveEnabled) {
        return adaptiveEnabled && frameSpikeNow;
    }

    public static boolean isFrameSpikeActive(boolean adaptiveEnabled, long nowNanos) {
        if (!adaptiveEnabled) {
            return false;
        }
        long until = frameSpikeUntilNanos;
        return until != 0L && nowNanos <= until;
    }

    public static double effectiveDistance(double baseDistance, boolean adaptiveEnabled) {
        return isFrameSpikeActive(adaptiveEnabled) ? baseDistance * 0.5 : baseDistance;
    }

    public static double effectiveDistance(double baseDistance, boolean adaptiveEnabled, long nowNanos) {
        return isFrameSpikeActive(adaptiveEnabled, nowNanos) ? baseDistance * 0.5 : baseDistance;
    }

    public static void resetFrameSpikeState() {
        lastFrameNanos = 0L;
        frameSpikeUntilNanos = 0L;
        frameSpikeNow = false;
        FRAME_PARTICLE_COUNT.set(0);
    }
}
