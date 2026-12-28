package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Opens the build wheel. The permanent center HUD emblem is intentionally hidden. */
public final class ModeWheel {
    private static KeyBinding key;

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.mode_wheel", InputUtil.Type.KEYSYM,
                        GLFW.GLFW_KEY_B, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        while (key != null && key.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new BuildWheelScreen());
            else if (client.currentScreen instanceof BuildWheelScreen) client.setScreen(null);
        }
    }

    /** Keeps the center click shortcut, but does not draw any permanent center icon. */
    public static boolean handleHudClick(MinecraftClient client) {
        if (client.player == null || client.currentScreen != null) return false;
        double x = client.mouse.getX();
        double y = client.mouse.getY();
        double dx = x - client.getWindow().getScaledWidth() / 2.0;
        double dy = y - client.getWindow().getScaledHeight() / 2.0;
        if (dx * dx + dy * dy > 24.0 * 24.0) return false;
        client.setScreen(new BuildWheelScreen());
        return true;
    }

    /** No always-on center emblem: this used to leave an unwanted eye-like icon on screen. */
    public static void drawHud(DrawContext context, int width, int height) {
        // Intentionally empty.
    }

    private ModeWheel() {}
}
