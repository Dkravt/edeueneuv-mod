package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client-side Time Stop controller. The optional server commands require OP and
 * a server exposing vanilla /tick. Only players present in the tab list at start
 * are affected; the local player is always excluded.
 */
public final class TimeStop {
    private static KeyBinding key;
    private static int ticksLeft;
    private static int elapsedTicks;
    private static final Map<Entity, Snapshot> SNAPSHOTS = new IdentityHashMap<>();
    private static final Set<String> AFFECTED_PLAYERS = new LinkedHashSet<>();
    private static boolean serverFreezeRequested = false;

    private record Snapshot(Vec3d position) {}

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
            if (isActive()) stop(client, true);
            else start(client);
        }

        if (!isActive()) return;

        captureNewEntities(client);
        elapsedTicks++;
        ticksLeft--;
        if (ticksLeft <= 0) stop(client, true);
    }

    private static void start(MinecraftClient client) {
        SNAPSHOTS.clear();
        AFFECTED_PLAYERS.clear();
        captureNewEntities(client);
        ticksLeft = EdeConfig.timeStopDuration * 20;
        elapsedTicks = 0;

        if (EdeConfig.timeStopAutoCommands && client.getNetworkHandler() != null) {
            // Snapshot the server's current tab-list once. Never use a live @a selector:
            // it could target newcomers or clear effects from players we never touched.
            String ownName = client.player.getGameProfile().getName();
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                String name = entry.getProfile().getName();
                if (name != null && name.matches("[A-Za-z0-9_]{1,16}")
                        && !name.equalsIgnoreCase(ownName)) {
                    AFFECTED_PLAYERS.add(name);
                }
            }

            int effectDuration = EdeConfig.timeStopDuration + 5;
            for (String name : AFFECTED_PLAYERS) {
                send(client, "effect give " + name + " minecraft:blindness " + effectDuration + " 0 true");
                send(client, "effect give " + name + " minecraft:slowness " + effectDuration + " 255 true");
                send(client, "effect give " + name + " minecraft:mining_fatigue " + effectDuration + " 255 true");
                send(client, "effect give " + name + " minecraft:weakness " + effectDuration + " 255 true");
            }
            // Apply the one-time effect batch before freezing the server tick.
            send(client, "tick freeze");
            serverFreezeRequested = true;
        }

        EdeSounds.startTimeStop(client);
        client.player.sendMessage(Text.literal("THE WORLD"), true);
    }

    private static void stop(MinecraftClient client, boolean notify) {
        if (serverFreezeRequested && client.getNetworkHandler() != null) {
            // Resume first, then clean up only players we captured and affected at activation.
            send(client, "tick unfreeze");
            Set<String> onlineNow = new LinkedHashSet<>();
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                String name = entry.getProfile().getName();
                if (name != null) onlineNow.add(name);
            }
            for (String name : AFFECTED_PLAYERS) {
                if (!onlineNow.contains(name)) continue; // disconnected players' effects expire naturally
                send(client, "effect clear " + name + " minecraft:blindness");
                send(client, "effect clear " + name + " minecraft:slowness");
                send(client, "effect clear " + name + " minecraft:mining_fatigue");
                send(client, "effect clear " + name + " minecraft:weakness");
            }
        }

        EdeSounds.cancelTimeStopSequence();
        serverFreezeRequested = false;
        AFFECTED_PLAYERS.clear();
        SNAPSHOTS.clear();
        ticksLeft = 0;
        elapsedTicks = 0;
        if (notify && client.player != null) {
            client.player.sendMessage(Text.literal("TIME RESUMED"), true);
        }
    }

    private static void send(MinecraftClient client, String command) {
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendChatCommand(command);
        }
    }

    public static void onDisconnect(MinecraftClient client) {
        if (isActive() && serverFreezeRequested) {
            send(client, "tick unfreeze");
        }
        serverFreezeRequested = false;
        reset();
    }

    private static void captureNewEntities(MinecraftClient client) {
        for (Entity entity : client.world.getEntities()) {
            if (entity != client.player) {
                SNAPSHOTS.putIfAbsent(entity, new Snapshot(entity.getPos()));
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

    public static void drawHud(DrawContext context, MinecraftClient client, int width, int height) {
        if (!isActive() || !EdeConfig.timeStopVisuals) return;

        float progress = ticksLeft / (float) (EdeConfig.timeStopDuration * 20);
        float pulse = (float) (0.5 + 0.5 * Math.sin(elapsedTicks * 0.42));
        float strength = (EdeConfig.timeStopVisualIntensity / 100f) * (0.55f + pulse * 0.45f);
        int alpha = (int) (Math.min(1f, strength) * 90f);
        int gold = (alpha << 24) | 0xFFD34A;
        int edge = Math.max(2, Math.min(7, width / 220));

        context.fill(0, 0, width, edge, gold);
        context.fill(0, height - edge, width, height, gold);
        context.fill(0, 0, edge, height, gold);
        context.fill(width - edge, 0, width, height, gold);

        int panelW = 190;
        int maxX = Math.max(0, width - panelW);
        int maxY = Math.max(0, height - 42);
        int panelX = maxX * EdeConfig.timeStopHudX / 1000;
        int panelY = maxY * EdeConfig.timeStopHudY / 1000;
        int panelAlpha = 0xA0000000 | ((int) (0xD8 * strength) << 16)
                | ((int) (0x9A * strength) << 8) | (int) (0x35 * strength);
        context.fill(panelX, panelY, panelX + panelW, panelY + 30, panelAlpha);
        context.fill(panelX, panelY, panelX + panelW, panelY + 2, 0xFFFFC94F);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("THE WORLD"), panelX + panelW / 2, panelY + 5, 0xFFFFD76A);
        String time = String.format(Locale.ROOT, "%.1fs", ticksLeft / 20.0);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(time), panelX + panelW / 2, panelY + 17, 0xFFFFF0C0);

        int barW = 120;
        int barX = panelX + (panelW - barW) / 2;
        int barY = panelY + 34;
        context.fill(barX, barY, barX + barW, barY + 2, 0x66302008);
        context.fill(barX, barY, barX + (int) (barW * progress), barY + 2, 0xFFFFD45A);

        int clockAlpha = (int) (150 + pulse * 105);
        int clockColor = (clockAlpha << 24) | 0xFFFFD45A;
        drawClock(context, 24, 48, elapsedTicks, clockColor);
        drawClock(context, width - 24, 48, elapsedTicks + 5, clockColor);
        drawClock(context, 24, height - 24, elapsedTicks + 10, clockColor);
        drawClock(context, width - 24, height - 24, elapsedTicks + 15, clockColor);
    }

    private static void drawClock(DrawContext context, int cx, int cy, int tick, int color) {
        int r = 9;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            int x = cx + (int) Math.round(Math.sin(a) * r);
            int y = cy - (int) Math.round(Math.cos(a) * r);
            context.fill(x, y, x + 2, y + 2, color);
        }
        context.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
        double minute = (tick % 20) * Math.PI / 10.0;
        drawHand(context, cx, cy, minute, 7, color);
        drawHand(context, cx, cy, minute * 0.12, 5, color);
    }

    private static void drawHand(DrawContext context, int cx, int cy, double angle, int length, int color) {
        int x2 = cx + (int) Math.round(Math.sin(angle) * length);
        int y2 = cy - (int) Math.round(Math.cos(angle) * length);
        int steps = Math.max(Math.abs(x2 - cx), Math.abs(y2 - cy));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0 : i / (float) steps;
            int x = Math.round(cx + (x2 - cx) * t);
            int y = Math.round(cy + (y2 - cy) * t);
            context.fill(x, y, x + 1, y + 1, color);
        }
    }

    public static void reset() {
        SNAPSHOTS.clear();
        AFFECTED_PLAYERS.clear();
        serverFreezeRequested = false;
        EdeSounds.cancelTimeStopSequence();
        ticksLeft = 0;
        elapsedTicks = 0;
    }

    private TimeStop() {}
}
