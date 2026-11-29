package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Скилл 1: "Возврат к нулю". Вся логика на сервере, поэтому все видят, как ты ходишь,
 * а телепорт и загрузка чанка работают честно.
 *
 *  - Shift+X: точка на блоке, на котором стоишь. Сервер держит чанк загруженным, пока точка стоит.
 *  - Если здоровья становится меньше 3 (1,5 сердца), тебя телепортирует к точке, точка сгорает.
 *  - Путь от точки запоминается. X: пройти этот путь обратно задом наперёд на двойной скорости.
 */
public final class ReturnToZero {

    /** Если здоровья меньше этого, телепорт к точке. */
    private static final float HP_LIMIT = 3.0f;
    /** Сколько шагов пути помним (примерно 10 минут ходьбы). */
    private static final int MAX_PATH = 12000;
    /** Сколько шагов пути проходим за тик при возврате: 2 = двойная скорость. */
    private static final int REWIND_STEPS_PER_TICK = 2;

    /** Один шаг пути: где ты был и куда смотрел. */
    private static final class Sample {
        final double x, y, z;
        final float yaw, pitch;

        Sample(double x, double y, double z, float yaw, float pitch) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private static final class Data {
        RegistryKey<World> dimension;
        BlockPos block;
        Vec3d pos;
        final List<Sample> path = new ArrayList<>();
        /** Телепорт по здоровью включается, только когда здоровье уже было не ниже лимита. */
        boolean armed;
        boolean rewinding;
        int rewindIndex;
    }

    private static final Map<UUID, Data> DATA = new HashMap<>();
    /** Какие чанки мы держим загруженными: "измерение|x|z" -> сколько точек на них. */
    private static final Map<String, Integer> FORCED = new HashMap<>();

    // ===================== КОМАНДЫ ОТ КЛИЕНТА =====================

    public static void setPoint(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        BlockPos below = BlockPos.ofFloored(player.getX(), player.getY() - 0.1, player.getZ());
        if (!player.isOnGround() || world.getBlockState(below).isAir()) {
            player.sendMessage(Text.literal("Встань на блок, чтобы поставить точку возврата"), true);
            return;
        }

        removePoint(player, world.getServer(), false);

        Data d = new Data();
        d.dimension = world.getRegistryKey();
        d.block = below.toImmutable();
        d.pos = new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5);
        d.armed = player.getHealth() >= HP_LIMIT;
        d.path.add(new Sample(player.getX(), player.getY(), player.getZ(), player.getYaw(), player.getPitch()));
        DATA.put(player.getUuid(), d);

        forceChunk(world, d.block, true);
        sendPoint(player, true, d);
        player.sendMessage(Text.literal("Точка возврата установлена"), true);
    }

    public static void startRewind(ServerPlayerEntity player) {
        Data d = DATA.get(player.getUuid());
        if (d == null) return;
        if (!player.getServerWorld().getRegistryKey().equals(d.dimension)) {
            player.sendMessage(Text.literal("Точка возврата в другом измерении"), true);
            return;
        }
        if (d.rewinding || d.path.size() < 2) return;

        d.rewinding = true;
        d.rewindIndex = d.path.size() - 1;
        player.sendMessage(Text.literal("Возврат к нулю"), true);
    }

    // ===================== КАЖДЫЙ ТИК =====================

