package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import org.lwjgl.glfw.GLFW;

/** Локальная фиксация цели: багровая обводка сквозь стены и отдельное слежение камерой. */
public final class TargetLock {
    private static KeyBinding targetKey;
    private static Entity target;
    private static boolean cameraLocked;

    public static void registerKey() {
        targetKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.target_lock", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, "category.edeueneuv"));
    }

    public static void tick(MinecraftClient client) {
        if (target != null && (target.isRemoved() || !target.isAlive()
                || client.world == null || target.getWorld() != client.world)) {
            clear(client);
        }
        if (targetKey == null) return;
        while (targetKey.wasPressed()) {
            if (client.player == null || client.world == null || client.currentScreen != null
                    || ClientState.rewinding || EyeArrow.flying) continue;

            boolean cameraModifier = InputUtil.isKeyPressed(
                    client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_SHIFT);

            if (cameraModifier) {
                if (target == null) {
                    selectCrosshairTarget(client);
                    if (target != null) cameraLocked = true;
                } else {
                    cameraLocked = !cameraLocked;
                    client.player.sendMessage(Text.literal(cameraLocked
                            ? "Слежение камерой включено" : "Слежение камерой выключено"), true);
                }
            } else if (target != null) {
                clear(client);
            } else {
                selectCrosshairTarget(client);
            }
        }
    }

    private static void selectCrosshairTarget(MinecraftClient client) {
        if (client.crosshairTarget instanceof EntityHitResult hit
                && hit.getType() == HitResult.Type.ENTITY
                && isAllowedTarget(hit.getEntity())
                && hit.getEntity() != client.player) {
            target = hit.getEntity();
            cameraLocked = false;
            client.player.sendMessage(Text.literal("Цель зафиксирована: " + target.getName().getString()), true);
        } else {
            client.player.sendMessage(Text.literal("Наведи прицел на моба или игрока"), true);
        }
    }

    private static boolean isAllowedTarget(Entity entity) {
        return entity instanceof PlayerEntity || entity instanceof MobEntity;
    }

    public static boolean isTarget(Entity entity) {
        return target != null && entity == target;
    }

    public static Entity getTarget() {
        return target;
    }

    public static boolean cameraLocked() {
        return cameraLocked && target != null;
    }

    public static void clear(MinecraftClient client) {
        if (target != null && client.player != null) {
            client.player.sendMessage(Text.literal("Фиксация цели отключена"), true);
        }
        target = null;
        cameraLocked = false;
    }

    public static void reset() {
        target = null;
        cameraLocked = false;
    }

    /** Вычисляет поворот камеры к верхней части модели цели, не меняя поворот игрока. */
    public static float[] cameraRotation(Vec3d cameraPos, float tickDelta) {
        if (!cameraLocked() || target == null) return null;
        Vec3d targetPos = target.getLerpedPos(tickDelta)
                .add(0.0, target.getStandingEyeHeight() * 0.85, 0.0);
        Vec3d delta = targetPos.subtract(cameraPos);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        return new float[]{yaw, pitch};
    }

    private TargetLock() {}
}
