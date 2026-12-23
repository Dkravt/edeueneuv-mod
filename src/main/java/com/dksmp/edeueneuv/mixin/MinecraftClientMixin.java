package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import com.dksmp.edeueneuv.Clairvoyance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Включает контуры целей и визуальные эффекты Сандевистана. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {

    @Inject(method = "hasOutline", at = @At("RETURN"), cancellable = true)
    private void edeueneuv$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && (Sandevistan.shouldOutline(entity)
                || Clairvoyance.isHighlightedEntity(entity))) {
            cir.setReturnValue(true);
        }
    }
}
