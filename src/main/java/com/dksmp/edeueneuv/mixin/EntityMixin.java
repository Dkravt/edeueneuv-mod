package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import com.dksmp.edeueneuv.TargetLock;
import com.dksmp.edeueneuv.TimeStop;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Локальные контуры целей, Сандевистана и визуальная остановка сущностей. */
@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$freezeEntityTick(CallbackInfo ci) {
        if (TimeStop.shouldFreeze((Entity) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "getLerpedPos", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$freezeRenderPosition(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
        Vec3d position = TimeStop.frozenPosition((Entity) (Object) this);
        if (position != null) cir.setReturnValue(position);
    }

    @Inject(method = "getLerpedYaw", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$freezeRenderYaw(float tickDelta, CallbackInfoReturnable<Float> cir) {
        Float yaw = TimeStop.frozenYaw((Entity) (Object) this);
        if (yaw != null) cir.setReturnValue(yaw);
    }

    @Inject(method = "getLerpedPitch", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$freezeRenderPitch(float tickDelta, CallbackInfoReturnable<Float> cir) {
        Float pitch = TimeStop.frozenPitch((Entity) (Object) this);
        if (pitch != null) cir.setReturnValue(pitch);
    }

    @Inject(method = "isGlowing", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$targetGlow(CallbackInfoReturnable<Boolean> cir) {
        if (TargetLock.isTarget((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$outlineColor(CallbackInfoReturnable<Integer> cir) {
        if (TargetLock.isTarget((Entity) (Object) this)) {
            // Чередуем светло-серую и белую обводку: чёрный теряется в темноте.
            boolean white = (System.nanoTime() / 300_000_000L & 1L) == 0L;
            cir.setReturnValue(white ? 0xFFFFFF : 0xA0A0A0);
        } else if (Sandevistan.shouldOutline((Entity) (Object) this)) {
            cir.setReturnValue(Sandevistan.outlineColor());
        }
    }
}
