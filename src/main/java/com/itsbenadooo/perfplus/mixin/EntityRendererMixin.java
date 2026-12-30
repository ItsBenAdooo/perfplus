package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips cosmetic ground shadow blobs and distant entity nameplates/labels.
 * Entities themselves remain 100% visible (no unfair visibility or culling advantage).
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(
            method = "getShadowRadius(Lnet/minecraft/client/render/entity/state/EntityRenderState;)F",
            at = @At("RETURN"),
            cancellable = true
    )
    private void perfplus$cullDistantShadow(S state, CallbackInfoReturnable<Float> cir) {
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.shadowCullingEnabled || state == null) {
            return;
        }
        if (cir.getReturnValueF() <= 0.0f) {
            return;
        }
        double maxDist = PerfPlusRuntime.effectiveDistance(
                cfg.maxEntityShadowDistance,
                cfg.adaptiveFrameSmoothing,
                System.nanoTime()
        );
        if (PerfPlusRuntime.isBeyondDistance(state.squaredDistanceToCamera, maxDist)) {
            cir.setReturnValue(0.0f);
        }
    }

    @Inject(
            method = "hasLabel(Lnet/minecraft/entity/Entity;D)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void perfplus$cullDistantLabel(T entity, double squaredDistanceToCamera, CallbackInfoReturnable<Boolean> cir) {
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.entityLabelCullingEnabled) {
            return;
        }
        double maxDist = PerfPlusRuntime.effectiveDistance(
                cfg.maxEntityLabelDistance,
                cfg.adaptiveFrameSmoothing,
                System.nanoTime()
        );
        if (PerfPlusRuntime.isBeyondDistance(squaredDistanceToCamera, maxDist)) {
            cir.setReturnValue(false);
        }
    }
}
