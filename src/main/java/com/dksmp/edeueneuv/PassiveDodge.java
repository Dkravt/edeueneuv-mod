package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Пассивка: уворот. Если в тебя летит стрела, трезубец или огненный шар, ты мгновенно отскакиваешь
 * в сторону, так что хитбокс не задевает. Работает всегда, ничего не тратит.
 *
 * Честно про ближний бой: удар по тебе сервер засчитывает в тот же момент, когда клиент узнаёт про замах,
 * поэтому от ударов рукой клиентский мод увернуться не может. Здесь только снаряды.
 */
public final class PassiveDodge {

    /** Насколько отскакиваем в сторону (блоков): хитбокс игрока 0.6, этого хватает с запасом. */
    private static final double SIDESTEP = 1.9;
    /** Пауза между увёртываниями (тики). */
    private static final int COOLDOWN = 8;

    private static int cooldown = 0;

    public static void tick(MinecraftClient client, ClientPlayerEntity player) {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!EdeConfig.passiveDodge || !player.isAlive() || player.isSpectator() || player.hasVehicle()) return;
        if (ClientState.rewinding || EyeArrow.flying) return;

        ProjectileEntity incoming = findIncoming(client, player);
        if (incoming == null) return;

        // Сторона: перпендикуляр к направлению полёта (пробуем обе)
        Vec3d v = incoming.getVelocity();
        Vec3d flat = new Vec3d(v.x, 0.0, v.z);
        if (flat.lengthSquared() < 1.0E-4) return;
        flat = flat.normalize();
        Vec3d side = new Vec3d(-flat.z, 0.0, flat.x);

        for (double dist : new double[]{SIDESTEP, 1.4}) {
            for (double sign : new double[]{1.0, -1.0}) {
                Vec3d target = player.getPos().add(side.multiply(dist * sign));
                if (teleport(client, player, target)) {
                    cooldown = COOLDOWN;
                    return;
                }
            }
        }
    }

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

    /** Мгновенный шаг в точку, если там свободно. Серверу уходят короткие шаги, поэтому он принимает перемещение. */
    private static boolean teleport(MinecraftClient client, ClientPlayerEntity player, Vec3d target) {
        Vec3d start = player.getPos();
        Vec3d delta = target.subtract(start);
        double dist = delta.length();
        if (dist < 0.5) return false;

        Box box = player.getBoundingBox();
        int steps = (int) Math.ceil(dist / 1.0);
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

        // Голубой след на месте, откуда отскочил
        Sandevistan.addDodgeGhost(start, player.bodyYaw);
        return true;
    }

    private PassiveDodge() {}
}
