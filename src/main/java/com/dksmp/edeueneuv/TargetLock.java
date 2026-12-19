package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Фиксация цели и локальное наблюдение за её перспективой/экипировкой. */
public final class TargetLock {
    private static KeyBinding targetKey;
    private static Entity target;
    private static boolean cameraLocked;

    public record CameraPose(Vec3d pos, float yaw, float pitch) {}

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

        // E открывает собственное окно наблюдения, только пока камера привязана к цели.
        if (cameraLocked && client.currentScreen == null && client.options.inventoryKey.wasPressed()) {
            client.setScreen(new TargetObserverScreen(target));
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
                    if (target != null) {
                        cameraLocked = true;
                        client.player.sendMessage(Text.literal("Наблюдение за целью включено"), true);
                    }
                } else {
                    cameraLocked = !cameraLocked;
                    client.player.sendMessage(Text.literal(cameraLocked
                            ? "Наблюдение за целью включено" : "Наблюдение за целью выключено"), true);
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

    /** Камера использует перспективу F5: от первого лица, сзади или спереди выбранной цели. */
    public static CameraPose cameraPose(float tickDelta) {
        if (!cameraLocked() || !(target instanceof LivingEntity living)) return null;

        float yaw = target.getYaw(tickDelta);
        float pitch = target.getPitch(tickDelta);
        Vec3d eye = target.getLerpedPos(tickDelta)
                .add(0.0, living.getStandingEyeHeight() - 0.08, 0.0);
        Perspective perspective = MinecraftClient.getInstance().options.getPerspective();

        if (perspective == Perspective.FIRST_PERSON) {
            return new CameraPose(eye, yaw, pitch);
        }

        Vec3d forward = Vec3d.fromPolar(pitch, yaw);
        if (perspective == Perspective.THIRD_PERSON_FRONT) {
            return new CameraPose(eye.add(forward.multiply(3.2)), yaw + 180.0f, -pitch);
        }
        return new CameraPose(eye.subtract(forward.multiply(3.2)), yaw, pitch);
    }

    public static boolean isThirdPersonView() {
        return cameraLocked()
                && MinecraftClient.getInstance().options.getPerspective() != Perspective.FIRST_PERSON;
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

    private TargetLock() {}
}
