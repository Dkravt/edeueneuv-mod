package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.Hand;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.input.Input;
import net.minecraft.entity.Entity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EntityPose;
import net.minecraft.network.packet.Packet;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Скилл 2: Сандевистан (клиентский, ничего не тратит).
 *
 *  - Нажать C: набор скорости от 5 до максимума (по умолчанию 30 блоков/с). Нажать ещё раз: выключить.
 *  - Немного зажать C: то же самое, но с блинком (сервер видит тебя на старом месте). Кнопку держать не надо:
 *    версия включилась и работает сама. Нажать C ещё раз: выключить, и ты переносишься, куда добежал.
 *  - Эффекты у обеих версий одинаковые: за тобой остаются афтеримиджи, цвета идут по градиенту
 *    зелёный → голубой → синий → фиолетовый → розовый → красный и повторяют твои движения.
 *    Мир чуть зеленеет.
 *  - Имплант-позвоночник на спине.
 */
public final class Sandevistan {

    /** Сколько тиков надо держать кнопку, чтобы включилась версия с блинком (0.5 секунды). */
    private static final int HOLD_TICKS = 10;
    /** Страховка: блинк сам отпускается через 30 секунд (чтобы очередь пакетов не росла бесконечно). */
    private static final int BLINK_MAX_TICKS = 600;
    /** Обычный режим автоматически выключается через 60 секунд. */
    private static final int NORMAL_MAX_TICKS = 1200;
    /** Стартовая скорость разгона, блоков в секунду. */
    public static final double BASE_SPEED = 5.0;
    /** За сколько секунд скорость доходит до максимума. */
    private static final double RAMP_SECONDS = 2.0;
    /** Расстояние между центрами обычных копий: около 0,6 блока свободного места между моделями. */
    private static final double GHOST_SPACING = 1.2;
    /** Blink: интервал появления плавно сокращается с 3 секунд до максимума 1,3 секунды. */
    private static final int BLINK_GHOST_START_INTERVAL = 60;
    private static final int BLINK_GHOST_MIN_INTERVAL = 26;
    private static final int BLINK_GHOST_LIMIT = 140;
    /** Скорость возврата застывших копий к игроку, блоков за тик. */
    private static final double BLINK_GHOST_RETURN_SPEED = 1.5;
    /** Ограничивает число интерполированных копий за один тик при резких скачках позиции. */
    private static final int MAX_GHOSTS_PER_TICK = 12;
    /** Сколько тиков живёт мой афтеримидж. */
    public static final int GHOST_LIFE = 32;
    /** Сколько тиков (секунда) светится обводка вокруг тебя при включении. */
    private static final int OUTLINE_TICKS = 20;
    private static final int TINT_RGB = 0x1FA84A;

