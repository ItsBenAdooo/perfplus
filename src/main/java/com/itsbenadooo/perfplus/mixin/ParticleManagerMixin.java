package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Purely cosmetic client-side ambient particle budgeting plus safe local spectator
 * block-breaking particle suppression (MC-46766 scope). Leaves gameplay-critical
 * particles and other players' world break debris (world event 2001) intact.
 * Auto-yields the spectator fix if Debugify is loaded.
 */
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @Unique
    private static final Map<ParticleType<?>, Boolean> PERFPLUS_AMBIENT_CACHE = new ConcurrentHashMap<>();

    @Inject(
            method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void perfplus$budgetCosmeticParticle(
            ParticleEffect parameters,
            double x,
            double y,
            double z,
            double velocityX,
            double velocityY,
            double velocityZ,
            CallbackInfoReturnable<Particle> cir
    ) {
        if (parameters == null) {
            return;
        }
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.particleOptimizationEnabled) {
            return;
        }
        ParticleType<?> type = parameters.getType();
        Boolean isAmbient = PERFPLUS_AMBIENT_CACHE.get(type);
        if (isAmbient == null) {
            Identifier id = Registries.PARTICLE_TYPE.getId(type);
            isAmbient = id != null && PerfPlusRuntime.isAmbientParticle(id.getNamespace(), id.getPath());
            PERFPLUS_AMBIENT_CACHE.putIfAbsent(type, isAmbient);
        }
        if (!isAmbient) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        if (cfg.reduceParticlesWhenUnfocused && !client.isWindowFocused()) {
            cir.setReturnValue(null);
            return;
        }
        long now = System.nanoTime();
        double maxDist = PerfPlusRuntime.effectiveDistance(cfg.maxParticleDistance, cfg.adaptiveFrameSmoothing, now);
        double distSq = perfplus$squaredDistanceFromCamera(client, x, y, z);
        if (distSq >= 0.0 && PerfPlusRuntime.isBeyondDistance(distSq, maxDist)) {
            cir.setReturnValue(null);
            return;
        }
        float effectiveRate = PerfPlusRuntime.isFrameSpikeActive(cfg.adaptiveFrameSmoothing, now)
                ? cfg.ambientParticleRate * 0.25f
                : cfg.ambientParticleRate;
        if (effectiveRate < 1.0f) {
            float sample = ThreadLocalRandom.current().nextFloat();
            if (!PerfPlusRuntime.shouldAllowByRate(effectiveRate, sample)) {
                cir.setReturnValue(null);
                return;
            }
        }
        if (!PerfPlusRuntime.tryAcquireParticleBudget(now, cfg.maxAmbientParticlesPerSecond)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(
            method = "addBlockBreakingParticles(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void perfplus$suppressSpectatorBreakingParticles(BlockPos pos, Direction direction, CallbackInfo ci) {
        if (shouldSuppressSpectatorBreakFx()) {
            ci.cancel();
        }
    }

    private static double perfplus$squaredDistanceFromCamera(MinecraftClient client, double x, double y, double z) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity != null) {
            double dx = x - cameraEntity.getX();
            double dy = y - cameraEntity.getEyeY();
            double dz = z - cameraEntity.getZ();
            return dx * dx + dy * dy + dz * dz;
        }
        if (client.player != null) {
            return client.player.squaredDistanceTo(x, y, z);
        }
        return -1.0;
    }

    private static boolean shouldSuppressSpectatorBreakFx() {
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.fixSpectatorBlockBreakEffects || PerfPlusRuntime.shouldYieldBugfixes(cfg.respectCompanionMods)) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.player != null && client.player.isSpectator();
    }
}
