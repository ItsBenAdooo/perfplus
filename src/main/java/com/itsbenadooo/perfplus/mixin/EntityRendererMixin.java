package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips cosmetic ground shadow blobs on distant entities using 1.21.11's EntityRenderState.
 * Entities themselves remain 100% visible (no unfair visibility or culling advantage).
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<S extends EntityRenderState> {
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
        if (PerfPlusRuntime.isBeyondDistance(state.squaredDistanceToCamera, cfg.maxEntityShadowDistance)) {
            cir.setReturnValue(0.0f);
        }
    }
}
