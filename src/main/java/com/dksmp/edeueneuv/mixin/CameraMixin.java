package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.EyeArrow;
import com.dksmp.edeueneuv.TargetLock;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Камера поддерживает полёт глаза-стрелы и наблюдение от лица выбранной цели. */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setPos(Vec3d pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void edeueneuv$update(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                  boolean inverseView, float tickDelta, CallbackInfo ci) {
        EyeArrow.CamPose pose = EyeArrow.cameraPose(tickDelta);
        if (pose != null) {
            this.setPos(pose.pos());
            if (pose.hasRotation()) {
                this.setRotation(pose.yaw(), pose.pitch());
            }
            return;
        }

        TargetLock.CameraPose targetPose = TargetLock.cameraPose(tickDelta);
        if (targetPose != null) {
            this.setPos(targetPose.pos());
            this.setRotation(targetPose.yaw(), targetPose.pitch());
        }
    }

    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$third(CallbackInfoReturnable<Boolean> cir) {
        if (EyeArrow.cameraDetached()) {
            cir.setReturnValue(true);
        } else if (TargetLock.cameraLocked()) {
            cir.setReturnValue(TargetLock.isThirdPersonView());
        }
    }
}
