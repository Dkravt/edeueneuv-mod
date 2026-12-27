package com.dksmp.edeueneuv;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.MovementType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * D4C Flag Flight. Client-side movement/render state; invisibility is requested from the server
 * through the player's command permission.
 */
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
    private static ClientPlayerEntity animationOwner;
    private static ModifierLayer<IAnimation> animationLayer;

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
            if (EdeConfig.selectedBuild != 0) {
                player.sendMessage(Text.literal("Flag Flight доступен только в билде D4C"), true);
            } else if (active) {
                stop(client, player, true);
            } else {
                start(client, player);
            }
        }

        if (!active) return;

        // Re-assert no-gravity locally; server-side flight checks still depend on server settings.
        player.setNoGravity(true);
        Vec3d forward = Vec3d.fromPolar(0f, player.getYaw());
        Vec3d right = forward.rotateY((float) (Math.PI / 2.0));
        double f = player.input.movementForward;
        double s = player.input.movementSideways;
        Vec3d horizontal = forward.multiply(f).add(right.multiply(s));
        if (horizontal.lengthSquared() > 1.0) horizontal = horizontal.normalize();

        double vertical = 0.0;
        if (risingToCeiling && player.getY() < maxY - 0.015) {
            // The flag lifts the player automatically to the chosen height, then holds position.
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
        // Activation while airborne (e.g. during a jump) grants the taller 6-block envelope.
        maxY = baseY + (player.isOnGround() ? 3.0 : 6.0);
        risingToCeiling = true;
        player.setNoGravity(true);
        player.setVelocity(Vec3d.ZERO);
        player.fallDistance = 0f;
        sendCommand(client, INVISIBILITY_GIVE);
        setPlayerAnimation(player, true);
        player.sendMessage(Text.literal("§fD4C: §7Flag Flight включён"), true);
    }

    private static void stop(MinecraftClient client, ClientPlayerEntity player, boolean clearEffect) {
        active = false;
        risingToCeiling = false;
        if (player != null) {
            player.setNoGravity(false);
            player.setVelocity(Vec3d.ZERO);
            player.fallDistance = 0f;
            setPlayerAnimation(player, false);
            if (clearEffect) player.sendMessage(Text.literal("§7D4C: Flag Flight выключен"), true);
        }
        if (clearEffect) sendCommand(client, INVISIBILITY_CLEAR);
    }

    private static void sendCommand(MinecraftClient client, String command) {
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendChatCommand(command);
        }
    }

    private static void setPlayerAnimation(ClientPlayerEntity player, boolean enabled) {
        if (!FabricLoader.getInstance().isModLoaded("playeranimator")) return;
        try {
            if (animationOwner != player || animationLayer == null) {
                animationOwner = player;
                animationLayer = new ModifierLayer<>();
                PlayerAnimationAccess.getPlayerAnimLayer(player).addAnimLayer(110, animationLayer);
            }
            if (enabled) {
                var animation = PlayerAnimationRegistry.getAnimation(Identifier.of("edeueneuv", "flag_flight"));
                if (animation != null) animationLayer.setAnimation(animation.playAnimation());
            } else {
                animationLayer.setAnimation(null);
            }
        } catch (Throwable ignored) {
            // Missing/incompatible Player Animator must never crash the whole client.
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static double getBaseY() {
        return baseY;
    }

    public static double getMaxY() {
        return maxY;
    }

    public static void reset(MinecraftClient client) {
        if (active) stop(client, client.player, false);
        active = false;
        risingToCeiling = false;
        animationOwner = null;
        animationLayer = null;
    }

    private FlagFlight() {}
}
