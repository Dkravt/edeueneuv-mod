package com.dksmp.edeueneuv;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: поставить точку возврата на блоке, на котором стоишь. */
public record SetPointPayload() implements CustomPayload {

    public static final SetPointPayload INSTANCE = new SetPointPayload();
    public static final CustomPayload.Id<SetPointPayload> ID =
            new CustomPayload.Id<>(Identifier.of("edeueneuv", "set_point"));
    public static final PacketCodec<ByteBuf, SetPointPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
