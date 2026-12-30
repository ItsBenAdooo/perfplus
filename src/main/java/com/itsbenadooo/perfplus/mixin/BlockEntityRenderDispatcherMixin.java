package com.itsbenadooo.perfplus.mixin;

import com.itsbenadooo.perfplus.PerfPlusClient;
import com.itsbenadooo.perfplus.config.PerfPlusConfig;
import com.itsbenadooo.perfplus.util.PerfPlusRuntime;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips rendering distant block entities (chests, signs, banners, skulls, beds)
 * beyond the configured distance from the camera. Beacons are always kept visible.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
    @Inject(
            method = "get(Lnet/minecraft/block/entity/BlockEntity;)Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private <E extends BlockEntity> void perfplus$cullDistantBlockEntity(
            E blockEntity,
            CallbackInfoReturnable<BlockEntityRenderer<E>> cir
    ) {
        if (blockEntity == null || blockEntity instanceof BeaconBlockEntity) {
            return;
        }
        PerfPlusConfig cfg = PerfPlusClient.getConfig();
        if (!cfg.blockEntityCullingEnabled) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return;
        }
        Entity cam = client.getCameraEntity();
        if (cam == null) {
            cam = client.player;
        }
        if (cam == null) {
            return;
        }
        BlockPos pos = blockEntity.getPos();
        double dx = (pos.getX() + 0.5) - cam.getX();
        double dy = (pos.getY() + 0.5) - cam.getEyeY();
        double dz = (pos.getZ() + 0.5) - cam.getZ();
        double distSq = dx * dx + dy * dy + dz * dz;
        if (PerfPlusRuntime.isBeyondDistance(distSq, cfg.maxBlockEntityDistance)) {
            cir.setReturnValue(null);
        }
    }
}
