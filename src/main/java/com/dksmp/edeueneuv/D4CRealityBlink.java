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

/** Separate D4C reality Blink. T remains the original Flag Flight. */
public final class D4CRealityBlink {
    private static final int FLAG_TICKS = 12;
    private static final int EYE_TICKS = 10;
    private static final int DROP_TICKS = 60;
    private static final double DISTANCE = 8.0;
    private static KeyBinding key;
    private static int phase; // 0 idle, 1 flag cover, 2 eye, 3 awaiting second press
    private static int ticks;
    private static int dropTicks;
    private static Vec3d origin = Vec3d.ZERO;
    private static Vec3d dropPos = Vec3d.ZERO;
    private static float dropYaw;
    private static boolean oldInvisible;
    private static boolean hidPlayer;

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.d4c_reality_blink",
                        InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_APOSTROPHE, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            reset(client);
            return;
        }
        if (EdeConfig.selectedBuild != 0) {
            while (key != null && key.wasPressed()) { }
            if (phase != 0) cancel(player);
            return;
        }
        while (key != null && key.wasPressed()) {
            if (phase == 0) begin(player);
            else if (phase == 3) finish(client, player);
        }
        if (dropTicks > 0 && --dropTicks == 0) {
            for (int i = 0; i < 24; i++) {
                double ox = (client.world.random.nextDouble() - 0.5) * 1.4;
                double oz = (client.world.random.nextDouble() - 0.5) * 1.4;
                client.world.addParticle(ParticleTypes.CRIMSON_SPORE,
                        dropPos.x + ox, dropPos.y + 0.08, dropPos.z + oz,
                        ox * 0.1, 0.025, oz * 0.1);
            }
        }
        if (phase == 0) return;
        if (!player.isAlive()) { cancel(player); return; }
        ticks++;
        if (phase == 1 && ticks >= FLAG_TICKS) { phase = 2; ticks = 0; }
        else if (phase == 2 && ticks >= EYE_TICKS) { phase = 3; ticks = 0; }
    }

    private static void begin(ClientPlayerEntity player) {
        origin = player.getPos();
        oldInvisible = player.isInvisible();
        hidPlayer = true;
        player.setInvisible(true);
        player.setVelocity(Vec3d.ZERO);
        player.setNoGravity(true);
        player.fallDistance = 0;
        phase = 1;
        ticks = 0;
    }

    private static void finish(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d forward = Vec3d.fromPolar(0f, player.getYaw()).normalize();
        Vec3d destination = player.getPos();
        for (double d = DISTANCE; d >= 1.0; d -= 0.5) {
            Vec3d candidate = origin.add(forward.multiply(d));
            Box box = player.getBoundingBox().offset(candidate.subtract(player.getPos()));
            if (client.world.isSpaceEmpty(player, box)) { destination = candidate; break; }
        }
        player.setPosition(destination);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0;
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.Full(
                    destination.x, destination.y, destination.z,
                    player.getYaw(), player.getPitch(), player.isOnGround()));
        }
        dropPos = destination;
        dropYaw = player.getYaw();
        dropTicks = DROP_TICKS;
        restore(player);
        phase = 0;
        ticks = 0;
    }

    private static void restore(ClientPlayerEntity player) {
        if (hidPlayer) player.setInvisible(oldInvisible);
        hidPlayer = false;
        player.setNoGravity(false);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0;
    }

    private static void cancel(ClientPlayerEntity player) {
        restore(player);
        phase = 0;
        ticks = 0;
    }

    public static void drawHud(DrawContext ctx, int width, int height) {
        if (phase != 2) return;
        int cx = width / 2, cy = height / 2;
        float p = Math.min(1f, ticks / (float) EYE_TICKS);
        int spread = (int)(14 * (1f - p));
        int jitter = ticks % 2 == 0 ? 2 : -2;
        int crimson = 0xFFB51B35;
        int dark = 0xFF19050B;
        ctx.fill(cx - 18, cy - 7 - spread, cx + 18, cy + 7 + spread, dark);
        ctx.fill(cx - 15, cy - 3 - spread / 2, cx + 15, cy + 3 + spread / 2, crimson);
        ctx.fill(cx - 5 + jitter, cy - 5, cx + 5 + jitter, cy + 5, 0xFF080609);
        ctx.fill(cx - 2 + jitter, cy - 3, cx + 2 + jitter, cy + 3, 0xFFE8DCE0);
        if (ticks >= EYE_TICKS - 3) {
            ctx.fill(cx - 27, cy - 1, cx - 17, cy + 1, crimson);
            ctx.fill(cx + 17, cy - 1, cx + 27, cy + 1, crimson);
            ctx.fill(cx - 2, cy - 13, cx + 2, cy - 8, crimson);
            ctx.fill(cx - 2, cy + 8, cx + 2, cy + 13, crimson);
        }
    }

    public static boolean isRenderingFlag() { return phase != 0 || dropTicks > 0; }
    public static boolean isDroppingFlag() { return phase == 0 && dropTicks > 0; }
    public static Vec3d getRenderPos() { return isDroppingFlag() ? dropPos : origin; }
    public static float getRenderYaw(MinecraftClient client) {
        return isDroppingFlag() ? dropYaw : client.player == null ? 0 : client.player.bodyYaw;
    }
    public static float getFlagHeight() {
        if (phase == 1) return 1.9f - 1.75f * (ticks / (float) FLAG_TICKS);
        if (phase == 2 || phase == 3) return 0.15f;
        return 0.035f;
    }
    public static void reset(MinecraftClient client) {
        if (client != null && client.player != null) restore(client.player);
        else hidPlayer = false;
        phase = 0; ticks = 0; dropTicks = 0;
    }
    private D4CRealityBlink() {}
}
