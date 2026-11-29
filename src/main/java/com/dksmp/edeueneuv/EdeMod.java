package com.dksmp.edeueneuv;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Общая часть мода: сеть и серверная логика (работает и на сервере, и в одиночной игре). */
public class EdeMod implements ModInitializer {

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(SetPointPayload.ID, SetPointPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(RewindPayload.ID, RewindPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PointPayload.ID, PointPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SetPointPayload.ID,
                (payload, context) -> ReturnToZero.setPoint(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(RewindPayload.ID,
                (payload, context) -> ReturnToZero.startRewind(context.player()));

        ServerTickEvents.END_SERVER_TICK.register(ReturnToZero::serverTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ReturnToZero.onDisconnect(handler.getPlayer(), server));
        ServerLifecycleEvents.SERVER_STOPPING.register(ReturnToZero::onServerStopping);
    }
}
