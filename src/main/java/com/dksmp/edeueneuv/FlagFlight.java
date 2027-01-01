package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** D4C two-press Blink: flag cover, eye snap, then a normal client movement update. */
public final class FlagFlight {
    private static final int DEPLOY_TICKS = 12;
    private static final int EYE_TICKS = 10;
    private static final int FLAG_LIFE_TICKS = 60;
    private static final double BLINK_DISTANCE = 8.0;

    private static KeyBinding key;
    private static int phase; // 0 idle, 1 flag lowering, 2 eye animation, 3 waiting for second T
    private static int ticks;
    private static int droppedFlagTicks;
    private static Vec3d droppedFlagPos = Vec3d.ZERO;
    private static float droppedFlagYaw;
    private static Vec3d origin = Vec3d.ZERO;
    private static boolean hiddenPlayer;
    private static boolean oldInvisible;

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.d4c_blink",
                        InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_T, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            reset(client);
            return;
        }
        if (EdeConfig.selectedBuild != 0) {
            while (key != null && key.wasPressed()) { /* consume outside D4C */ }
            if (phase != 0) cancel(player);
            return;
        }

        while (key != null && key.wasPressed()) {
            if (phase == 0) begin(player);
            else if (phase == 3) finishBlink(client, player);
        }

        if (droppedFlagTicks > 0) {
            droppedFlagTicks--;
            if (droppedFlagTicks == 0) {
                for (int i = 0; i < 18; i++) {
                    double ox = (client.world.random.nextDouble() - 0.5) * 1.2;
                    double oz = (client.world.random.nextDouble() - 0.5) * 1.2;
                    client.world.addParticle(ParticleTypes.CRIMSON_SPORE,
                            droppedFlagPos.x + ox, droppedFlagPos.y + 0.1,
                            droppedFlagPos.z + oz, ox * 0.12, 0.025, oz * 0.12);
                }
            }
        }

        if (phase == 0) return;
        if (!player.isAlive()) {
            cancel(player);
            return;
        }
        ticks++;
        if (phase == 1 && ticks >= DEPLOY_TICKS) {
            phase = 2;
            ticks = 0;
        } else if (phase == 2 && ticks >= EYE_TICKS) {
            phase = 3;
            ticks = 0;
            player.sendMessage(Text.literal("§7D4C: нажми T ещё раз, чтобы завершить Blink"), true);
        }
    }

    private static void begin(ClientPlayerEntity player) {
        phase = 1;
        ticks = 0;
        origin = player.getPos();
        oldInvisible = player.isInvisible();
        player.setInvisible(true);
        hiddenPlayer = true;
        player.setVelocity(Vec3d.ZERO);
        player.setNoGravity(true);
        player.fallDistance = 0f;
    }

    private static void finishBlink(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d forward = Vec3d.fromPolar(0f, player.getYaw()).normalize();
        Vec3d destination = player.getPos();
        // Find the furthest clear point up to eight blocks ahead; do not phase through blocks.
        for (double d = BLINK_DISTANCE; d >= 1.0; d -= 0.5) {
            Vec3d candidate = origin.add(forward.multiply(d));
            Box candidateBox = player.getBoundingBox().offset(candidate.subtract(player.getPos()));
            if (client.world.isSpaceEmpty(player, candidateBox)) {
                destination = candidate;
                break;
            }
        }
        player.setPosition(destination);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0f;
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.Full(
                    destination.x, destination.y, destination.z,
                    player.getYaw(), player.getPitch(), player.isOnGround()));
        }
        droppedFlagPos = destination;
        droppedFlagYaw = player.getYaw();
        droppedFlagTicks = FLAG_LIFE_TICKS;
        restorePlayer(player);
        phase = 0;
        ticks = 0;
        player.sendMessage(Text.literal("§7D4C: Blink завершён"), true);
    }

    private static void restorePlayer(ClientPlayerEntity player) {
        if (hiddenPlayer) player.setInvisible(oldInvisible);
        hiddenPlayer = false;
        player.setNoGravity(false);
        player.setVelocity(Vec3d.ZERO);
    }

    private static void cancel(ClientPlayerEntity player) {
        restorePlayer(player);
        phase = 0;
        ticks = 0;
    }

    public static void drawHud(DrawContext ctx, int width, int height) {
        if (phase != 2) return;
        int cx = width / 2, cy = height / 2;
        float p = Math.min(1f, ticks / (float) EYE_TICKS);
        int spread = (int) (14 * (1f - p));
        int jitter = (ticks % 2 == 0) ? 2 : -2;
        int red = 0xFFB51B35;
        int dark = 0xFF19050B;
        // Pixel-art eye: opening narrows, jitters, then snaps shut with crimson streaks.
        ctx.fill(cx - 18, cy - 7 - spread, cx + 18, cy + 7 + spread, dark);
        ctx.fill(cx - 15, cy - 3 - spread / 2, cx + 15, cy + 3 + spread / 2, red);
        ctx.fill(cx - 5 + jitter, cy - 5, cx + 5 + jitter, cy + 5, 0xFF080609);
        ctx.fill(cx - 2 + jitter, cy - 3, cx + 2 + jitter, cy + 3, 0xFFE8DCE0);
        if (ticks >= EYE_TICKS - 3) {
            ctx.fill(cx - 27, cy - 1, cx - 17, cy + 1, red);
            ctx.fill(cx + 17, cy - 1, cx + 27, cy + 1, red);
            ctx.fill(cx - 2, cy - 13, cx + 2, cy - 8, red);
            ctx.fill(cx - 2, cy + 8, cx + 2, cy + 13, red);
        }
    }

    public static boolean isActive() { return phase != 0; }
    public static boolean isClientBlinkActive() { return phase != 0; }
    public static double getBaseY() { return origin.y; }
    public static double getMaxY() { return origin.y; }
    public static int getDroppedFlagTicks() { return droppedFlagTicks; }
    public static Vec3d getDroppedFlagPos() { return droppedFlagPos; }
    public static float getDroppedFlagYaw() { return droppedFlagYaw; }

    public static void reset(MinecraftClient client) {
        if (client != null && client.player != null) restorePlayer(client.player);
        else hiddenPlayer = false;
        phase = 0;
        ticks = 0;
        droppedFlagTicks = 0;
    }

    private FlagFlight() {}
}
