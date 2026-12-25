package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Persistent build selection and central cleanup hook for future build switching. */
public final class ModeWheel {
    private static KeyBinding key;

    public static void registerKey() {
        key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.edeueneuv.mode_wheel", InputUtil.Type.KEYSYM,
                        GLFW.GLFW_KEY_B, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        while (key != null && key.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new ModeWheelScreen());
            else if (client.currentScreen instanceof ModeWheelScreen) client.setScreen(null);
        }
    }

    public static String selectedBuild() { return EdeConfig.activeBuild; }

    public static void selectStandardBuild() {
        if (!"standard".equals(EdeConfig.activeBuild)) {
            deactivateCurrentBuild();
            EdeConfig.activeBuild = "standard";
        }
        EdeConfig.save();
    }

    /** Future modes must use this cleanup path before activating their own abilities. */
    private static void deactivateCurrentBuild() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        Sandevistan.reset();
        PassiveDodge.reset();
        TimeStop.reset();
        TargetLock.reset();
        Clairvoyance.reset();
        EyeArrow.reset();
        ClientState.reset();
    }

    private ModeWheel() {}
}
