package com.dksmp.edeueneuv;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Скилл 2: Сандевистан (клиентский, ничего не тратит).
 *
 *  - Нажать C: набор скорости от 5 до максимума (по умолчанию 30 блоков/с). Нажать ещё раз: выключить.
 *  - Немного зажать C: то же самое, но с блинком (сервер видит тебя на старом месте). Кнопку держать не надо:
 *    версия включилась и работает сама. Нажать C ещё раз: выключить, и ты переносишься, куда добежал.
 *  - Эффекты у обеих версий одинаковые: за тобой остаются афтеримиджи, цвета идут по кругу
 *    (фиолетовый, красный, жёлтый, зелёный, синий) и повторяют твои движения (стоя, пригнувшись, вплавь).
 *    У всех остальных вокруг остаются синие следы. Мир чуть зеленеет.
 *  - Имплант-позвоночник на спине.
 */
public final class Sandevistan {

    /** Сколько тиков надо держать кнопку, чтобы включилась версия с блинком (0.5 секунды). */
    private static final int HOLD_TICKS = 10;
    /** Страховка: блинк сам отпускается только через 45 секунд (чтобы очередь пакетов не росла бесконечно). */
    private static final int BLINK_MAX_TICKS = 900;
    /** Стартовая скорость разгона, блоков в секунду. */
    public static final double BASE_SPEED = 5.0;
    /** За сколько секунд скорость доходит до максимума. */
    private static final double RAMP_SECONDS = 2.0;
    /** Через сколько блоков пути появляется новый афтеримидж (чтобы они шли цепочкой, а не кучей). */
    private static final double GHOST_SPACING = 0.9;
    /** Сколько тиков живёт мой афтеримидж. */
    public static final int GHOST_LIFE = 24;
    /** Сколько тиков живут синие следы окружающих. */
    public static final int OTHER_LIFE = 16;
    /** Длина анимации (затемнение и рентген позвоночника) в тиках. */
    private static final int ANIM_TICKS = 38;
    private static final int TINT_RGB = 0x1FA84A;

    /** Круг цветов моих афтеримиджей: фиолетовый, красный, жёлтый, зелёный, синий. */
    public static final int[][] COLORS = {
            {150, 70, 225},
            {230, 50, 65},
            {245, 215, 60},
            {70, 220, 95},
            {60, 130, 240}
    };
    /** Цвет следов окружающих: синий. */
    public static final int[] OTHER_COLOR = {60, 150, 255};

    private static final Identifier SPINE_B = Identifier.of("edeueneuv", "textures/spine_b.png");

