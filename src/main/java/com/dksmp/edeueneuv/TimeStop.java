package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Client-side visual Time Stop prototype.
 *
 * The server continues ticking. This freezes the local presentation of entities,
 * not authoritative server simulation or combat outcomes.
 */
public final class TimeStop {
    private static final int DURATION_TICKS = 7 * 20;
    private static KeyBinding key;
    private static int ticksLeft;
    private static final Map<Entity, Snapshot> SNAPSHOTS = new IdentityHashMap<>();

    private record Snapshot(Vec3d position, float yaw, float pitch) {}

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.time_stop",
                        InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            reset();
            return;
        }

        while (key != null && key.wasPressed()) {
            if (isActive()) {
                stop(client, true);
            } else {
                start(client);
            }
        }

        if (!isActive()) return;

        captureNewEntities(client);
        ticksLeft--;
        if (ticksLeft <= 0) {
            stop(client, true);
        }
    }

    private static void start(MinecraftClient client) {
        SNAPSHOTS.clear();
        captureNewEntities(client);
        ticksLeft = DURATION_TICKS;
        client.player.sendMessage(Text.literal("TIME STOP"), true);
        // The user's original 6–7 second audio asset will be wired in once its
        // actual MP3 bytes can be added to the repository.
    }

    private static void stop(MinecraftClient client, boolean notify) {
        SNAPSHOTS.clear();
        ticksLeft = 0;
        if (notify && client.player != null) {
            client.player.sendMessage(Text.literal("TIME RESUMED"), true);
        }
    }

    private static void captureNewEntities(MinecraftClient client) {
        for (Entity entity : client.world.getEntities()) {
            if (entity != client.player) {
                SNAPSHOTS.putIfAbsent(entity,
                        new Snapshot(entity.getPos(), entity.getYaw(), entity.getPitch()));
            }
        }
    }

    public static boolean isActive() {
        return ticksLeft > 0;
    }

    public static boolean shouldFreeze(Entity entity) {
        return isActive() && SNAPSHOTS.containsKey(entity);
    }

    public static Vec3d frozenPosition(Entity entity) {
        Snapshot snapshot = SNAPSHOTS.get(entity);
        return snapshot == null ? null : snapshot.position();
    }

    public static Float frozenYaw(Entity entity) {
        Snapshot snapshot = SNAPSHOTS.get(entity);
        return snapshot == null ? null : snapshot.yaw();
    }

    public static Float frozenPitch(Entity entity) {
        Snapshot snapshot = SNAPSHOTS.get(entity);
        return snapshot == null ? null : snapshot.pitch();
    }

    public static void drawHud(DrawContext context, MinecraftClient client, int width) {
        if (!isActive()) return;
        String time = String.format(Locale.ROOT, "%.1fs", ticksLeft / 20.0);
        context.fill(0, 0, width, 3, 0xFFE0D0A0);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("THE WORLD  " + time), width / 2, 10, 0xFFE8D8B0);
    }

    public static void reset() {
        SNAPSHOTS.clear();
        ticksLeft = 0;
    }

    private TimeStop() {}
}
