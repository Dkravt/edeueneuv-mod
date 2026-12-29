package com.dksmp.edeueneuv;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class D4CCloneManager {
    public static final int MAX_CLONES = 5;
    private static final int CREATE_TICKS = 32;
    private static final int DROP_TICKS = 38;
    private static final double TRAVEL_SPEED_PER_TICK = 2.15;

    public record FlagVisual(Vec3d position, float yaw, float progress, boolean falling) {}

    private static final class CloneRecord {
        final OtherClientPlayerEntity entity;
        boolean removing;
        int removeTicks;
        CloneRecord(OtherClientPlayerEntity entity) { this.entity = entity; }
    }

    private static final class FlagAnimation {
        final Vec3d position;
        final float yaw;
        int ticks;
        FlagAnimation(Vec3d position, float yaw) {
            this.position = position;
            this.yaw = yaw;
        }
    }

    private static final class Travel {
        final CloneRecord target;
        final Vec3d start;
        final Vec3d end;
        final int duration;
        int ticks;
        Travel(CloneRecord target, Vec3d start, Vec3d end, int duration) {
            this.target = target;
            this.start = start;
            this.end = end;
            this.duration = duration;
        }
    }

    private static final List<CloneRecord> CLONES = new ArrayList<>();
    private static final List<FlagAnimation> FLAGS = new ArrayList<>();
    private static int nextEntityId = -2000;
    private static int nextTravelIndex;
    private static int createTicks = -1;
    private static Vec3d createPosition = Vec3d.ZERO;
    private static float createYaw;
    private static ClientPlayerEntity travellingPlayer;
    private static Input savedInput;
    private static Travel travel;

    public static void create(MinecraftClient client, ClientPlayerEntity player) {
        if (EdeConfig.selectedBuild != 0 || client.world == null || createTicks >= 0 || travel != null) return;
        if (activeCloneCount() >= MAX_CLONES) {
            player.sendMessage(Text.literal("§7D4C: уже создано 5 копий"), true);
            return;
        }
        createPosition = player.getPos();
        createYaw = player.bodyYaw;
        createTicks = 0;
    }

    /** One Shift+X press travels to exactly one next copy. */
    public static void travelNext(MinecraftClient client, ClientPlayerEntity player) {
        if (EdeConfig.selectedBuild != 0 || client.world == null || travel != null || createTicks >= 0) return;
        while (nextTravelIndex < CLONES.size() && CLONES.get(nextTravelIndex).removing) nextTravelIndex++;
        if (nextTravelIndex >= CLONES.size()) {
            player.sendMessage(Text.literal("§7D4C: больше нет доступных копий"), true);
            return;
        }

        CloneRecord target = CLONES.get(nextTravelIndex++);
        Vec3d destination = target.entity.getPos();
        double distance = player.getPos().distanceTo(destination);
        int duration = MathHelper.clamp((int) Math.ceil(distance / TRAVEL_SPEED_PER_TICK), 5, 16);
        travellingPlayer = player;
        savedInput = player.input;
        player.input = new Input();
        player.setNoGravity(true);
        player.setVelocity(Vec3d.ZERO);
        travel = new Travel(target, player.getPos(), destination, duration);
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            reset(null);
            return;
        }
        if (EdeConfig.selectedBuild != 0) {
            reset(client);
            return;
        }

        if (createTicks >= 0) {
            createTicks++;
            if (createTicks >= CREATE_TICKS) {
                spawnClone(client.world, client.player, createPosition, createYaw);
                createTicks = -1;
            }
        }

        for (int i = FLAGS.size() - 1; i >= 0; i--) {
            FlagAnimation flag = FLAGS.get(i);
            flag.ticks++;
            if (flag.ticks >= DROP_TICKS) FLAGS.remove(i);
        }

        for (int i = CLONES.size() - 1; i >= 0; i--) {
            CloneRecord clone = CLONES.get(i);
            if (clone.removing) {
                clone.removeTicks++;
                if (clone.removeTicks >= DROP_TICKS) {
                    clone.entity.discard();
                    CLONES.remove(i);
                    if (nextTravelIndex > i) nextTravelIndex--;
                    if (CLONES.isEmpty()) nextTravelIndex = 0;
                }
            } else if (clone.entity.isRemoved()) {
                CLONES.remove(i);
                if (nextTravelIndex > i) nextTravelIndex--;
            }
        }

        if (travel != null) tickTravel();
    }

    private static void tickTravel() {
        if (travellingPlayer == null || !travellingPlayer.isAlive()) {
            finishTravel(false);
            return;
        }
        Travel current = travel;
        current.ticks++;
        double t = Math.min(1.0, current.ticks / (double) current.duration);
        double eased = 1.0 - Math.pow(1.0 - t, 2.0);
        Vec3d position = current.start.lerp(current.end, eased);
        travellingPlayer.setPosition(position);
        travellingPlayer.setVelocity(Vec3d.ZERO);
        travellingPlayer.fallDistance = 0f;
        if (t >= 1.0) {
            travellingPlayer.setPosition(current.end);
            beginRemove(current.target);
            finishTravel(true);
        }
    }

    private static void finishTravel(boolean reached) {
        if (travellingPlayer != null) {
            travellingPlayer.setNoGravity(false);
            travellingPlayer.setVelocity(Vec3d.ZERO);
            if (savedInput != null) travellingPlayer.input = savedInput;
            if (reached) travellingPlayer.sendMessage(Text.literal("§7D4C: копия исполнена"), true);
        }
        savedInput = null;
        travellingPlayer = null;
        travel = null;
    }

    private static void spawnClone(ClientWorld world, ClientPlayerEntity player, Vec3d sourcePos, float yaw) {
        // Each local clone needs its own UUID; copy the signed texture properties to keep the player's skin.
        GameProfile sourceProfile = player.getGameProfile();
        GameProfile cloneProfile = new GameProfile(java.util.UUID.randomUUID(), sourceProfile.getName());
        sourceProfile.getProperties().forEach((key, value) -> cloneProfile.getProperties().put(key, value));
        OtherClientPlayerEntity clone = new OtherClientPlayerEntity(world, cloneProfile);
        clone.setId(nextEntityId--);
        Vec3d forward = Vec3d.fromPolar(0f, yaw).multiply(1.15);
        Vec3d position = sourcePos.add(forward);
        clone.refreshPositionAndAngles(position.x, position.y, position.z, player.getYaw(), player.getPitch());
        clone.setPose(player.getPose());
        clone.setSneaking(player.isSneaking());
        clone.setSprinting(player.isSprinting());
        clone.setNoGravity(true);
        clone.setCustomName(Text.literal("Рад был служить."));
        clone.setCustomNameVisible(true);

        var sourceInventory = player.getInventory();
        var cloneInventory = clone.getInventory();
        for (int i = 0; i < Math.min(sourceInventory.size(), cloneInventory.size()); i++) {
            cloneInventory.setStack(i, sourceInventory.getStack(i).copy());
        }
        for (net.minecraft.entity.EquipmentSlot slot : net.minecraft.entity.EquipmentSlot.values()) {
            clone.equipStack(slot, player.getEquippedStack(slot).copy());
        }

        world.addEntity(clone);
        CLONES.add(new CloneRecord(clone));
        player.sendMessage(Text.literal("§7D4C: копия создана (" + activeCloneCount() + "/5)"), true);
    }

    public static boolean handleRightClick(MinecraftClient client) {
        if (EdeConfig.selectedBuild != 0 || client.crosshairTarget == null) return false;
        if (!(client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit)) return false;
        CloneRecord clone = find(hit.getEntity());
        if (clone == null || clone.removing) return false;
        beginRemove(clone);
        return true;
    }

    private static CloneRecord find(Entity entity) {
        for (CloneRecord clone : CLONES) if (clone.entity == entity) return clone;
        return null;
    }

    private static void beginRemove(CloneRecord clone) {
        if (clone.removing) return;
        clone.removing = true;
        clone.removeTicks = 0;
        // The banner begins centered above the clone, then descends two blocks.
        FLAGS.add(new FlagAnimation(clone.entity.getPos(), clone.entity.bodyYaw));
    }

    public static float getRemovalProgress(Entity entity) {
        CloneRecord clone = find(entity);
        if (clone == null || !clone.removing) return 0f;
        return MathHelper.clamp(clone.removeTicks / (float) DROP_TICKS, 0f, 1f);
    }

    public static List<FlagVisual> getFlagVisuals() {
        List<FlagVisual> visuals = new ArrayList<>();
        for (FlagAnimation flag : FLAGS) {
            float progress = Math.min(1f, flag.ticks / (float) DROP_TICKS);
            visuals.add(new FlagVisual(flag.position, flag.yaw, progress, true));
        }
        if (createTicks >= 0) {
            float progress = Math.min(1f, createTicks / (float) CREATE_TICKS);
            visuals.add(new FlagVisual(createPosition, createYaw, progress, false));
        }
        return visuals;
    }

    private static int activeCloneCount() {
        int count = 0;
        for (CloneRecord clone : CLONES) if (!clone.removing) count++;
        return count + (createTicks >= 0 ? 1 : 0);
    }

    public static void reset(MinecraftClient client) {
        if (travel != null) finishTravel(false);
        if (client != null && client.world != null) {
            for (CloneRecord clone : CLONES) clone.entity.discard();
        }
        CLONES.clear();
        FLAGS.clear();
        createTicks = -1;
        nextTravelIndex = 0;
    }

    private D4CCloneManager() {}
}
