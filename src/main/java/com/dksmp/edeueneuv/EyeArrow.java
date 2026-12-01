package com.dksmp.edeueneuv;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Пассивный скилл: зелёная стрела-глаз. Работает всегда, в любом мире и на любом сервере.
 *
 *  - Лук в руке и нет стрел: над хотбаром 3 зелёные стрелы. Зажал правую кнопку и отпустил: стрела
 *    вылетает (видишь только ты), через миг древко ломается, дальше летит один глаз, а ты смотришь
 *    его глазами и рулишь мышью. В стену не пролетает. Убрал лук: стрела пропадает.
 *  - Три стрелы кончились: перезарядка 30 секунд.
 *  - Лук со стрелами: стреляешь как обычно, камера летит вместе со стрелой (можно выключить в настройках).
 */
public final class EyeArrow {

    public static final int MAX_CHARGES = 3;
    private static final int COOLDOWN_TICKS = 30 * 20;
    /** Сколько тиков надо подержать кнопку, чтобы стрела вылетела (чтобы случайный клик не тратил заряд). */
    private static final int MIN_DRAW_TICKS = 5;
    /** На каком тике древко ломается. */
    public static final int SHAFT_BREAK_TICK = 8;
    /** За сколько тиков камера переезжает с твоей головы на глаз. */
    public static final int CAM_BLEND_TICKS = 12;
    private static final double MAX_RANGE = 120.0;

    private static final Identifier ICON = Identifier.of("edeueneuv", "textures/eye_arrow.png");

    /** Где должна стоять камера (и куда смотреть, если надо). */
    public record CamPose(Vec3d pos, boolean hasRotation, float yaw, float pitch) {}

    /** Обломок древка. */
    public static final class Debris {
        public Vec3d pos;
        public Vec3d vel;
        public float rotY;
        public float rotX;
        public int age = 0;
    }

    // --- состояние ---
    public static int charges = MAX_CHARGES;
    public static int cooldown = 0;
    private static int drawTicks = 0;

    public static boolean flying = false;
    public static Vec3d pos = Vec3d.ZERO;
    public static Vec3d prevPos = Vec3d.ZERO;
    /** Куда летит глаз прямо сейчас (куда ты смотришь). */
    public static Vec3d heading = new Vec3d(0.0, 0.0, 1.0);
    public static int age = 0;
    private static double traveled = 0.0;
    private static Input savedInput = null;
    public static final List<Debris> debris = new ArrayList<>();

    /** Настоящая стрела, за которой летит камера. */
    private static PersistentProjectileEntity follow = null;
    private static int followAge = 0;
    private static final Set<Integer> seen = new HashSet<>();
    private static final Random RNG = new Random();

    public static void reset() {
        charges = MAX_CHARGES;
        cooldown = 0;
        drawTicks = 0;
        flying = false;
        age = 0;
        traveled = 0.0;
        savedInput = null;
        debris.clear();
        follow = null;
        followAge = 0;
        seen.clear();
    }

    // ===================== КАЖДЫЙ ТИК =====================

    public static void tick(MinecraftClient client, ClientPlayerEntity player) {
        if (cooldown > 0) {
            cooldown--;
            if (cooldown == 0) charges = MAX_CHARGES;
        }

        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        boolean bowInHand = main.isOf(Items.BOW) || off.isOf(Items.BOW);

        updateDebris();
        trackRealArrow(client, player, bowInHand);

        if (flying) {
            if (!bowInHand || !player.isAlive()) {
                endFlight(client, player, false); // убрал лук: стрела пропадает
            } else {
                flightTick(client, player);
            }
            return;
        }

        boolean canUse = bowInHand && !hasAmmo(player) && charges > 0 && cooldown == 0
                && !ClientState.rewinding && client.currentScreen == null;
        if (canUse) {
            if (client.options.useKey.isPressed()) {
                drawTicks++;
            } else {
                if (drawTicks >= MIN_DRAW_TICKS) {
                    launch(client, player);
                }
                drawTicks = 0;
            }
        } else {
            drawTicks = 0;
        }
    }

