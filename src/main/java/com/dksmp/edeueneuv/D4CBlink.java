package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.PacketCallbacks;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

import java.util.ArrayList;
import java.util.List;

/** Shared packet-buffer Blink used by D4C abilities. */
public final class D4CBlink {
    private record QueuedMove(Packet<?> packet, PacketCallbacks callbacks) {}

    private static final int MAX_BUFFERED_PACKETS = 4096;
    private static final List<QueuedMove> BUFFER = new ArrayList<>();
    private static boolean active;
    private static boolean replaying;

    public static synchronized void start() {
        BUFFER.clear();
        active = true;
    }

    public static synchronized boolean isActive() {
        return active;
    }

    public static boolean intercept(ClientConnection connection, Packet<?> packet, PacketCallbacks callbacks) {
        if (!(packet instanceof PlayerMoveC2SPacket)) return false;
        synchronized (D4CBlink.class) {
            if (!active || replaying) return false;
            if (BUFFER.size() >= MAX_BUFFERED_PACKETS) flushTo(connection);
            BUFFER.add(new QueuedMove(packet, callbacks));
            return true;
        }
    }

    public static void stop(MinecraftClient client) {
        ClientConnection connection = client.getNetworkHandler() == null
                ? null : client.getNetworkHandler().getConnection();
        synchronized (D4CBlink.class) {
            active = false;
            if (connection == null) {
                BUFFER.clear();
                return;
            }
            flushTo(connection);
        }
    }

    /** Disconnect cleanup: never replay packets into a later connection. */
    public static synchronized void reset() {
        active = false;
        replaying = false;
        BUFFER.clear();
    }

    private static void flushTo(ClientConnection connection) {
        if (BUFFER.isEmpty()) return;
        replaying = true;
        try {
            for (QueuedMove move : BUFFER) connection.send(move.packet(), move.callbacks());
            BUFFER.clear();
        } finally {
            replaying = false;
        }
    }

    private D4CBlink() {}
}
