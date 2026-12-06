package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Пассивка: уворот. Работает всегда, ничего не тратит.
 *
 *  - В тебя летит стрела, трезубец или огненный шар: мгновенно отскакиваешь в сторону (каждый раз в разную:
 *    влево, вправо или назад по диагонали), так что хитбокс не задевает.
 *  - Тебя ударили в ближнем бою: переносишься за спину тому, кто ударил.
 *
 * Честно про ближний бой: удар сервер засчитывает в тот же момент, когда клиент узнаёт про замах, поэтому
 * сам удар отменить нельзя. Но сразу после него ты оказываешься у врага за спиной.
 */
public final class PassiveDodge {

    /** Пауза после увёртывания от снаряда (тики). */
    private static final int COOLDOWN_PROJECTILE = 8;
    /** Пауза после телепорта за спину (тики), чтобы не прыгать туда-сюда. */
    private static final int COOLDOWN_MELEE = 25;
    /** Дальше этого расстояния за спину не телепортируемся (блоки). */
    private static final double MAX_RANGE = 8.0;

    private static final Random RNG = new Random();
    private static int cooldown = 0;
    private static int lastHurtTime = 0;

    public static void tick(MinecraftClient client, ClientPlayerEntity player) {
        int hurt = player.hurtTime;
        boolean gotHit = hurt > lastHurtTime;
        lastHurtTime = hurt;

        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!EdeConfig.passiveDodge || !player.isAlive() || player.isSpectator() || player.hasVehicle()) return;
        if (ClientState.rewinding || EyeArrow.flying) return;

        // 1) Снаряд летит в тебя: отскок в случайную сторону
        ProjectileEntity incoming = findIncoming(client, player);
        if (incoming != null && dodgeProjectile(client, player, incoming)) {
            cooldown = COOLDOWN_PROJECTILE;
            return;
        }

        // 2) Ударили в ближнем бою: за спину ударившему
        if (gotHit) {
            LivingEntity attacker = findAttacker(client, player);
            if (attacker != null && teleportBehind(client, player, attacker)) {
                cooldown = COOLDOWN_MELEE;
            }
        }
    }

    // ===================== СНАРЯДЫ =====================

    /** Ищем стрелу, трезубец или огненный шар, который в ближайшие тики попадёт в тебя. */
    private static ProjectileEntity findIncoming(MinecraftClient client, ClientPlayerEntity player) {
        Box target = player.getBoundingBox().expand(0.35);
        for (Entity e : client.world.getEntities()) {
            if (!(e instanceof PersistentProjectileEntity) && !(e instanceof ExplosiveProjectileEntity)) continue;
            ProjectileEntity proj = (ProjectileEntity) e;
            if (proj.getOwner() == player) continue;
            if (proj.squaredDistanceTo(player) > 40.0 * 40.0) continue;

            Vec3d vel = proj.getVelocity();
            if (vel.lengthSquared() < 0.09) continue; // воткнулась или почти стоит

            boolean noGravity = proj.hasNoGravity();
            Vec3d pos = proj.getPos();
            for (int t = 0; t < 4; t++) {
                Vec3d next = pos.add(vel);
                if (target.contains(next) || target.raycast(pos, next).isPresent()) {
                    return proj;
                }
                pos = next;
                vel = vel.multiply(0.99).add(0.0, noGravity ? 0.0 : -0.05, 0.0);
            }
        }
        return null;
    }

    /** Отскок в случайную сторону: влево, вправо, назад-влево, назад-вправо (порядок каждый раз разный). */
    private static boolean dodgeProjectile(MinecraftClient client, ClientPlayerEntity player, ProjectileEntity proj) {
        Vec3d v = proj.getVelocity();
        Vec3d flat = new Vec3d(v.x, 0.0, v.z);
        if (flat.lengthSquared() < 1.0E-4) return false;
        flat = flat.normalize();
        Vec3d side = new Vec3d(-flat.z, 0.0, flat.x);

        List<Vec3d> options = new ArrayList<>();
        options.add(side);                                              // вбок
        options.add(side.multiply(-1.0));                               // в другой бок
        options.add(side.add(flat).normalize());                        // назад по диагонали
        options.add(side.multiply(-1.0).add(flat).normalize());         // назад по диагонали в другую сторону
        Collections.shuffle(options, RNG);

        for (double dist : new double[]{1.7 + RNG.nextDouble() * 0.7, 1.3}) {
            for (Vec3d dir : options) {
                // "flat" смотрит туда, куда летит снаряд: "назад" от стрелы значит по её же направлению отскок вперёд,
                // поэтому диагональ берём против полёта, чтобы уходить от линии выстрела
                Vec3d target = player.getPos().add(dir.multiply(dist));
                if (teleport(client, player, target, null)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ===================== БЛИЖНИЙ БОЙ =====================

    /** Кто только что ударил: ближайший моб/игрок, у которого сейчас идёт замах. */
    private static LivingEntity findAttacker(MinecraftClient client, ClientPlayerEntity player) {
        LivingEntity best = null;
        double bestDist = 7.0 * 7.0;
        for (Entity e : client.world.getEntities()) {
            if (e == player || e instanceof ArmorStandEntity) continue;
            if (!(e instanceof LivingEntity living) || !living.handSwinging) continue;
            double d = living.squaredDistanceTo(player);
            if (d < bestDist) {
                bestDist = d;
                best = living;
            }
        }
        return best;
    }

    private static boolean teleportBehind(MinecraftClient client, ClientPlayerEntity player, LivingEntity attacker) {
        double yaw = Math.toRadians(attacker.getHeadYaw());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        Vec3d target = new Vec3d(attacker.getX() - fx * 1.4, attacker.getY(), attacker.getZ() - fz * 1.4);
        return teleport(client, player, target, attacker.getPos());
    }

    // ===================== ТЕЛЕПОРТ =====================

    /**
     * Мгновенный шаг в точку, если весь путь свободен. Серверу уходят короткие шаги (не больше блока-двух),
     * поэтому он принимает перемещение. lookAt: если задано, разворачивает лицом к этой точке.
     */
    private static boolean teleport(MinecraftClient client, ClientPlayerEntity player, Vec3d target, Vec3d lookAt) {
        Vec3d start = player.getPos();
        Vec3d delta = target.subtract(start);
        double dist = delta.length();
        if (dist < 0.5 || dist > MAX_RANGE) return false;

        Box box = player.getBoundingBox();
        int steps = (int) Math.ceil(dist / 1.5);
        Vec3d[] points = new Vec3d[steps];
        for (int i = 1; i <= steps; i++) {
            Vec3d p = start.add(delta.multiply(i / (double) steps));
            if (!client.world.isSpaceEmpty(player, box.offset(p.subtract(start)))) return false;
            points[i - 1] = p;
        }

        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler != null) {
            for (Vec3d p : points) {
                handler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(p.x, p.y, p.z, player.isOnGround()));
            }
        }
        player.setPosition(target);

        if (lookAt != null) {
            double dx = lookAt.x - target.x;
            double dz = lookAt.z - target.z;
            if (dx * dx + dz * dz > 1.0E-4) {
                player.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
            }
        }

        // Голубой след на месте, откуда ушёл
        Sandevistan.addDodgeGhost(start, player.bodyYaw);
        return true;
    }

    private PassiveDodge() {}
}
