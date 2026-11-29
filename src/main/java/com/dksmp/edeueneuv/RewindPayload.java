package com.dksmp.edeueneuv;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: пройти запомненный путь обратно к точке. */
public record RewindPayload() implements CustomPayload {

    public static final RewindPayload INSTANCE = new RewindPayload();
    public static final CustomPayload.Id<RewindPayload> ID =
            new CustomPayload.Id<>(Identifier.of("edeueneuv", "rewind"));
    public static final PacketCodec<ByteBuf, RewindPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
