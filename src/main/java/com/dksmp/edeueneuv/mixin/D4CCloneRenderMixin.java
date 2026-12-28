package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.D4CCloneManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class D4CCloneRenderMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void edeueneuv$shrinkRemovedClone(AbstractClientPlayerEntity entity, float yaw, float tickDelta,
                                               MatrixStack matrices,
                                               net.minecraft.client.render.VertexConsumerProvider consumers,
                                               int light, CallbackInfo ci) {
        float progress = D4CCloneManager.getRemovalProgress(entity);
        if (progress > 0f) {
            matrices.scale(1.0f, Math.max(0.001f, 1.0f - progress), 1.0f);
        }
    }
}