    private static boolean hasAmmo(ClientPlayerEntity player) {
        if (player.getAbilities().creativeMode) return true;
        ItemStack bow = player.getMainHandStack().isOf(Items.BOW) ? player.getMainHandStack() : player.getOffHandStack();
        return !player.getProjectileType(bow).isEmpty();
    }

    // ===================== ПОЛЁТ ГЛАЗА =====================

    private static void launch(MinecraftClient client, ClientPlayerEntity player) {
        charges--;
        if (charges <= 0) {
            cooldown = COOLDOWN_TICKS;
        }

        Vec3d look = player.getRotationVec(1.0f).normalize();
        heading = look;
        pos = player.getEyePos().add(look.multiply(0.6));
        prevPos = pos;
        age = 0;
        traveled = 0.0;
        flying = true;
        debris.clear();

        // Пока глаз летит, ты не двигаешься (мышью рулить можно)
        savedInput = player.input;
        player.input = new Input();

        burst(client, pos, 8);
    }

    private static void flightTick(MinecraftClient client, ClientPlayerEntity player) {
        age++;
        prevPos = pos;

        // Руль: глаз летит туда, куда ты смотришь
        Vec3d look = player.getRotationVec(1.0f).normalize();
        heading = look;
        double step = EdeConfig.eyeSpeed / 20.0;
        Vec3d next = pos.add(look.multiply(step));

        BlockHitResult hit = client.world.raycast(new RaycastContext(
                pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        boolean hitWall = hit.getType() != HitResult.Type.MISS;
        if (hitWall) {
            pos = hit.getPos().subtract(look.multiply(0.15)); // в стену не пролетает
        } else {
            pos = next;
        }
        traveled += step;

        if (age == SHAFT_BREAK_TICK) {
            breakShaft(client);
        }
        if (age % 2 == 0) {
            client.world.addParticle(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
        }

        if (hitWall || age >= EdeConfig.eyeSeconds * 20 || traveled > MAX_RANGE) {
            endFlight(client, player, hitWall);
        }
    }

    private static void endFlight(MinecraftClient client, ClientPlayerEntity player, boolean hitWall) {
        flying = false;
        if (savedInput != null) {
            player.input = savedInput;
            savedInput = null;
        }
        if (hitWall) {
            burst(client, pos, 16);
        }
    }

    /** Древко ломается: обломки падают, дальше летит один глаз. */
    private static void breakShaft(MinecraftClient client) {
        for (int i = 0; i < 3; i++) {
            Debris d = new Debris();
            d.pos = pos.subtract(heading.multiply(0.2 + i * 0.3));
            d.vel = new Vec3d((RNG.nextDouble() - 0.5) * 0.12, 0.03 + RNG.nextDouble() * 0.05,
                    (RNG.nextDouble() - 0.5) * 0.12).subtract(heading.multiply(0.03));
            d.rotY = (float) Math.toDegrees(Math.atan2(heading.x, heading.z)) + (RNG.nextFloat() - 0.5f) * 60f;
            d.rotX = RNG.nextFloat() * 360f;
            debris.add(d);
        }
        burst(client, pos, 14);
    }

    private static void updateDebris() {
        Iterator<Debris> it = debris.iterator();
        while (it.hasNext()) {
            Debris d = it.next();
            d.age++;
            d.vel = d.vel.add(0.0, -0.02, 0.0);
            d.pos = d.pos.add(d.vel);
            d.rotX += 12f;
            if (d.age > 30) it.remove();
        }
    }

    private static void burst(MinecraftClient client, Vec3d at, int count) {
        for (int i = 0; i < count; i++) {
            client.world.addParticle(ParticleTypes.HAPPY_VILLAGER,
                    at.x + (RNG.nextDouble() - 0.5) * 0.6, at.y + (RNG.nextDouble() - 0.5) * 0.6,
                    at.z + (RNG.nextDouble() - 0.5) * 0.6, 0.0, 0.0, 0.0);
        }
    }

    // ===================== КАМЕРА ЗА НАСТОЯЩЕЙ СТРЕЛОЙ =====================

    private static void trackRealArrow(MinecraftClient client, ClientPlayerEntity player, boolean bowInHand) {
        if (follow != null) {
            followAge++;
            boolean gone = follow.isRemoved() || !follow.isAlive();
            boolean stopped = followAge > 5 && follow.getVelocity().lengthSquared() < 0.01;
            if (gone || stopped || followAge > 200 || !bowInHand || flying) {
                follow = null;
            }
        }

        for (Entity e : client.world.getEntities()) {
            if (e instanceof PersistentProjectileEntity arrow && arrow.getOwner() == player
                    && !seen.contains(arrow.getId())) {
                seen.add(arrow.getId());
                if (EdeConfig.realArrowCam && follow == null && !flying && bowInHand && arrow.age <= 5) {
                    follow = arrow;
                    followAge = 0;
                }
            }
        }
        if (seen.size() > 300) seen.clear();
    }

    // ===================== КАМЕРА =====================

    public static CamPose cameraPose(float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return null;

        if (flying) {
            Vec3d eye = prevPos.lerp(pos, tickDelta);
            double t = Math.min(1.0, (age + tickDelta) / CAM_BLEND_TICKS);
            t = t * t * (3.0 - 2.0 * t);
            Vec3d start = player.getCameraPosVec(tickDelta);
            return new CamPose(start.lerp(eye, t), false, 0f, 0f);
        }
        if (follow != null) {
            Vec3d p = follow.getLerpedPos(tickDelta);
            Vec3d v = follow.getVelocity();
            if (v.lengthSquared() < 1.0E-4) {
                return new CamPose(p, false, 0f, 0f);
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
            return new CamPose(p, true, yaw, pitch);
        }
        return null;
    }

    /** Камера уехала от тебя: тогда рисуем и твоего персонажа (как будто смотришь со стороны). */
    public static boolean cameraDetached() {
        return (flying && age >= CAM_BLEND_TICKS) || follow != null;
    }

    // ===================== ЭКРАН =====================

    public static void drawHud(DrawContext ctx, MinecraftClient client, int w, int h) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        // Взгляд глазом стрелы: зелёная обводка по краям
        if (flying) {
            Hud.edgeStrips(ctx, w, h, 0x1FA84A, 0.65f);
            ctx.drawCenteredTextWithShadow(client.textRenderer,
                    Text.literal("Рули мышью. Убери лук, чтобы вернуться"), w / 2, h - 96, 0xFF9DFFB5);
        }

        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        boolean bowInHand = main.isOf(Items.BOW) || off.isOf(Items.BOW);
        if (!bowInHand || hasAmmo(player)) return;

        // Три зелёные стрелы над хотбаром
        int size = 16;
        int gap = 4;
        int total = MAX_CHARGES * size + (MAX_CHARGES - 1) * gap;
        int x0 = w / 2 - total / 2;
        int y = h - 74;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < MAX_CHARGES; i++) {
            RenderSystem.setShaderColor(1f, 1f, 1f, i < charges ? 1f : 0.28f);
            ctx.drawTexture(ICON, x0 + i * (size + gap), y, size, size, 0f, 0f, 64, 64, 64, 64);
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();

        if (cooldown > 0) {
            String text = "Зелёные стрелы: перезарядка " + ((cooldown + 19) / 20) + " с";
            ctx.drawCenteredTextWithShadow(client.textRenderer, Text.literal(text), w / 2, y - 11, 0xFF9DFFB5);
        }
    }

    private EyeArrow() {}
}
