package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Красит обводку: голубой, тёмно-синий, зелёный (меняется за секунду). */
@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$outlineColor(CallbackInfoReturnable<Integer> cir) {
        if (Sandevistan.shouldOutline((Entity) (Object) this)) {
            cir.setReturnValue(Sandevistan.outlineColor());
        }
    }
}
