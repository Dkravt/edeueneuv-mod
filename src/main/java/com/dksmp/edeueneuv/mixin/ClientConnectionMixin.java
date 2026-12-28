package com.dksmp.edeueneuv.mixin;

import com.dksmp.edeueneuv.D4CBlink;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.PacketCallbacks;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holds only outgoing player-movement packets while D4C Blink is active. */
@Mixin(ClientConnection.class)
public class ClientConnectionMixin {
    @Inject(
            method = "send(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/PacketCallbacks;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void edeueneuv$holdMovementPackets(Packet<?> packet, PacketCallbacks callbacks, CallbackInfo ci) {
        if (D4CBlink.intercept((ClientConnection) (Object) this, packet, callbacks)) ci.cancel();
    }
}
