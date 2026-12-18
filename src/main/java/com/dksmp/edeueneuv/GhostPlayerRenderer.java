package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.Vec3d;

/**
 * Рисует послеобраз настоящим рендерером игрока Minecraft.
 * Поэтому скин, плащ, броня, предметы в руках и совместимые EMF-модели
 * берутся из обычного клиентского рендера игрока.
 */
public final class GhostPlayerRenderer {
    public static void render(MinecraftClient client, ClientPlayerEntity player,
                              MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camera,
                              Sandevistan.Ghost ghost, int red, int green, int blue,
                              float opacity, float tickDelta) {
        if (player == null || client.world == null) return;
        if (!(client.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer)) return;

        float oldYaw = player.getYaw();
        float oldPitch = player.getPitch();
        float oldBodyYaw = player.bodyYaw;
        float oldHeadYaw = player.headYaw;
        EntityPose oldPose = player.getPose();

        try {
            player.setYaw(ghost.yaw);
            player.setPitch(ghost.pitch);
            player.bodyYaw = ghost.yaw;
            player.headYaw = ghost.headYaw;
            player.setPose(switch (ghost.pose) {
                case 1 -> EntityPose.CROUCHING;
                case 2 -> EntityPose.SWIMMING;
                default -> EntityPose.STANDING;
            });

            VertexConsumerProvider tinted = layer -> new TintingConsumer(
                    consumers.getBuffer(layer), red, green, blue, opacity);

            matrices.push();
            matrices.translate(ghost.pos.x - camera.x, ghost.pos.y - camera.y, ghost.pos.z - camera.z);
            renderer.render(player, ghost.yaw, tickDelta, matrices, tinted, 0x00F000F0);
            matrices.pop();
        } finally {
            player.setYaw(oldYaw);
            player.setPitch(oldPitch);
            player.bodyYaw = oldBodyYaw;
            player.headYaw = oldHeadYaw;
            player.setPose(oldPose);
        }
    }

    private static final class TintingConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final int red;
        private final int green;
        private final int blue;
        private final float opacity;

        private TintingConsumer(VertexConsumer delegate, int red, int green, int blue, float opacity) {
            this.delegate = delegate;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.opacity = Math.max(0f, Math.min(1f, opacity));
        }

        @Override public VertexConsumer vertex(float x, float y, float z) { delegate.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            delegate.color(r * red / 255, g * green / 255, b * blue / 255, Math.round(a * opacity));
            return this;
        }
        @Override public VertexConsumer texture(float u, float v) { delegate.texture(u, v); return this; }
        @Override public VertexConsumer overlay(int u, int v) { delegate.overlay(u, v); return this; }
        @Override public VertexConsumer light(int u, int v) { delegate.light(u, v); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { delegate.normal(x, y, z); return this; }
    }

    private GhostPlayerRenderer() {}
}
