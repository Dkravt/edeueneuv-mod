package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.D4CCloneManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Right-clicking one of the local D4C copies starts its flag-drop removal animation. */
@Mixin(MinecraftClient.class)
public class D4CCloneClickMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$removeD4CCopy(CallbackInfo ci) {
        if (D4CCloneManager.handleRightClick((MinecraftClient) (Object) this)) ci.cancel();
    }
}
