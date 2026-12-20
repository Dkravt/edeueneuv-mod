package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.particle.ParticleTypes;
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
 * Активный режим уклонения: H включает, повторное H выключает.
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
    private static boolean active = false;
    private static int visualTicks = 0;
    private static int eyeFlashTicks = 0;
    private static final int[] EDGE_COLORS = {0x000000, 0x171717, 0x303030, 0x666666, 0xB8B8B8,
            0xFFFFFF, 0xFFB8B8, 0xD83232, 0x8F101C, 0x3D0008};

    public static boolean isActive() { return active; }

    public static void toggle(MinecraftClient client, ClientPlayerEntity player) {
        active = !active;
        cooldown = 0;
        lastHurtTime = player == null ? 0 : player.hurtTime;
        eyeFlashTicks = 0;
        if (active) {
            EdeSounds.playDodgeOn(client);
            if (player != null) player.sendMessage(net.minecraft.text.Text.literal("Уклонение: ВКЛ"), true);
        } else if (player != null) {
            player.sendMessage(net.minecraft.text.Text.literal("Уклонение: ВЫКЛ"), true);
        }
    }

    public static void reset() {
        active = false;
        cooldown = 0;
        lastHurtTime = 0;
        visualTicks = 0;
        eyeFlashTicks = 0;
    }

    public static void tickVisuals(MinecraftClient client, ClientPlayerEntity player) {
        if (!active) return;
        visualTicks++;
        if (eyeFlashTicks > 0) eyeFlashTicks--;
        if (client.options.getPerspective() != Perspective.FIRST_PERSON && visualTicks % 4 == 0) {
            double angle = visualTicks * 0.17;
            for (int i = 0; i < 3; i++) {
                double a = angle + i * Math.PI * 2.0 / 3.0;
                double x = player.getX() + Math.cos(a) * 0.72;
                double z = player.getZ() + Math.sin(a) * 0.72;
                double y = player.getY() + 1.0 + Math.sin(angle * 1.7 + i) * 0.22;
                client.world.addParticle(ParticleTypes.ENCHANT, x, y, z,
                        Math.cos(a) * 0.015, 0.025, Math.sin(a) * 0.015);
            }
        }
    }

    public static void drawHud(DrawContext ctx, int width, int height) {
        if (!active) return;
        int colorIndex = (visualTicks / 4) % EDGE_COLORS.length;
        int rgb = eyeFlashTicks > 0 ? 0x000000 : EDGE_COLORS[colorIndex];
        int next = eyeFlashTicks > 0 ? 0x000000 : EDGE_COLORS[(colorIndex + 1) % EDGE_COLORS.length];
        int thickness = Math.max(3, Math.min(8, width / 190));
        int alpha = eyeFlashTicks > 0 ? 230 : 145;
        int color = (alpha << 24) | rgb;
        ctx.fill(0, 0, thickness, height, color);
        ctx.fill(width - thickness, 0, width, height, color);
        // Боковые глитч-полосы: верх и низ экрана намеренно не затрагиваются.
        for (int i = 0; i < 5; i++) {
            int y = Math.floorMod(visualTicks * (7 + i * 3) + i * 43, Math.max(1, height - 5));
            int len = 3 + Math.floorMod(visualTicks + i * 11, 13);
            int glitch = (95 << 24) | (i % 2 == 0 ? rgb : next);
            ctx.fill(0, y, thickness + len, y + 1 + (i % 2), glitch);
            ctx.fill(width - thickness - len, y, width, y + 1 + (i % 2), glitch);
        }
        drawSnakeEye(ctx, 17, height / 2, eyeFlashTicks > 0, visualTicks);
        drawSnakeEye(ctx, width - 17, height / 2, eyeFlashTicks > 0, visualTicks);
    }

    private static void drawSnakeEye(DrawContext ctx, int cx, int cy, boolean hitFlash, int ticks) {
        boolean blink = !hitFlash && Math.floorMod(ticks, 76) < 4;
        int outer = hitFlash ? 0xFF000000 : 0xFFE8DADA;
        int iris = hitFlash ? 0xFF000000 : 0xFF9E1826;
        ctx.fill(cx - 8, cy - 4, cx + 8, cy + 4, outer);
        if (!blink) {
            ctx.fill(cx - 5, cy - 3, cx + 5, cy + 3, iris);
            ctx.fill(cx - 1, cy - 3, cx + 1, cy + 3, 0xFF080808);
            ctx.fill(cx - 4, cy - 2, cx - 2, cy - 1, 0xFFFFFFFF);
        } else {
            ctx.fill(cx - 7, cy - 1, cx + 7, cy + 1, 0xFF080808);
        }
    }

    public static void tick(MinecraftClient client, ClientPlayerEntity player) {
        int hurt = player.hurtTime;
        boolean gotHit = hurt > lastHurtTime;
        lastHurtTime = hurt;
        if (gotHit && active) eyeFlashTicks = 3;
        if (!active) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!player.isAlive() || player.isSpectator() || player.hasVehicle()) return;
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
        options.add(side);
        options.add(side.multiply(-1.0));
        options.add(flat);
        options.add(flat.multiply(-1.0));
        options.add(side.add(flat).normalize());
        options.add(side.multiply(-1.0).add(flat).normalize());
        options.add(side.add(flat.multiply(-1.0)).normalize());
        options.add(side.multiply(-1.0).add(flat.multiply(-1.0)).normalize());
        Collections.shuffle(options, RNG);

        for (double dist : new double[]{1.8 + RNG.nextDouble() * 0.6, 1.3, 2.2}) {
            for (Vec3d dir : options) {
                Vec3d target = player.getPos().add(dir.multiply(dist));
                if (isSafeLanding(player, proj, target) && teleport(client, player, target, null)) return true;
            }
        }
        // Если безопасного бокового шага нет, пробуем оказаться за спиной владельца снаряда.
        if (proj.getOwner() instanceof LivingEntity owner && teleportBehind(client, player, owner)) return true;
        return false;
    }

    /** Проверяем, что прогнозируемая траектория снаряда не пересекает новый хитбокс игрока. */
    private static boolean isSafeLanding(ClientPlayerEntity player, ProjectileEntity projectile, Vec3d target) {
        Box landing = player.getBoundingBox().offset(target.subtract(player.getPos())).expand(0.2);
        Vec3d pos = projectile.getPos();
        Vec3d velocity = projectile.getVelocity();
        boolean noGravity = projectile.hasNoGravity();
        for (int tick = 0; tick < 8; tick++) {
            pos = pos.add(velocity);
            if (landing.contains(pos)) return false;
            velocity = velocity.multiply(0.99).add(0.0, noGravity ? 0.0 : -0.05, 0.0);
        }
        return true;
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

        // След на месте, откуда ушёл, и звук успешного уклонения.
        Sandevistan.addDodgeGhost(start, player.bodyYaw);
        EdeSounds.playDodgeStep(client);
        return true;
    }

    private PassiveDodge() {}
}
