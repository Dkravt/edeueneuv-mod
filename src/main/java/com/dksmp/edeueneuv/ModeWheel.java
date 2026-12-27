package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Opens the build wheel and draws its central pixel-art black hole launcher. */
public final class ModeWheel {
    private static KeyBinding key;

    private static final String[] BLACK_HOLE = {
            ".......rrr.......",
            ".....rrRRRr......",
            "...rrRRGGGRRr....",
            "..rRRGG...GGRr...",
            ".rRRGG.KKK.GGRRr..",
            "rRRGG.KKKKK.GGRRr.",
            "rRRGG.KKKKK.GGRRr.",
            "rRRGG.KKKKK.GGRRr.",
            ".rRRGG.KKK.GGRRr..",
            "..rRRGG...GGRr...",
            "...rrRRGGGRRr....",
            ".....rrRRRr......",
            ".......rr........",
            ".................",
            ".................",
            ".................",
            "................."
    };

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

    /** Called by the mouse mixin when the player clicks the central HUD icon. */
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

    public static void drawHud(DrawContext context, int width, int height) {
        int scale = 2;
        int size = BLACK_HOLE.length * scale;
        int left = width / 2 - size / 2;
        int top = height / 2 - size / 2;

        // A faint crimson pixel halo keeps the launcher visible without a blur.
        context.fill(left - 3, top + 8, left + size + 3, top + 26, 0x503D0712);
        for (int row = 0; row < BLACK_HOLE.length; row++) {
            String line = BLACK_HOLE[row];
            for (int col = 0; col < line.length(); col++) {
                int color = colorFor(line.charAt(col));
                if (color != 0) {
                    int x = left + col * scale;
                    int y = top + row * scale;
                    context.fill(x, y, x + scale, y + scale, color);
                }
            }
        }
    }

    private static int colorFor(char pixel) {
        return switch (pixel) {
            case 'K' -> 0xFF050507;
            case 'G' -> 0xFF77777D;
            case 'R' -> 0xFF9E172B;
            case 'r' -> 0xFF4C0B18;
            default -> 0;
        };
    }

    private ModeWheel() {}
}
