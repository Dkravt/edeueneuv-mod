package com.dksmp.edeueneuv;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент: где сейчас стоит точка возврата (или что её больше нет). */
public record PointPayload(boolean set, int x, int y, int z, String dimension) implements CustomPayload {

    public static final CustomPayload.Id<PointPayload> ID =
            new CustomPayload.Id<>(Identifier.of("edeueneuv", "point"));
    public static final PacketCodec<ByteBuf, PointPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.BOOL, PointPayload::set,
            PacketCodecs.INTEGER, PointPayload::x,
            PacketCodecs.INTEGER, PointPayload::y,
            PacketCodecs.INTEGER, PointPayload::z,
            PacketCodecs.STRING, PointPayload::dimension,
            PointPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
