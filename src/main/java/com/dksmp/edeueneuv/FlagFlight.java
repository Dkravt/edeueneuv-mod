package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class FlagFlight {
    private static final double SPEED = 0.105;
    private static final double VERTICAL_SPEED = 0.075;
    private static final String INVISIBILITY_GIVE =
            "effect give @s minecraft:invisibility infinite 255 true";
    private static final String INVISIBILITY_CLEAR =
            "effect clear @s minecraft:invisibility";

    private static KeyBinding key;
    private static boolean active;
    private static double baseY;
    private static double maxY;
    private static boolean risingToCeiling;
    private static boolean clientBlinkMode;
    private static boolean wasInvisibleBeforeBlink;

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.d4c_flag_flight",
                        InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_T, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            if (active) stop(client, null, false);
            return;
        }
        if (active && (!player.isAlive() || EdeConfig.selectedBuild != 0)) {
            stop(client, player, true);
        }
        while (key != null && key.wasPressed()) {
            if (EdeConfig.selectedBuild == 0) {
                if (active) stop(client, player, true);
                else start(client, player);
            }
        }
        if (!active) return;

        if (clientBlinkMode) player.setInvisible(true);
        player.setNoGravity(true);
        Vec3d forward = Vec3d.fromPolar(0f, player.getYaw());
        Vec3d right = forward.rotateY((float) (Math.PI / 2.0));
        double f = player.input.movementForward;
        double s = player.input.movementSideways;
        Vec3d horizontal = forward.multiply(f).add(right.multiply(s));
        if (horizontal.lengthSquared() > 1.0) horizontal = horizontal.normalize();

        double vertical = 0.0;
        if (risingToCeiling && player.getY() < maxY - 0.015) {
            vertical = VERTICAL_SPEED;
        } else {
            risingToCeiling = false;
            if (client.options.sneakKey.isPressed()) vertical = -VERTICAL_SPEED;
        }
        if (player.getY() + vertical > maxY) {
            vertical = Math.max(0.0, maxY - player.getY());
            risingToCeiling = false;
        }
        Vec3d movement = new Vec3d(horizontal.x * SPEED, vertical, horizontal.z * SPEED);
        player.move(MovementType.SELF, movement);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0f;
    }

    private static void start(MinecraftClient client, ClientPlayerEntity player) {
        active = true;
        baseY = player.getY();
        maxY = baseY + (player.isOnGround() ? 3.0 : 6.0);
        risingToCeiling = true;
        player.setNoGravity(true);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0f;
        clientBlinkMode = EdeConfig.d4cBlink;
        wasInvisibleBeforeBlink = player.isInvisible();
        if (clientBlinkMode) player.setInvisible(true);
        // Серверная невидимость нужна в обоих вариантах; на сервере требуются права OP.
        sendCommand(client, INVISIBILITY_GIVE);
        player.sendMessage(Text.literal(clientBlinkMode
                ? "§fD4C: §7Blink включён" : "§fD4C: §7Flag Flight включён"), true);
    }

    private static void stop(MinecraftClient client, ClientPlayerEntity player, boolean clearEffect) {
        active = false;
        risingToCeiling = false;
        if (player != null) {
            player.setNoGravity(false);
            if (clientBlinkMode) player.setInvisible(wasInvisibleBeforeBlink);
            player.setVelocity(Vec3d.ZERO);
            player.fallDistance = 0f;
            if (clearEffect) player.sendMessage(Text.literal(clientBlinkMode
                    ? "§7D4C: Blink выключен" : "§7D4C: Flag Flight выключен"), true);
        }
        if (clearEffect) sendCommand(client, INVISIBILITY_CLEAR);
        clientBlinkMode = false;
    }

    private static void sendCommand(MinecraftClient client, String command) {
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendChatCommand(command);
        }
    }

    public static boolean isActive() { return active; }
    public static boolean isClientBlinkActive() { return active && clientBlinkMode; }
    public static double getBaseY() { return baseY; }
    public static double getMaxY() { return maxY; }

    public static void reset(MinecraftClient client) {
        if (active) stop(client, client.player, false);
        active = false;
        risingToCeiling = false;
    }

    private FlagFlight() {}
}
