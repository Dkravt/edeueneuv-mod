package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.Sandevistan;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Версия Сандевистана с блинком: пока кнопка зажата, пакеты движения не уходят на сервер, а копятся.
 * Сервер видит тебя на старом месте. Когда отпускаешь кнопку, очередь отправляется.
 */
@Mixin(ClientCommonNetworkHandler.class)
public class ClientCommonNetworkHandlerMixin {

    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void edeueneuv$holdMovement(Packet<?> packet, CallbackInfo ci) {
        if (Sandevistan.blinkActive && packet instanceof PlayerMoveC2SPacket) {
            Sandevistan.queue.add(packet);
            ci.cancel();
        }
    }
}