    /** Палитра для отдельных призраков пассивного уклонения; шлейф Сандевистана использует градиент рендера. */
    public static final int[][] COLORS = {
            {150, 70, 225},
            {230, 50, 65},
            {245, 215, 60},
            {70, 220, 95},
            {60, 130, 240}
    };
    /** Афтеримидж: где стоял, куда смотрел, в какой позе и каким цветом рисовать. */
    public static final class Ghost {
        public final Vec3d pos;
        public final float yaw;
        public final float swing;
        public final int pose;      // 0 = стоит или бежит, 1 = пригнулся, 2 = горизонтально
        public final float pitch;
        public final float headYaw;
        public final float limbPos;
        public final float limbSpeed;
        public final int entityAge;
        public final Vec3d velocity;
        public final boolean sprinting;
        public final boolean sneaking;
        public final boolean onGround;
        public final float width;
        public final float height;
        public final int color;     // индекс в COLORS, -1 = синий след окружающих
        public final boolean dodgeGhost;
        public int age = 0;

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height, int color) {
            this(pos, yaw, swing, pose, pitch, width, height, color, false, yaw,
                    0f, 0f, 0, Vec3d.ZERO, false);
        }

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height,
              int color, boolean dodgeGhost) {
            this(pos, yaw, swing, pose, pitch, width, height, color, dodgeGhost, yaw,
                    0f, 0f, 0, Vec3d.ZERO, false);
        }

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height,
              int color, boolean dodgeGhost, float headYaw) {
            this(pos, yaw, swing, pose, pitch, width, height, color, dodgeGhost, headYaw,
                    0f, 0f, 0, Vec3d.ZERO, false);
        }

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height,
              int color, boolean dodgeGhost, float headYaw, float limbPos, float limbSpeed,
              int entityAge, Vec3d velocity, boolean sprinting) {
            this(pos, yaw, swing, pose, pitch, width, height, color, dodgeGhost, headYaw,
                    limbPos, limbSpeed, entityAge, velocity, sprinting, false, true);
        }

        Ghost(Vec3d pos, float yaw, float swing, int pose, float pitch, float width, float height,
              int color, boolean dodgeGhost, float headYaw, float limbPos, float limbSpeed,
              int entityAge, Vec3d velocity, boolean sprinting, boolean sneaking, boolean onGround) {
            this.pos = pos;
            this.yaw = yaw;
            this.swing = swing;
            this.pose = pose;
            this.pitch = pitch;
            this.headYaw = headYaw;
            this.limbPos = limbPos;
            this.limbSpeed = limbSpeed;
            this.entityAge = entityAge;
            this.velocity = velocity;
            this.sprinting = sprinting;
            this.sneaking = sneaking;
            this.onGround = onGround;
            this.width = width;
            this.height = height;
            this.color = color;
            this.dodgeGhost = dodgeGhost;
        }
    }

    public static boolean normalActive = false;
    public static boolean blinkActive = false;
    public static final List<Packet<?>> queue = new ArrayList<>();
    public static final ArrayDeque<Ghost> ownGhosts = new ArrayDeque<>();

    private static KeyBinding key;
    private static KeyBinding dashKey;
    private static int dashCharges = 2;
    private static int dashRechargeTicks = 0;
    private static boolean airDashUsed = false;
    private static float heat = 0.0f;
    private static boolean overheated = false;
    private static int overheatLockTicks = 0;
    private static KeyBinding cyberKey;
    private static KeyBinding irritationKey;
    private static int cyberpsychosis = 0;
    private static int cyberKeyCooldown = 0;
    private static int cyberPulseTicks = 0;
    private static boolean phantomActive = false;
    private static boolean phantomVoluntary = false;
    private static boolean phantomFleeing = false;
    private static int phantomTicksRemaining = 0;
    private static int phantomCautiousTicks = 0;
    private static int phantomFeintCooldown = 0;
    private static int phantomOrbitTicks = 0;
    private static int phantomOrbitDirection = 1;
    private static float phantomLastHealth = 20.0f;
    private static Vec3d phantomThreatPos = null;
    private static Entity phantomThreat = null;
    private static Vec3d phantomLastDirection = new Vec3d(0, 0, 1);
    private static Input phantomSavedInput = null;
    private static Input phantomLockedInput = null;
    private static boolean pressLatched = false;
    private static boolean blockUntilRelease = false;
    private static int holdTicks = 0;
    private static int blinkTicks = 0;
    private static int activeTicks = 0;
    private static double speed = 0.0;
    private static Vec3d lastPos = null;
    private static Vec3d lastGhostPos = null;
    private static boolean returningBlinkGhosts = false;
    private static int blinkGhostTimer = 0;
    /** Сколько тиков прошло с включения (для обводки вокруг тебя), -1 = обводки нет. */
    private static int outlineTick = -1;
    private static float tint = 0f;
    private static int colorCounter = 0;
    private static int tickCounter = 0;

    public static void registerKey() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.skill2", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.edeueneuv"));
        dashKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.dash", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_T, "category.edeueneuv"));
        cyberKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.cyber_control", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.edeueneuv"));
        irritationKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.irritation", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.edeueneuv"));
    }

    /** Голубой афтеримидж на месте, откуда отскочил (пассивный уворот). */
    public static void addDodgeGhost(Vec3d at, float yaw) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            ownGhosts.addLast(new Ghost(at, yaw, 0f, 0, 0f, 0.6f, 1.8f, nextColor(), true, yaw));
        } else {
            EntityPose pose = player.getPose();
            int poseKind = pose == EntityPose.FALL_FLYING ? 3
                    : (pose == EntityPose.SWIMMING ? 2 : (pose == EntityPose.CROUCHING ? 1 : 0));
            ownGhosts.addLast(new Ghost(at, yaw, 0f, poseKind, player.getPitch(),
                    0.6f, 1.8f, nextColor(), true, player.headYaw,
                    player.limbAnimator.getPos(), Math.min(1f, player.limbAnimator.getSpeed()),
                    player.age, player.getVelocity(), player.isSprinting(), poseKind == 1, player.isOnGround()));
        }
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
        holdTicks = 0;
        pressLatched = false;
        blockUntilRelease = false;
        lastGhostPos = null;
        returningBlinkGhosts = false;
        blinkGhostTimer = 0;
        blinkTicks = 0;
        activeTicks = 0;
        speed = 0.0;
        lastPos = null;
        outlineTick = -1;
        tint = 0f;
        dashCharges = 2;
        dashRechargeTicks = 0;
        airDashUsed = false;
        heat = 0.0f;
        overheated = false;
        overheatLockTicks = 0;
        cyberpsychosis = 0;
        cyberKeyCooldown = 0;
        cyberPulseTicks = 0;
        stopPhantom(MinecraftClient.getInstance().player);
        phantomActive = false;
        phantomFleeing = false;
        phantomTicksRemaining = 0;
        phantomCautiousTicks = 0;
        phantomThreat = null;
        phantomThreatPos = null;
    }

    // ===================== НАЧАЛО ТИКА: кнопка и скорость =====================

    public static void startTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            reset();
            return;
        }

        if (phantomActive) {
            if (phantomVoluntary && !ClientState.rewinding && client.currentScreen == null) {
                while (cyberKey.wasPressed()) {
                    phantomActive = false;
                    phantomFleeing = false;
                    stopPhantom(player);
                    player.sendMessage(net.minecraft.text.Text.literal("Раздражение остановлено"), true);
                }
            }
            if (phantomActive) tickPhantom(client, player);
            return;
        }

        tickOverheat(client);
        if (cyberKeyCooldown > 0) cyberKeyCooldown--;
        if (cyberPulseTicks > 0) cyberPulseTicks--;
        while (cyberKey.wasPressed()) {
            if (client.currentScreen == null && cyberKeyCooldown == 0 && cyberpsychosis > 0) {
                cyberpsychosis = cyberpsychosis / 2;
                cyberKeyCooldown = 100;
                cyberPulseTicks = 12;
            }
        }
        while (irritationKey.wasPressed()) {
            if (client.currentScreen == null && !ClientState.rewinding && !EyeArrow.flying
                    && !overheated && cyberpsychosis >= 34 && cyberpsychosis < 100) {
                startVoluntaryPhantom(client, player);
                return;
            }
        }
        boolean allowed = client.currentScreen == null && !ClientState.rewinding && !EyeArrow.flying && !overheated;
        boolean pressed = key.isPressed() && allowed;
        while (key.wasPressed()) {
            // нажатия считаем сами (нажать / зажать), поэтому тут просто съедаем
        }

        if (pressed) {
            if (!pressLatched) {
                pressLatched = true;
                holdTicks = 0;
                if (blinkActive) {
                    endBlink(client);
                    blockUntilRelease = true;
                }
            }
            if (!blockUntilRelease) {
                holdTicks++;
                if (holdTicks == HOLD_TICKS) {
                    startBlink(client);
                    blockUntilRelease = true;
                }
            }
        } else {
            if (pressLatched && !blockUntilRelease && holdTicks > 0 && holdTicks < HOLD_TICKS) {
                toggleNormal();
            }
            pressLatched = false;
            blockUntilRelease = false;
            holdTicks = 0;
        }

        if (player.isOnGround()) airDashUsed = false;
        if (dashCharges < 2) {
            if (++dashRechargeTicks >= 30) {
                dashCharges++;
                dashRechargeTicks = 0;
            }
        } else {
            dashRechargeTicks = 0;
        }
        while (dashKey.wasPressed()) {
            if (allowed && active()) performDash(player);
        }

        if (active()) {
            drive(player);
        }
    }

    private static void performDash(ClientPlayerEntity player) {
        if (dashCharges <= 0 || player.isFallFlying() || player.hasVehicle()
                || player.isTouchingWater() || player.isInLava() || player.isSneaking()) return;
        boolean airborne = !player.isOnGround();
        if (airborne && airDashUsed) return;

        float forward = player.input.movementForward;
        float sideways = player.input.movementSideways;
        double yaw = Math.toRadians(player.getYaw());
        double dx = sideways * Math.cos(yaw) - forward * Math.sin(yaw);
        double dz = forward * Math.cos(yaw) + sideways * Math.sin(yaw);
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
        } else {
            dx /= length;
            dz /= length;
        }

        addDodgeGhost(player.getPos(), player.bodyYaw);
        heat = Math.min(100.0f, heat + 7.0f);
        Vec3d current = player.getVelocity();
        player.setVelocity(dx * 1.25, current.y, dz * 1.25);
        dashCharges--;
        if (airborne) airDashUsed = true;
        if (dashCharges < 2 && dashRechargeTicks == 0) dashRechargeTicks = 1;
    }

    private static void toggleNormal() {
        if (overheated) return;
        if (normalActive) {
            normalActive = false;
            activeTicks = 0;
            speed = 0.0;
            EdeSounds.play(MinecraftClient.getInstance(), EdeSounds.OFF);
        } else {
            normalActive = true;
            activeTicks = 0;
            speed = 0.0;
            outlineTick = 0;
            EdeSounds.play(MinecraftClient.getInstance(), EdeSounds.ON);
        }
    }

    private static void startBlink(MinecraftClient client) {
        if (overheated) return;
        normalActive = false;
        blinkActive = true;
        returningBlinkGhosts = false;
        blinkGhostTimer = 0;
        blinkTicks = 0;
        activeTicks = 0;
        queue.clear();
        ownGhosts.clear();
        lastGhostPos = null;
        speed = 0.0;
        outlineTick = 0;
        EdeSounds.play(client, EdeSounds.ON);
    }

    private static void endBlink(MinecraftClient client) {
        blinkActive = false;
        returningBlinkGhosts = !ownGhosts.isEmpty();
        blinkGhostTimer = 0;
        EdeSounds.play(client, EdeSounds.OFF);
        activeTicks = 0;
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

        // Автоматическое завершение: обычный режим — 60 секунд, блинк — 30 секунд.
        if (active()) {
            activeTicks++;
            int duration = blinkActive ? BLINK_MAX_TICKS : NORMAL_MAX_TICKS;
            if (activeTicks >= duration) {
                if (normalActive) EdeSounds.play(client, EdeSounds.OFF);
                normalActive = false;
                if (blinkActive) endBlink(client);
                activeTicks = 0;
                cyberpsychosis = Math.min(100, cyberpsychosis + 34);
                startPhantomIfReady(client, player);
                speed = 0.0;
            }
        }

        // Нагрев: активный режим нагревает имплант, выключенный — охлаждает.
        if (active()) {
            heat = Math.min(100.0f, heat + (blinkActive ? 0.10f : 0.075f));
            if (heat >= 100.0f) {
                if (normalActive) EdeSounds.play(client, EdeSounds.OFF);
                normalActive = false;
                if (blinkActive) endBlink(client);
                overheated = true;
                overheatLockTicks = 200;
                cyberpsychosis = Math.min(100, cyberpsychosis + 34);
                startPhantomIfReady(client, player);
                speed = 0.0;
            }
        } else if (!overheated) {
            heat = Math.max(0.0f, heat - 0.30f);
        }

        // Блинк сам отпускается через 30 секунд
        if (blinkActive) {
            blinkTicks++;
            if (blinkTicks >= BLINK_MAX_TICKS) {
                endBlink(client);
            }
        }

        // После Blink все застывшие копии быстро стягиваются к игроку с любой дистанции.
        if (returningBlinkGhosts) {
            ArrayDeque<Ghost> moving = new ArrayDeque<>();
            for (Ghost g : ownGhosts) {
                Vec3d offset = pos.subtract(g.pos);
                double distance = offset.length();
                if (distance <= BLINK_GHOST_RETURN_SPEED) continue;
                Vec3d next = g.pos.add(offset.multiply(BLINK_GHOST_RETURN_SPEED / distance));
                moving.addLast(new Ghost(next, g.yaw, g.swing, g.pose, g.pitch,
                        g.width, g.height, g.color, g.dodgeGhost, g.headYaw,
                        g.limbPos, g.limbSpeed, g.entityAge, g.velocity, g.sprinting, g.sneaking, g.onGround));
            }
            ownGhosts.clear();
            ownGhosts.addAll(moving);
            if (ownGhosts.isEmpty()) returningBlinkGhosts = false;
        } else {
            // Обычные копии постепенно исчезают; во время Blink они стоят неподвижно.
            Iterator<Ghost> it = ownGhosts.iterator();
            while (it.hasNext()) {
                Ghost g = it.next();
                if (!blinkActive) g.age++;
                if (g.age > GHOST_LIFE) it.remove();
            }
        }
        // Снимок анимации делается в момент создания копии, а не во время её последующего рендера.
        if (!active()) {
            lastGhostPos = null;
            blinkGhostTimer = 0;
        } else if (blinkActive) {
            blinkGhostTimer++;
            if (moved3d > 0.05) {
                double progress = Math.min(1.0, blinkTicks / (double) BLINK_MAX_TICKS);
                int interval = (int) Math.round(BLINK_GHOST_START_INTERVAL
                        - (BLINK_GHOST_START_INTERVAL - BLINK_GHOST_MIN_INTERVAL) * progress);
                if (blinkGhostTimer >= interval) {
                    EntityPose pose = player.getPose();
                    int poseKind = pose == EntityPose.FALL_FLYING ? 3
                            : (pose == EntityPose.SWIMMING ? 2 : (pose == EntityPose.CROUCHING ? 1 : 0));
                    float limbPos = player.limbAnimator.getPos();
                    float limbSpeed = Math.min(1f, player.limbAnimator.getSpeed());
                    float swing = (float) Math.toDegrees(Math.cos(limbPos * 0.6662f) * 1.4f * limbSpeed);
                    ownGhosts.addLast(new Ghost(pos, player.bodyYaw, swing, poseKind, player.getPitch(),
                            0.6f, 1.8f, nextColor(), false, player.headYaw,
                            limbPos, limbSpeed, player.age, player.getVelocity(), player.isSprinting(), poseKind == 1, player.isOnGround()));
                    blinkGhostTimer = 0;
                    while (ownGhosts.size() > BLINK_GHOST_LIMIT) ownGhosts.removeFirst();
                }
            }
        } else if (moved3d > 0.05) {
            if (lastGhostPos == null) lastGhostPos = prev == null ? pos : prev;
            Vec3d segmentStart = lastGhostPos;
            double segmentDistance = segmentStart.distanceTo(pos);
            // Телепорты и большие скачки позиции не превращаем в длинную линию фантомов.
            if (segmentDistance > Math.max(3.0, GHOST_SPACING * 1.5)) {
                lastGhostPos = pos;
            } else if (segmentDistance >= GHOST_SPACING) {
                int samples = Math.min(MAX_GHOSTS_PER_TICK,
                        (int) Math.floor(segmentDistance / GHOST_SPACING));
                EntityPose pose = player.getPose();
                int poseKind = pose == EntityPose.FALL_FLYING ? 3
                        : (pose == EntityPose.SWIMMING ? 2 : (pose == EntityPose.CROUCHING ? 1 : 0));
                float limbPos = player.limbAnimator.getPos();
                float limbSpeed = Math.min(1f, player.limbAnimator.getSpeed());
                float swing = (float) Math.toDegrees(Math.cos(limbPos * 0.6662f) * 1.4f * limbSpeed);
                float yaw = (poseKind == 2 || poseKind == 3) ? player.getYaw()
                        : (moved > 0.01 && prev != null
                        ? (float) Math.toDegrees(Math.atan2(-(pos.x - prev.x), pos.z - prev.z))
                        : player.bodyYaw);

                for (int i = 1; i <= samples; i++) {
                    double distanceAlong = Math.min(segmentDistance, i * GHOST_SPACING);
                    Vec3d samplePos = segmentStart.lerp(pos, distanceAlong / segmentDistance);
                    ownGhosts.addLast(new Ghost(samplePos, yaw, swing, poseKind, player.getPitch(),
                            0.6f, 1.8f, nextColor(), false, player.headYaw,
                            limbPos, limbSpeed, player.age, player.getVelocity(), player.isSprinting(), poseKind == 1, player.isOnGround()));
                }

                double consumedDistance = Math.min(segmentDistance, samples * GHOST_SPACING);
                lastGhostPos = segmentStart.lerp(pos, consumedDistance / segmentDistance);
                int ghostLimit = Math.max(20, EdeConfig.sandTrailGhosts);
                while (ownGhosts.size() > ghostLimit) ownGhosts.removeFirst();
            }
        }

        // Зелёный оттенок мира (одинаковый в обеих версиях) и анимация
        float target = active() ? 1f : 0f;
        tint += (target - tint) * 0.2f;
        if (outlineTick >= 0) {
            outlineTick++;
            if (outlineTick >= OUTLINE_TICKS) outlineTick = -1;
        }
    }

    // ===================== КИБЕРПСИХОЗ: PHANTOM =====================

    private static void startPhantomIfReady(MinecraftClient client, ClientPlayerEntity player) {
        if (cyberpsychosis < 100 || phantomActive) return;
        cyberpsychosis = 0;
        phantomActive = true;
        phantomVoluntary = false;
        phantomFleeing = false;
        phantomTicksRemaining = 1200; // 60 секунд
        phantomCautiousTicks = 0;
        phantomFeintCooldown = 20;
        phantomOrbitTicks = 0;
        phantomOrbitDirection = 1;
        phantomLastHealth = player.getHealth();
        phantomThreat = null;
        phantomThreatPos = null;
        phantomLastDirection = new Vec3d(0, 0, 1);
        phantomSavedInput = player.input;
        phantomLockedInput = new Input();
        player.input = phantomLockedInput;
    }

    private static void startVoluntaryPhantom(MinecraftClient client, ClientPlayerEntity player) {
        if (phantomActive || cyberpsychosis < 34) return;
        int bars = Math.min(2, cyberpsychosis / 34);
        cyberpsychosis = Math.max(0, cyberpsychosis - Math.min(100, bars * 34));
        phantomActive = true;
        phantomVoluntary = true;
        phantomFleeing = false;
        phantomTicksRemaining = bars * 600; // 30 секунд за каждую накопленную шкалу
        phantomCautiousTicks = 0;
        phantomFeintCooldown = 20;
        phantomOrbitTicks = 0;
        phantomOrbitDirection = 1;
        phantomLastHealth = player.getHealth();
        phantomThreat = null;
        phantomThreatPos = null;
        phantomLastDirection = new Vec3d(0, 0, 1);
        phantomSavedInput = player.input;
        phantomLockedInput = new Input();
        player.input = phantomLockedInput;
        player.sendMessage(net.minecraft.text.Text.literal("Раздражение активировано: " + (bars * 30) + " сек."), true);
    }

    private static void stopPhantom(ClientPlayerEntity player) {
        phantomVoluntary = false;
        if (player != null && phantomSavedInput != null && !ClientState.rewinding) {
            player.input = phantomSavedInput;
        }
        phantomSavedInput = null;
        phantomLockedInput = null;
        if (player != null) player.setSprinting(false);
    }

    private static void tickPhantom(MinecraftClient client, ClientPlayerEntity player) {
        if (!phantomActive) return;
        if (phantomTicksRemaining > 0) phantomTicksRemaining--;
        if (phantomFeintCooldown > 0) phantomFeintCooldown--;
        phantomOrbitTicks++;

        // Возврат к нулю имеет приоритет: не вмешиваемся в уже начавшийся возврат.
        if (ClientState.rewinding) {
            // Если таймер истёк во время возврата, ждём его завершения,
            // чтобы не потерять сохранённое управление игрока.
            if (phantomTicksRemaining < 0) phantomTicksRemaining = 0;
            return;
        }

        if (player.input != phantomLockedInput && phantomLockedInput != null) {
            player.input = phantomLockedInput;
        }

        float health = player.getHealth();
        if (phantomLastHealth - health > 3.0f) { // больше 1,5 сердца за один удар
            LivingEntity nearby = findNearestLiving(client, player, 14.0, null);
            phantomThreat = nearby;
            phantomThreatPos = nearby != null ? nearby.getPos() : player.getPos().subtract(phantomLastDirection.multiply(5.0));
            phantomFleeing = true;
            phantomCautiousTicks = 0;
        }
        phantomLastHealth = health;

        Vec3d movement;
        double moveSpeed;
        if (phantomFleeing) {
            Vec3d threatPos = phantomThreat != null && phantomThreat.isAlive()
                    ? phantomThreat.getPos() : phantomThreatPos;
            if (threatPos == null) threatPos = player.getPos().subtract(phantomLastDirection.multiply(5.0));
            Vec3d away = player.getPos().subtract(threatPos).multiply(1, 0, 1);
            double distance = away.length();
            if (distance >= 10.0) {
                phantomFleeing = false;
                phantomCautiousTicks = 70;
                phantomThreatPos = threatPos;
                movement = away.lengthSquared() > 0.001 ? away.normalize() : phantomLastDirection;
                moveSpeed = 0.12;
            } else {
                movement = away.lengthSquared() > 0.001 ? away.normalize() : phantomLastDirection.multiply(-1);
                moveSpeed = 0.38; // резкий рывок в режиме бегства
            }
        } else if (phantomCautiousTicks > 0) {
            phantomCautiousTicks--;
            Vec3d threatPos = phantomThreat != null && phantomThreat.isAlive()
                    ? phantomThreat.getPos() : phantomThreatPos;
            if (threatPos != null && player.getPos().distanceTo(threatPos) < 10.0) {
                movement = player.getPos().subtract(threatPos).multiply(1, 0, 1).normalize();
                moveSpeed = 0.27;
            } else {
                movement = new Vec3d(Math.cos(phantomOrbitTicks * 0.055), 0,
                        Math.sin(phantomOrbitTicks * 0.055));
                moveSpeed = 0.19;
            }
            if (phantomCautiousTicks == 0) {
                phantomThreat = null;
                phantomThreatPos = null;
            }
        } else {
            LivingEntity target = findPhantomTarget(client, player, phantomThreat);
            if (target != null) {
                Vec3d toTarget = target.getPos().subtract(player.getPos()).multiply(1, 0, 1);
                double distance = toTarget.length();
                Vec3d toward = distance > 0.001 ? toTarget.normalize() : phantomLastDirection;
                // Фантом держит дистанцию только вплотную; на средней дистанции
                // продолжает преследовать цель, а не бесконечно кружит вокруг неё.
                if (distance > 2.8) {
                    movement = toward;
                    moveSpeed = distance > 8.0 ? 0.31 : 0.26;
                } else {
                    Vec3d tangent = new Vec3d(-toward.z, 0, toward.x)
                            .multiply(phantomOrbitDirection);
                    movement = toward.multiply(-0.25).add(tangent.multiply(0.85));
                    moveSpeed = 0.20;
                }

                // Только анимация замаха: без атаки, проверки попадания или нанесения урона.
                if (distance < 4.5 && phantomFeintCooldown <= 0) {
                    player.swingHand(Hand.MAIN_HAND);
                    phantomFeintCooldown = 38;
                }
            } else {
                // Если цель временно потеряна, фантом продолжает разведку по прямой,
                // а не наматывает круги на одном месте.
                if (phantomOrbitTicks % 80 == 0) {
                    double turn = (phantomOrbitTicks % 160 == 0 ? 0.55 : -0.35);
                    double cos = Math.cos(turn);
                    double sin = Math.sin(turn);
                    Vec3d d = phantomLastDirection;
                    phantomLastDirection = new Vec3d(d.x * cos - d.z * sin, 0,
                            d.x * sin + d.z * cos).normalize();
                }
                movement = phantomLastDirection;
                moveSpeed = 0.19;
            }
        }

        if (phantomOrbitTicks % 90 == 0) phantomOrbitDirection *= -1;
        movePhantom(client, player, movement, moveSpeed);

        // Небольшие прыжки, чтобы поведение выглядело нервным и непредсказуемым.
        if (player.isOnGround() && phantomOrbitTicks % 34 < 2) {
            Vec3d velocity = player.getVelocity();
            player.setVelocity(velocity.x, 0.40, velocity.z);
        }

        if (phantomTicksRemaining <= 0) {
            phantomActive = false;
            phantomFleeing = false;
            stopPhantom(player);
        }
    }

    private static LivingEntity findPhantomTarget(MinecraftClient client, ClientPlayerEntity player, Entity ignored) {
        // Сначала ищем мобов: они являются основными целями поведения Phantom.
        LivingEntity nearestMob = findNearestLiving(client, player, 32.0, ignored, false);
        if (nearestMob != null) return nearestMob;
        return findNearestLiving(client, player, 24.0, ignored, true);
    }

    private static LivingEntity findNearestLiving(MinecraftClient client, ClientPlayerEntity player,
                                                   double range, Entity ignored) {
        return findNearestLiving(client, player, range, ignored, null);
    }

    private static LivingEntity findNearestLiving(MinecraftClient client, ClientPlayerEntity player,
                                                   double range, Entity ignored, Boolean playersOnly) {
        LivingEntity nearest = null;
        double bestDistance = range * range;
        for (Entity entity : client.world.getOtherEntities(player, player.getBoundingBox().expand(range),
                candidate -> candidate instanceof LivingEntity && candidate.isAlive() && candidate != ignored
                        && (!(candidate instanceof PlayerEntity p) || !p.isSpectator())
                        && (playersOnly == null
                        || (playersOnly && candidate instanceof PlayerEntity)
                        || (!playersOnly && candidate instanceof MobEntity)))) {
            if (!(entity instanceof LivingEntity living)) continue;
            double distance = player.squaredDistanceTo(living);
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = living;
            }
        }
        return nearest;
    }

    private static void movePhantom(MinecraftClient client, ClientPlayerEntity player, Vec3d direction, double moveSpeed) {
        Vec3d desired = direction.multiply(1, 0, 1);
        if (desired.lengthSquared() < 0.001) desired = phantomLastDirection;
        desired = desired.normalize();

        // Проверяем несколько направлений перед собой. Это помогает обходить углы
        // и стены вместо постоянного упора в один блок.
        double[] turns = {0.0, 0.45, -0.45, 0.85, -0.85, 1.25, -1.25, Math.PI};
        Vec3d flat = null;
        double bestScore = -Double.MAX_VALUE;
        for (double turn : turns) {
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            Vec3d candidate = new Vec3d(
                    desired.x * cos - desired.z * sin, 0,
                    desired.x * sin + desired.z * cos).normalize();
            boolean clear = true;
            for (double step : new double[]{0.55, 1.0}) {
                Box futureBox = player.getBoundingBox().offset(candidate.x * step, 0, candidate.z * step);
                if (!client.world.isSpaceEmpty(player, futureBox)) {
                    clear = false;
                    break;
                }
            }
            if (clear) {
                double score = candidate.dotProduct(desired);
                if (score > bestScore) {
                    bestScore = score;
                    flat = candidate;
                }
            }
        }

        if (flat == null) {
            // Если прохода нет, пробуем перепрыгнуть низкое препятствие.
            flat = desired;
            if (player.isOnGround()) {
                Vec3d velocity = player.getVelocity();
                player.setVelocity(velocity.x, 0.38, velocity.z);
            }
        }

        phantomLastDirection = flat;
        Vec3d current = player.getVelocity();
        player.setVelocity(flat.x * moveSpeed, current.y, flat.z * moveSpeed);
        player.setSprinting(true);

        float yaw = (float) Math.toDegrees(Math.atan2(-flat.x, flat.z));
        player.setYaw(yaw);
        player.setBodyYaw(yaw);
        player.setHeadYaw(yaw);
    }

    private static void drawPhantomOverlay(DrawContext ctx, int w, int h) {
        if (!phantomActive) return;
        int pulse = 20 + (int) (Math.sin(tickCounter * 0.31) * 9.0);
        ctx.fill(0, 0, w, h, (Math.max(12, pulse) << 24) | 0xA60018);
        int shift = (tickCounter * 7) % Math.max(1, h);
        ctx.fill(0, shift, w, Math.min(h, shift + 2), 0x55FF2438);
        if (tickCounter % 5 == 0) {
            int y = (tickCounter * 13) % Math.max(1, h);
            int left = (tickCounter * 17) % Math.max(1, w / 2);
            ctx.fill(left, y, Math.min(w, left + w / 3), Math.min(h, y + 3), 0x44FF3344);
        }
    }

    private static void tickOverheat(MinecraftClient client) {
        if (!overheated) return;
        if (overheatLockTicks > 0) overheatLockTicks--;
        heat = Math.max(0.0f, heat - 0.45f);
        if (overheatLockTicks <= 0 && heat <= 35.0f) {
            overheated = false;
        }
    }

    // ===================== ЭКРАН =====================

    public static void drawHud(DrawContext ctx, MinecraftClient client, int w, int h) {
        int panelWidth = 210;
        int panelHeight = 62;
        int x = Math.max(0, Math.min(EdeConfig.sandevistanHudX, Math.max(0, w - panelWidth)));
        // Новая панель располагается снизу слева, не перекрывая хотбар.
        int y = Math.max(8, h - panelHeight - 8);

        int remainingTicks = active()
                ? Math.max(0, (blinkActive ? BLINK_MAX_TICKS : NORMAL_MAX_TICKS) - activeTicks) : 0;
        int duration = blinkActive ? BLINK_MAX_TICKS : NORMAL_MAX_TICKS;
        int timePercent = active() ? Math.max(0, Math.min(100, remainingTicks * 100 / duration)) : 100;
        net.minecraft.text.Text statusText = active()
                ? net.minecraft.text.Text.translatable("hud.edeueneuv.sandevistan_timer", (remainingTicks + 19) / 20)
                : net.minecraft.text.Text.translatable("hud.edeueneuv.sandevistan_ready");
        net.minecraft.text.Text cyberText = net.minecraft.text.Text.translatable(
                "hud.edeueneuv.cyber", Math.min(3, (cyberpsychosis + 33) / 34));

        // Панель без текстуры: только полупрозрачная заливка, тонкая рамка и две шкалы.
        ctx.fill(x, y, x + panelWidth, y + panelHeight, 0x99071112);
        ctx.fill(x, y, x + panelWidth, y + 1, 0xFF42E8B0);
        ctx.fill(x, y + panelHeight - 1, x + panelWidth, y + panelHeight, 0xFF42E8B0);
        ctx.fill(x, y, x + 1, y + panelHeight, 0xFF42E8B0);
        ctx.fill(x + panelWidth - 1, y, x + panelWidth, y + panelHeight, 0xFF42E8B0);

        ctx.drawText(client.textRenderer, statusText, x + 8, y + 6, overheated ? 0xFFFF5555 : 0xFF65FF9A, true);
        int barX = x + 8, barWidth = panelWidth - 16;
        ctx.fill(barX, y + 19, barX + barWidth, y + 29, 0xFF14231D);
        ctx.fill(barX, y + 19, barX + barWidth * timePercent / 100, y + 29, overheated ? 0xFFFF5555 : 0xFF20D66B);
        ctx.fill(barX, y + 19, barX + barWidth, y + 20, 0xFF77FFB0);

        ctx.drawText(client.textRenderer, cyberText, x + 8, y + 34,
                cyberPulseTicks > 0 ? 0xFFFFFFFF : 0xFFFF6677, true);
        ctx.fill(barX, y + 47, barX + barWidth, y + 57, 0xFF251216);
        int cyberPercent = Math.max(0, Math.min(100, cyberpsychosis));
        ctx.fill(barX, y + 47, barX + barWidth * cyberPercent / 100, y + 57, 0xFFB9273E);
        ctx.fill(barX, y + 47, barX + barWidth, y + 48, 0xFFFF7C8B);

        if (cyberPulseTicks > 0) {
            ctx.drawText(client.textRenderer,
                    net.minecraft.text.Text.translatable("hud.edeueneuv.cyber_reduced"),
                    x + panelWidth - client.textRenderer.getWidth(net.minecraft.text.Text.translatable("hud.edeueneuv.cyber_reduced")) - 8,
                    y + 34, 0xFFB8FFD0, true);
        }
        if (tint > 0.02f) {
            int a = (int) (tint * 0.24f * 255f);
            ctx.fill(0, 0, w, h, (a << 24) | TINT_RGB);
        }
        // Мягкое пульсирующее зелёное свечение по краям экрана при активном Сандевистане.
        if (active()) {
            float pulse = 0.16f + 0.08f * (float) Math.sin(tickCounter * 0.22f);
            Hud.edgeStrips(ctx, w, h, 0x24FF83, pulse);
            Hud.chromaticEdge(ctx, w, h, pulse);
        }
        if (outlineTick >= 0) {
            float t = outlineTick / (float) OUTLINE_TICKS;
            Hud.edgeStrips(ctx, w, h, outlineColor(), 1f - t * 0.7f);
        }
        drawPhantomOverlay(ctx, w, h);
    }

    public static boolean shouldOutline(Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        return outlineTick >= 0 && client.player != null && entity == client.player;
    }

    public static int outlineColor() {
        float t = Math.max(0f, Math.min(1f, outlineTick / (float) OUTLINE_TICKS));
        int[] c0 = {70, 220, 255};
        int[] c1 = {25, 60, 200};
        int[] c2 = {70, 235, 100};
        int[] from;
        int[] to;
        float f;
        if (t < 0.45f) {
            from = c0;
            to = c1;
            f = t / 0.45f;
        } else {
            from = c1;
            to = c2;
            f = (t - 0.45f) / 0.55f;
        }
        int r = (int) (from[0] + (to[0] - from[0]) * f);
        int g = (int) (from[1] + (to[1] - from[1]) * f);
        int b = (int) (from[2] + (to[2] - from[2]) * f);
        return (r << 16) | (g << 8) | b;
    }

    private Sandevistan() {}
}
