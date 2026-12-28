package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Клиентская способность The World: короткий телепорт по направлению взгляда. */
public final class WorldTeleport {
    private static KeyBinding key;
    private static int flashTicks;

    public static void registerKey() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.world_teleport", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_T, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        if (flashTicks > 0) flashTicks--;
        if (client.player == null || client.world == null || key == null || EdeConfig.selectedBuild == 0) return;
        while (key.wasPressed()) {
            if (client.currentScreen == null) teleport(client, client.player);
        }
    }

    private static void teleport(MinecraftClient client, ClientPlayerEntity player) {
        if (player.hasVehicle() || player.isFallFlying() || player.isTouchingWater() || player.isInLava()) {
            player.sendMessage(Text.literal("THE WORLD: сейчас телепорт недоступен"), true);
            return;
        }

        double maxDistance = Math.max(1, Math.min(30, EdeConfig.worldTeleportRange));
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        HitResult hit = player.raycast(maxDistance, 1.0F, false);
        double distance = maxDistance;
        if (hit.getType() == HitResult.Type.BLOCK) {
            distance = Math.min(maxDistance, player.getEyePos().distanceTo(hit.getPos()) - 0.8);
        }
        distance = Math.max(0.0, distance);

        Vec3d origin = player.getPos();
        Vec3d eyeOrigin = player.getEyePos();
        Vec3d destination = null;
        // Ищем ближайшую свободную точку перед препятствием, не помещая игрока в блок.
        for (double d = distance; d >= 1.0; d -= 0.5) {
            Vec3d candidate = eyeOrigin.add(direction.multiply(d))
                    .subtract(0.0, player.getStandingEyeHeight(), 0.0);
            Box candidateBox = player.getBoundingBox().offset(candidate.subtract(origin));
            if (client.world.isSpaceEmpty(player, candidateBox)) {
                destination = candidate;
                break;
            }
        }

        if (destination == null || destination.squaredDistanceTo(origin) < 0.25) {
            player.sendMessage(Text.literal("THE WORLD: впереди нет безопасного места"), true);
            return;
        }

        player.setVelocity(Vec3d.ZERO);
        player.setPosition(destination);
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                    destination.x, destination.y, destination.z, player.isOnGround()));
        }
        flashTicks = 20;
        EdeSounds.playWorldTeleport(client);
    }

    public static void drawHud(DrawContext context, MinecraftClient client, int width, int height) {
        if (flashTicks <= 0) return;
        TheWorldVisuals.drawTeleport(context, width, height, flashTicks);
    }

    public static void reset() {
        flashTicks = 0;
    }

    private WorldTeleport() {}
}
