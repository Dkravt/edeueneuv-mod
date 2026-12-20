package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Клиентская запись Moody Blues. Сохраняет только то, что клиент реально получил:
 * движение/позу цели и изменения блоков в небольшой области вокруг неё.
 */
public final class MoodyBlues {
    private static KeyBinding recordKey, pauseKey, reverseKey, forwardKey;
    private static Entity target;
    private static String targetName = "";
    private static boolean recording, playing, paused, montageMode = true;
    private static int recordTicks;
    private static double playbackIndex;
    private static int playbackDirection = 1;
    private static int playbackSpeed = 1;
    private static int scanPulseTicks;
    private static final List<Sample> SAMPLES = new ArrayList<>();
    private static final List<BlockEvent> BLOCK_EVENTS = new ArrayList<>();
    private static final Map<BlockPos, BlockState> LAST_BLOCKS = new HashMap<>();

    public record Sample(int tick, Vec3d pos, Vec3d velocity, float yaw, float pitch,
                         float bodyYaw, float health, EntityPose pose,
                         boolean sprinting, boolean sneaking, boolean onGround) {}
    public record BlockEvent(int tick, BlockPos pos, String name) {}

    public static void registerKeys() {
        recordKey = register("key.edeueneuv.moody_record", GLFW.GLFW_KEY_N);
        pauseKey = register("key.edeueneuv.moody_pause", GLFW.GLFW_KEY_SPACE);
        reverseKey = register("key.edeueneuv.moody_reverse", GLFW.GLFW_KEY_A);
        forwardKey = register("key.edeueneuv.moody_forward", GLFW.GLFW_KEY_D);
    }

