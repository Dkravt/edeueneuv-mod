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
 *  - Нажать C: набор скорости от 5 до максимума (по умолчанию 30 блоков/с), за тобой остаются красно-фиолетовые
 *    афтеримиджи. Нажать ещё раз: выключить.
 *  - Зажать C: версия с блинком. Сервер видит тебя на месте, пока держишь кнопку; мир зеленеет, за тобой и за
 *    всеми вокруг остаются голубые афтеримиджи. Отпустил: переносишься, куда добежал.
 *  - При включении: имплант на спине (1 секунда как на первой картинке, затемнение, рентген позвоночника).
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
    /** Сколько тиков живут афтеримиджи окружающих. */
    private static final int OTHER_LIFE = 16;
    /** Длина анимации импланта в тиках. */
    private static final int ANIM_TICKS = 58;

    /** Цвета афтеримиджей: красно-фиолетовый (обычное нажатие) и голубой (блинк). */
    public static final int[] COLOR_NORMAL = {175, 45, 95};
    public static final int[] COLOR_BLINK = {70, 205, 225};
    private static final int TINT_RGB = 0x1FA84A;

    private static final Identifier SPINE_A = Identifier.of("edeueneuv", "textures/spine_a.png");
    private static final Identifier SPINE_B = Identifier.of("edeueneuv", "textures/spine_b.png");

    /** Афтеримидж: где стоял, куда смотрел, размеры и каким цветом рисовать. */
    public static final class Ghost {
        public final Vec3d pos;
        public final float yaw;
        public final float phase;
        public final float width;
        public final float height;
        public final boolean blink;
        public int age = 0;

        Ghost(Vec3d pos, float yaw, float phase, float width, float height, boolean blink) {
            this.pos = pos;
            this.yaw = yaw;
            this.phase = phase;
            this.width = width;
            this.height = height;
            this.blink = blink;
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
    private static Vec3d lastGhostPos = null;
    private static int holdTicks = 0;
    private static int blinkTicks = 0;
    private static double speed = 0.0;
    private static double measured = 0.0;
    private static Vec3d lastPos = null;
    private static int animTick = -1;
    private static float tint = 0f;
    private static int phaseCounter = 0;
    private static int tickCounter = 0;

    public static void registerKey() {
        // C: Сандевистан (нажать = скорость, зажать = версия с блинком). Меняется в настройках управления.
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.skill2", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.edeueneuv"));
    }

    /** Голубой афтеримидж на месте, откуда отскочил (пассивный уворот). */
    public static void addDodgeGhost(Vec3d at, float yaw) {
        phaseCounter += 2;
        ownGhosts.addLast(new Ghost(at, yaw, phaseCounter, 0.6f, 1.8f, true));
        while (ownGhosts.size() > Math.max(4, EdeConfig.sandGhosts)) ownGhosts.removeFirst();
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
        measured = 0.0;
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
                toggleNormal(client); // короткое нажатие: обычная версия вкл/выкл
            }
            pressLatched = false;
            blockUntilRelease = false;
            holdTicks = 0;
        }

        if (active()) {
            drive(player);
        }
    }

    private static void toggleNormal(MinecraftClient client) {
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
        measured = measured * 0.6 + moved * 20.0 * 0.4;

        // Блинк сам отпускается через 6 секунд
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

        // Мои афтеримиджи: цепочкой, через каждые 0.9 блока пути, лицом по ходу бега, поза шага чередуется
        if (!active()) {
            lastGhostPos = null;
        } else if (moved3d > 0.05) {
            if (lastGhostPos == null || pos.distanceTo(lastGhostPos) >= GHOST_SPACING) {
                float runYaw = moved > 0.01 && prev != null
                        ? (float) Math.toDegrees(Math.atan2(-(pos.x - prev.x), pos.z - prev.z))
                        : player.bodyYaw;
                phaseCounter += 2;
                ownGhosts.addLast(new Ghost(pos, runYaw, phaseCounter, 0.6f, 1.8f, blinkActive));
                while (ownGhosts.size() > Math.max(4, EdeConfig.sandGhosts)) ownGhosts.removeFirst();
                lastGhostPos = pos;
            }
        }

        // Версия с блинком: афтеримиджи и у всех окружающих
        if (blinkActive && tickCounter % 2 == 0) {
            recordOthers(client, player);
        }

        // Зелёный оттенок мира и анимация импланта
        float target = blinkActive ? 1f : (normalActive ? 0.5f : 0f);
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
            trail.addLast(new Ghost(p, living.bodyYaw, trail.size() * 2f + tickCounter, living.getWidth(),
                    living.getHeight(), true));
            while (trail.size() > 5) trail.removeFirst();
            recorded++;
        }
    }

    // ===================== ЭКРАН =====================

    public static void drawHud(DrawContext ctx, MinecraftClient client, int w, int h) {
        // Зелёный мир (сильнее в версии с блинком)
        if (tint > 0.02f) {
            int a = (int) (tint * 0.28f * 255f);
            ctx.fill(0, 0, w, h, (a << 24) | TINT_RGB);
        }

        if (animTick >= 0) {
            drawAnimation(ctx, w, h);
        }
    }

    /** Имплант на спине: 1 секунда как на первой картинке, затемнение, потом светящийся рентген позвоночника. */
    private static void drawAnimation(DrawContext ctx, int w, int h) {
        int t = animTick;
        float blackA = 0f;
        float aA = 0f;
        float bA = 0f;
        if (t < 20) {
            aA = Math.min(1f, t / 5f) * 0.92f;
        } else if (t < 28) {
            float f = (t - 20) / 8f;
            aA = 0.92f * (1f - f);
            blackA = 0.82f * f;
        } else if (t < 50) {
            blackA = 0.82f;
            bA = Math.min(1f, (t - 28) / 4f);
        } else {
            float f = (t - 50) / 8f;
            blackA = 0.82f * (1f - f);
            bA = 1f - f;
        }

        if (blackA > 0f) {
            ctx.fill(0, 0, w, h, ((int) (blackA * 255f) << 24));
        }

        int ih = (int) (h * 0.85f);
        int iw = (int) (ih * 320f / 370f);
        int x = (w - iw) / 2;
        int y = (h - ih) / 2;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (aA > 0f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, aA);
            ctx.drawTexture(SPINE_A, x, y, iw, ih, 0f, 0f, 320, 370, 320, 370);
        }
        if (bA > 0f) {
            RenderSystem.setShaderColor(1f, 1f, 1f, bA);
            ctx.drawTexture(SPINE_B, x, y, iw, ih, 0f, 0f, 320, 370, 320, 370);
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    private Sandevistan() {}
}
