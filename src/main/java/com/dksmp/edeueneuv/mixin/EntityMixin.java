package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import com.dksmp.edeueneuv.TargetLock;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Локальные контуры целей и цветная обводка Сандевистана. */
@Mixin(Entity.class)
public class EntityMixin {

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
