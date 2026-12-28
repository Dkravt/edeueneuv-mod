package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import com.dksmp.edeueneuv.Clairvoyance;
import com.dksmp.edeueneuv.TargetLock;
import com.dksmp.edeueneuv.TimeStop;
import com.dksmp.edeueneuv.FlagFlight;
import net.minecraft.client.MinecraftClient;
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

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$localBlinkInvisible(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == entity && FlagFlight.isClientBlinkActive()) cir.setReturnValue(true);
    }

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

    @Inject(method = "isGlowing", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$targetGlow(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (TargetLock.isTarget(entity) || Clairvoyance.isHighlightedEntity(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$outlineColor(CallbackInfoReturnable<Integer> cir) {
        Entity entity = (Entity) (Object) this;
        if (Clairvoyance.isHighlightedEntity(entity)) {
            cir.setReturnValue(Clairvoyance.outlineColor());
        } else if (TargetLock.isTarget(entity)) {
            boolean white = (System.nanoTime() / 300_000_000L & 1L) == 0L;
            cir.setReturnValue(white ? 0xFFFFFF : 0xA0A0A0);
        } else if (Sandevistan.shouldOutline(entity)) {
            cir.setReturnValue(Sandevistan.outlineColor());
        }
    }
}