    private static KeyBinding register(String translation, int key) {
        return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding(translation, InputUtil.Type.KEYSYM, key, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        while (recordKey != null && recordKey.wasPressed()) {
            if (isShiftDown(client)) toggleMontage(client);
            else if (recording) stopRecording(client, false);
            else startRecording(client);
        }
        while (pauseKey != null && pauseKey.wasPressed()) {
            if (playing) paused = !paused;
        }
        while (reverseKey != null && reverseKey.wasPressed()) {
            if (playing) { playbackDirection = -1; playbackSpeed = 1; paused = false; }
        }
        while (forwardKey != null && forwardKey.wasPressed()) {
            if (playing) { playbackDirection = 1; playbackSpeed = 2; paused = false; }
        }

        if (recording) {
            if (target == null || client.world.getEntityById(target.getId()) != target
                    || !target.isAlive()) {
                stopRecording(client, true);
            } else {
                capture(client);
            }
        } else if (playing && montageMode && !paused) {
            playbackIndex += playbackDirection * playbackSpeed;
            if (playbackIndex >= SAMPLES.size() - 1) {
                playbackIndex = Math.max(0, SAMPLES.size() - 1);
                playing = false;
                paused = true;
            } else if (playbackIndex <= 0) {
                playbackIndex = 0;
                playing = false;
                paused = true;
            }
        }

        if (recording && scanPulseTicks > 0) scanPulseTicks--;
    }

    private static boolean isShiftDown(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        return InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private static void startRecording(MinecraftClient client) {
        Entity selected = client.targetedEntity;
        if (selected == null || selected == client.player || !selected.isAlive()) {
            client.player.sendMessage(Text.literal("Moody Blues: наведи прицел на игрока или моба"), true);
            return;
        }
        target = selected;
        targetName = selected.getName().getString();
        SAMPLES.clear();
        BLOCK_EVENTS.clear();
        LAST_BLOCKS.clear();
        recordTicks = 0;
        playbackIndex = 0;
        playbackDirection = 1;
        playbackSpeed = 1;
        recording = true;
        playing = false;
        paused = false;
        montageMode = true;
        scanPulseTicks = 0;
        client.player.sendMessage(Text.literal("Moody Blues: запись — " + targetName), true);
    }

    private static void stopRecording(MinecraftClient client, boolean targetLost) {
        recording = false;
        target = null;
        playbackIndex = 0;
        playbackDirection = 1;
        playbackSpeed = 1;
        paused = false;
        playing = !SAMPLES.isEmpty() && montageMode;
        if (client.player != null) {
            if (targetLost) {
                client.player.sendMessage(Text.literal("Запись не может быть тут прочтена — цель вышла из области наблюдения"), true);
            } else {
                client.player.sendMessage(Text.literal("Moody Blues: запись остановлена · " + SAMPLES.size() + " кадров"), true);
            }
        }
    }

    private static void toggleMontage(MinecraftClient client) {
        montageMode = !montageMode;
        if (recording) {
            client.player.sendMessage(Text.literal(montageMode
                    ? "Moody Blues: режим монтажа включён" : "Moody Blues: режим монтажа выключен"), true);
            return;
        }
        if (montageMode && !SAMPLES.isEmpty()) {
            playing = true;
            paused = false;
        } else {
            playing = false; // текущий кадр остаётся замороженным
        }
        client.player.sendMessage(Text.literal(montageMode
                ? "Moody Blues: воспроизведение" : "Moody Blues: фантом заморожен"), true);
    }

    private static void capture(MinecraftClient client) {
        Entity e = target;
        LivingEntity living = e instanceof LivingEntity l ? l : null;
        float health = living == null ? 0f : living.getHealth();
        EntityPose pose = living == null ? EntityPose.STANDING : living.getPose();
        SAMPLES.add(new Sample(recordTicks, e.getPos(), e.getVelocity(), e.getYaw(), e.getPitch(),
                e.getBodyYaw(), health, pose, e.isSprinting(), e.isSneaking(), e.isOnGround()));
        recordTicks++;
        if (SAMPLES.size() > 12000) {
            SAMPLES.remove(0);
            for (int i = 0; i < BLOCK_EVENTS.size(); i++) {
                BlockEvent ev = BLOCK_EVENTS.get(i);
                BLOCK_EVENTS.set(i, new BlockEvent(Math.max(0, ev.tick() - 1), ev.pos(), ev.name()));
            }
        }
        if (recordTicks % 10 == 0) scanNearbyBlocks(client, e);
        if (recordTicks % 200 == 0) {
            scanPulseTicks = 20;
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI * 2.0 / 24.0;
                double x = e.getX() + Math.cos(a) * 5.0;
                double z = e.getZ() + Math.sin(a) * 5.0;
                client.world.addParticle(ParticleTypes.ENCHANT, x, e.getY() + 0.9, z, 0, 0.04, 0);
            }
        }
    }

    private static void scanNearbyBlocks(MinecraftClient client, Entity e) {
        int cx = BlockPos.ofFloored(e.getPos()).getX();
        int cy = BlockPos.ofFloored(e.getPos()).getY();
        int cz = BlockPos.ofFloored(e.getPos()).getZ();
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int y = cy - 2; y <= cy + 3; y++) {
                for (int z = cz - 4; z <= cz + 4; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = client.world.getBlockState(pos);
                    BlockState previous = LAST_BLOCKS.put(pos, state);
                    if (previous != null && !previous.equals(state) && BLOCK_EVENTS.size() < 4096) {
                        BLOCK_EVENTS.add(new BlockEvent(recordTicks, pos.toImmutable(),
                                state.getBlock().getName().getString()));
                    }
                }
            }
        }
    }

    public static Sample currentSample() {
        if (SAMPLES.isEmpty()) return null;
        int index = Math.max(0, Math.min(SAMPLES.size() - 1, (int) Math.round(playbackIndex)));
        return SAMPLES.get(index);
    }

    public static Entity recordingTarget() { return recording ? target : null; }
    public static boolean isRecording() { return recording; }
    public static boolean hasReplay() { return !SAMPLES.isEmpty() && !recording; }
    public static boolean isPlaying() { return playing; }
    public static int tickForRenderer() { return (int) playbackIndex; }

    public static List<BlockEvent> visibleBlockEvents() {
        List<BlockEvent> visible = new ArrayList<>();
        int tick = (int) Math.round(playbackIndex);
        for (BlockEvent event : BLOCK_EVENTS) {
            if (Math.abs(event.tick() - tick) <= 8) visible.add(event);
            if (visible.size() >= 24) break;
        }
        return visible;
    }

    public static void drawHud(DrawContext ctx, MinecraftClient client, int width, int height) {
        if (!recording && !hasReplay()) return;
        int panelW = 206, panelH = 34;
        int maxX = Math.max(0, width - panelW), maxY = Math.max(0, height - panelH);
        int x = maxX * EdeConfig.moodyHudX / 1000;
        int y = maxY * EdeConfig.moodyHudY / 1000;
        ctx.fill(x, y, x + panelW, y + panelH, 0xB51A0710);
        ctx.fill(x, y, x + panelW, y + 2, 0xFFE33B56);
        String status = recording ? "ЗАПИСЬ · " + targetName
                : (playing ? (paused ? "ПАУЗА · " : "ПОВТОР · ") : "ФАНТОМ · ") + targetName;
        ctx.drawText(client.textRenderer, Text.literal(status), x + 7, y + 6,
                recording ? 0xFFFF7185 : 0xFFD0D0D0, true);
        if (!recording && !BLOCK_EVENTS.isEmpty()) {
            BlockEvent nearest = null;
            int best = Integer.MAX_VALUE;
            for (BlockEvent event : visibleBlockEvents()) {
                int d = Math.abs(event.tick() - (int) playbackIndex);
                if (d < best) { best = d; nearest = event; }
            }
            if (nearest != null) ctx.drawText(client.textRenderer,
                    Text.literal("Блок: " + nearest.name()), x + 7, y + 19, 0xFFFFB6C0, true);
        } else if (recording) {
            ctx.drawText(client.textRenderer, Text.literal("N — стоп · Shift+N — монтаж"),
                    x + 7, y + 19, 0xFFBFA3A8, true);
        }
    }

    public static void reset() {
        target = null;
        targetName = "";
        recording = playing = paused = false;
        montageMode = true;
        recordTicks = 0;
        playbackIndex = 0;
        playbackDirection = 1;
        playbackSpeed = 1;
        scanPulseTicks = 0;
        SAMPLES.clear();
        BLOCK_EVENTS.clear();
        LAST_BLOCKS.clear();
    }

    private MoodyBlues() {}
}