    /** Афтеримидж: где стоял, куда смотрел, в какой позе и каким цветом рисовать. */
    public static final class Ghost {
        public final Vec3d pos;
        public final float yaw;
        public final float swing;   // размах рук и ног в градусах (как у настоящей модели)
        public final int pose;      // 0 = стоит или бежит, 1 = пригнулся, 2 = горизонтально (плывёт, ползёт, элитры)
        public final float pitch;
        public final float width;
        public final float height;
        public final int color;     // индекс в COLORS, -1 = синий след окружающих
        public int age = 0;

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height, int color) {
            this.pos = pos;
            this.yaw = yaw;
            this.swing = swing;
            this.pose = pose;
            this.pitch = pitch;
            this.width = width;
            this.height = height;
            this.color = color;
        }
    }

    public static boolean normalActive = false;
    public static boolean blinkActive = false;
    public static final List<Packet<?>> queue = new ArrayList<>();
    public static final ArrayDeque<Ghost> ownGhosts = new ArrayDeque<>();
    public static final Map<Integer, ArrayDeque<Ghost>> otherTrails = new HashMap<>();

    private static KeyBinding key;
    private static boolean pressLatched = false;
    private static boolean blockUntilRelease = false;
    private static int holdTicks = 0;
    private static int blinkTicks = 0;
    private static double speed = 0.0;
    private static Vec3d lastPos = null;
    private static Vec3d lastGhostPos = null;
    private static int animTick = -1;
    private static float tint = 0f;
    private static int colorCounter = 0;
    private static int tickCounter = 0;

    public static void registerKey() {
        // C: Сандевистан (нажать = скорость, немного зажать = версия с блинком). Меняется в настройках управления.
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.skill2", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.edeueneuv"));
    }

    /** Голубой афтеримидж на месте, откуда отскочил (пассивный уворот). */
    public static void addDodgeGhost(Vec3d at, float yaw) {
        ownGhosts.addLast(new Ghost(at, yaw, 0f, 0, 0f, 0.6f, 1.8f, nextColor()));
        while (ownGhosts.size() > Math.max(4, EdeConfig.sandGhosts)) ownGhosts.removeFirst();
    }

    private static int nextColor() {
        return (colorCounter++) % COLORS.length;
    }

    public static boolean active() {
        return normalActive || blinkActive;
    }

    public static void reset() {
        normalActive = false;
        blinkActive = false;
        queue.clear();
        ownGhosts.clear();
        otherTrails.clear();
        holdTicks = 0;
        pressLatched = false;
        blockUntilRelease = false;
        lastGhostPos = null;
        blinkTicks = 0;
        speed = 0.0;
        lastPos = null;
        animTick = -1;
        tint = 0f;
    }

    // ===================== НАЧАЛО ТИКА: кнопка и скорость =====================

    public static void startTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            reset();
            return;
        }

        boolean allowed = client.currentScreen == null && !ClientState.rewinding && !EyeArrow.flying;
        boolean pressed = key.isPressed() && allowed;
        while (key.wasPressed()) {
            // нажатия считаем сами (нажать / зажать), поэтому тут просто съедаем
        }

        if (pressed) {
            if (!pressLatched) {
                pressLatched = true;
                holdTicks = 0;
                if (blinkActive) {
                    // Блинк включён: любое нажатие выключает его
                    endBlink(client);
                    blockUntilRelease = true;
                }
            }
            if (!blockUntilRelease) {
                holdTicks++;
                if (holdTicks == HOLD_TICKS) {
                    // Немного зажал: версия с блинком включилась и держится сама, кнопку держать не надо
                    startBlink(client);
                    blockUntilRelease = true;
                }
            }
        } else {
            if (pressLatched && !blockUntilRelease && holdTicks > 0 && holdTicks < HOLD_TICKS) {
                toggleNormal(); // короткое нажатие: обычная версия вкл/выкл
            }
            pressLatched = false;
            blockUntilRelease = false;
            holdTicks = 0;
        }

        if (active()) {
            drive(player);
        }
    }

    private static void toggleNormal() {
        if (normalActive) {
            normalActive = false;
            speed = 0.0;
        } else {
            normalActive = true;
            speed = 0.0;
            animTick = 0;
        }
    }

    private static void startBlink(MinecraftClient client) {
        normalActive = false;
        blinkActive = true;
        blinkTicks = 0;
        queue.clear();
        speed = 0.0;
        animTick = 0;
    }

    private static void endBlink(MinecraftClient client) {
        // Сначала выключаем блинк, потом по порядку отправляем всё накопленное движение
        blinkActive = false;
        speed = 0.0;
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler != null) {
            for (Packet<?> packet : queue) {
                handler.sendPacket(packet);
            }
        }
        queue.clear();
    }

    private static boolean cannotDrive(ClientPlayerEntity player) {
        return player.isFallFlying() || player.hasVehicle() || player.isSneaking()
                || player.isTouchingWater() || player.isInLava();
    }

    /** Разгон от 5 до максимума, пока ведёшь персонажа; отпустил кнопки, скорость быстро падает. */
    private static void drive(ClientPlayerEntity player) {
        if (cannotDrive(player)) {
            speed = 0.0;
            return;
        }
        float forward = player.input.movementForward;
        float sideways = player.input.movementSideways;
        boolean moving = Math.abs(forward) > 0.01f || Math.abs(sideways) > 0.01f;

        double max = EdeConfig.sandMaxSpeed;
        double accel = Math.max(0.0, max - BASE_SPEED) / (RAMP_SECONDS * 20.0);
        if (moving) {
            speed = Math.min(max, Math.max(speed, BASE_SPEED) + accel);
        } else {
            speed = Math.max(0.0, speed - accel * 3.0);
        }

        if (moving && speed > BASE_SPEED * 1.1) {
            double yaw = Math.toRadians(player.getYaw());
            double dx = sideways * Math.cos(yaw) - forward * Math.sin(yaw);
            double dz = forward * Math.cos(yaw) + sideways * Math.sin(yaw);
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len > 1.0E-4) {
                dx /= len;
                dz /= len;
                double perTick = speed / 20.0;
                Vec3d vel = player.getVelocity();
                player.setVelocity(dx * perTick, vel.y, dz * perTick);
            }
        }
    }

    // ===================== КОНЕЦ ТИКА: афтеримиджи и анимация =====================

    public static void endTick(MinecraftClient client, ClientPlayerEntity player) {
        tickCounter++;

        Vec3d pos = player.getPos();
        Vec3d prev = lastPos;
        double moved3d = prev == null ? 0.0 : pos.distanceTo(prev);
        double moved = prev == null ? 0.0 : Math.hypot(pos.x - prev.x, pos.z - prev.z);
        lastPos = pos;

        // Блинк сам отпускается только через 45 секунд
        if (blinkActive) {
            blinkTicks++;
            if (blinkTicks >= BLINK_MAX_TICKS) {
                endBlink(client);
            }
        }

        // Состарим старые афтеримиджи
        Iterator<Ghost> it = ownGhosts.iterator();
        while (it.hasNext()) {
            Ghost g = it.next();
            g.age++;
            if (g.age > GHOST_LIFE) it.remove();
        }
        Iterator<Map.Entry<Integer, ArrayDeque<Ghost>>> eit = otherTrails.entrySet().iterator();
        while (eit.hasNext()) {
            ArrayDeque<Ghost> trail = eit.next().getValue();
            trail.removeIf(g -> ++g.age > OTHER_LIFE);
            if (trail.isEmpty()) eit.remove();
        }

        // Мои афтеримиджи: цепочкой, через каждые 0.9 блока пути, цвета по кругу, поза и шаг как у меня
        if (!active()) {
            lastGhostPos = null;
        } else if (moved3d > 0.05) {
            if (lastGhostPos == null || pos.distanceTo(lastGhostPos) >= GHOST_SPACING) {
                EntityPose pose = player.getPose();
                int poseKind = (pose == EntityPose.SWIMMING || pose == EntityPose.FALL_FLYING) ? 2
                        : (pose == EntityPose.CROUCHING ? 1 : 0);
                float limbPos = player.limbAnimator.getPos();
                float limbSpeed = Math.min(1f, player.limbAnimator.getSpeed());
                float swing = (float) Math.toDegrees(Math.cos(limbPos * 0.6662f) * 1.4f * limbSpeed);

                float yaw;
                if (poseKind == 2) {
                    yaw = player.getYaw();
                } else if (moved > 0.01 && prev != null) {
                    yaw = (float) Math.toDegrees(Math.atan2(-(pos.x - prev.x), pos.z - prev.z));
                } else {
                    yaw = player.bodyYaw;
                }

                ownGhosts.addLast(new Ghost(pos, yaw, swing, poseKind, player.getPitch(),
                        0.6f, 1.8f, nextColor()));
                while (ownGhosts.size() > Math.max(4, EdeConfig.sandGhosts)) ownGhosts.removeFirst();
                lastGhostPos = pos;
            }
        }

        // У всех остальных вокруг остаются синие следы (в обеих версиях)
        if (active() && tickCounter % 2 == 0) {
            recordOthers(client, player);
        }

        // Зелёный оттенок мира (одинаковый в обеих версиях) и анимация
        float target = active() ? 1f : 0f;
        tint += (target - tint) * 0.2f;
        if (animTick >= 0) {
            animTick++;
            if (animTick >= ANIM_TICKS) animTick = -1;
        }
    }

    private static void recordOthers(MinecraftClient client, ClientPlayerEntity player) {
        int recorded = 0;
        for (Entity e : client.world.getEntities()) {
            if (e == player || !(e instanceof LivingEntity living) || e instanceof ArmorStandEntity) continue;
            if (living.squaredDistanceTo(player) > 40.0 * 40.0) continue;
            if (recorded >= 12) break;

            ArrayDeque<Ghost> trail = otherTrails.computeIfAbsent(e.getId(), k -> new ArrayDeque<>());
            Ghost last = trail.peekLast();
            Vec3d p = living.getPos();
            if (last != null && last.pos.squaredDistanceTo(p) < 0.64) continue; // стоит или идёт медленно: след не нужен
            float swing = (float) Math.sin((trail.size() * 2f + tickCounter) * 0.9f) * 38f;
            trail.addLast(new Ghost(p, living.bodyYaw, swing, 0, 0f, living.getWidth(), living.getHeight(), -1));
            while (trail.size() > 5) trail.removeFirst();
            recorded++;
        }
    }

    // ===================== ЭКРАН =====================

    public static void drawHud(DrawContext ctx, MinecraftClient client, int w, int h) {
        // Зелёный мир
        if (tint > 0.02f) {
            int a = (int) (tint * 0.24f * 255f);
            ctx.fill(0, 0, w, h, (a << 24) | TINT_RGB);
        }

        if (animTick >= 0) {
            drawAnimation(ctx, w, h);
        }
    }

    /** При включении: затемнение и светящийся рентген позвоночника. */
    private static void drawAnimation(DrawContext ctx, int w, int h) {
        int t = animTick;
        float blackA;
        float bA;
        if (t < 8) {
            blackA = 0.82f * (t / 8f);
            bA = 0f;
        } else if (t < 30) {
            blackA = 0.82f;
            bA = Math.min(1f, (t - 8) / 4f);
        } else {
            float f = (t - 30) / 8f;
            blackA = 0.82f * (1f - f);
            bA = 1f - f;
        }

        if (blackA > 0f) {
            ctx.fill(0, 0, w, h, ((int) (blackA * 255f) << 24));
        }
        if (bA > 0f) {
            int ih = (int) (h * 0.85f);
            int iw = (int) (ih * 320f / 370f);
            int x = (w - iw) / 2;
            int y = (h - ih) / 2;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1f, 1f, 1f, bA);
            ctx.drawTexture(SPINE_B, x, y, iw, ih, 0f, 0f, 320, 370, 320, 370);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }

    private Sandevistan() {}
}