    public static void serverTick(MinecraftServer server) {
        if (DATA.isEmpty()) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            Data d = DATA.get(player.getUuid());
            if (d == null) continue;

            float hp = player.getHealth();
            if (hp >= HP_LIMIT) d.armed = true;

            // Здоровья меньше 3: сразу к точке
            if (d.armed && hp < HP_LIMIT && player.isAlive()) {
                emergencyTeleport(player, d, server);
                continue;
            }

            // Путь пишем и возвращаемся по нему только в том же измерении, что и точка
            if (!player.getServerWorld().getRegistryKey().equals(d.dimension)) {
                d.path.clear();
                d.rewinding = false;
                continue;
            }

            if (d.rewinding) {
                stepRewind(player, d);
            } else {
                record(player, d);
            }
        }
    }

    private static void record(ServerPlayerEntity player, Data d) {
        Sample last = d.path.isEmpty() ? null : d.path.get(d.path.size() - 1);
        if (last != null) {
            double dx = player.getX() - last.x;
            double dy = player.getY() - last.y;
            double dz = player.getZ() - last.z;
            if (dx * dx + dy * dy + dz * dz < 0.01) return; // стоим на месте: ничего не пишем
        }
        d.path.add(new Sample(player.getX(), player.getY(), player.getZ(), player.getYaw(), player.getPitch()));
        if (d.path.size() > MAX_PATH) {
            d.path.remove(0);
        }
    }

    private static void stepRewind(ServerPlayerEntity player, Data d) {
        d.rewindIndex -= REWIND_STEPS_PER_TICK;
        if (d.rewindIndex <= 0) {
            // Дошли до точки
            Sample first = d.path.get(0);
            teleportSameWorld(player, d.pos.x, d.pos.y, d.pos.z, first.yaw, first.pitch);
            d.rewinding = false;
            d.path.clear();
            d.path.add(new Sample(d.pos.x, d.pos.y, d.pos.z, first.yaw, first.pitch));
            return;
        }
        Sample s = d.path.get(d.rewindIndex);
        teleportSameWorld(player, s.x, s.y, s.z, s.yaw, s.pitch);
    }

    private static void teleportSameWorld(ServerPlayerEntity player, double x, double y, double z,
                                          float yaw, float pitch) {
        player.networkHandler.requestTeleport(x, y, z, yaw, pitch);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0f;
    }

    private static void emergencyTeleport(ServerPlayerEntity player, Data d, MinecraftServer server) {
        ServerWorld target = server.getWorld(d.dimension);
        if (target == null) return;

        target.getChunk(d.block); // на всякий случай загружаем чанк с точкой

        if (player.getServerWorld() == target) {
            teleportSameWorld(player, d.pos.x, d.pos.y, d.pos.z, player.getYaw(), player.getPitch());
        } else {
            player.teleport(target, d.pos.x, d.pos.y, d.pos.z, player.getYaw(), player.getPitch());
            player.fallDistance = 0f;
        }
        removePoint(player, server, true);
        player.sendMessage(Text.literal("Возврат к нулю: ты вернулся к песочным часам"), true);
    }

    // ===================== ТОЧКА И ЧАНК =====================

    private static void removePoint(ServerPlayerEntity player, MinecraftServer server, boolean notify) {
        Data d = DATA.remove(player.getUuid());
        if (d == null) return;
        ServerWorld world = server.getWorld(d.dimension);
        if (world != null) {
            forceChunk(world, d.block, false);
        }
        if (notify) {
            sendPoint(player, false, d);
        }
    }

    private static void forceChunk(ServerWorld world, BlockPos block, boolean force) {
        int cx = block.getX() >> 4;
        int cz = block.getZ() >> 4;
        String key = world.getRegistryKey().getValue() + "|" + cx + "|" + cz;
        int count = FORCED.getOrDefault(key, 0);
        if (force) {
            if (count == 0) {
                world.setChunkForced(cx, cz, true);
            }
            FORCED.put(key, count + 1);
        } else if (count > 0) {
            if (count == 1) {
                world.setChunkForced(cx, cz, false);
                FORCED.remove(key);
            } else {
                FORCED.put(key, count - 1);
            }
        }
    }

    private static void sendPoint(ServerPlayerEntity player, boolean set, Data d) {
        ServerPlayNetworking.send(player, new PointPayload(set,
                d.block.getX(), d.block.getY(), d.block.getZ(), d.dimension.getValue().toString()));
    }

    // ===================== ВЫХОД ИГРОКА И ОСТАНОВКА СЕРВЕРА =====================

    public static void onDisconnect(ServerPlayerEntity player, MinecraftServer server) {
        removePoint(player, server, false);
    }

    public static void onServerStopping(MinecraftServer server) {
        // Снимаем принудительную загрузку чанков, чтобы они не остались загруженными навсегда
        for (Data d : DATA.values()) {
            ServerWorld world = server.getWorld(d.dimension);
            if (world != null) {
                forceChunk(world, d.block, false);
            }
        }
        DATA.clear();
        FORCED.clear();
    }

    private ReturnToZero() {}
}
