package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class D4CCloneRenderer {
    private static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    private static final int X_CELLS = 18;
    private static final int Z_CELLS = 27;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(D4CCloneRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (client.player == null || consumers == null || matrices == null) return;
        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer buffer = consumers.getBuffer(layer);
        Vec3d camera = context.camera().getPos();

        for (D4CCloneManager.FlagVisual flag : D4CCloneManager.getFlagVisuals()) {
            if (flag.falling()) {
                // Removal: horizontal flag starts above the clone and slowly falls by two blocks.
                float progress = flag.progress();
                Vec3d center = flag.position().add(0, 2.15 - 2.0 * progress, 0);
                drawFallingFlag(buffer, matrices, camera, center, flag.yaw(), progress);
            } else {
                // Creation: the same banner wraps the player as a vertical cylinder, then contracts into them.
                drawWrappingFlag(buffer, matrices, camera, flag.position(), flag.yaw(), flag.progress());
            }
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(layer);
    }

    private static void drawWrappingFlag(VertexConsumer buffer, MatrixStack matrices, Vec3d camera,
                                         Vec3d position, float yaw, float progress) {
        double radius = 1.05 * (1.0 - progress) + 0.015;
        double halfHeight = 0.86 * (1.0 - progress) + 0.01;
        double cellAngle = Math.PI * 2.0 / X_CELLS;
        double cellWidth = Math.max(0.018, radius * cellAngle * 1.04);
        double cellHeight = Math.max(0.018, halfHeight * 2.0 / Z_CELLS * 1.04);

        matrices.push();
        matrices.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
        // The creation banner makes two complete revolutions while wrapping inward around the player.
        float spinDegrees = progress * 720.0f;
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(-yaw + spinDegrees));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        for (int x = 0; x < X_CELLS; x++) {
            double angle = cellAngle * (x + 0.5);
            double px = Math.cos(angle) * radius;
            double pz = Math.sin(angle) * radius;
            for (int z = 0; z < Z_CELLS; z++) {
                int[] color = FlagFlightRenderer.pixelColor(x, z);
                double y = -halfHeight + (z + 0.5) * (halfHeight * 2.0 / Z_CELLS) + 0.9;
                float x1 = (float) (px - cellWidth * 0.5);
                float x2 = (float) (px + cellWidth * 0.5);
                float z1 = (float) (pz - cellWidth * 0.5);
                float z2 = (float) (pz + cellWidth * 0.5);
                float y1 = (float) (y - cellHeight * 0.5);
                float y2 = (float) (y + cellHeight * 0.5);
                Models.box(buffer, matrix, x1, y1, z1, x2, y2, z2,
                        color[0], color[1], color[2], 255, false);
            }
        }
        matrices.pop();
    }

    private static void drawFallingFlag(VertexConsumer buffer, MatrixStack matrices, Vec3d camera,
                                        Vec3d position, float yaw, float progress) {
        matrices.push();
        matrices.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
        matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        float width = 1.0f;
        float height = 1.5f;
        float cellX = width / X_CELLS;
        float cellZ = height / Z_CELLS;
        float flutter = (float) Math.sin(progress * Math.PI * 5.0) * 0.025f;
        for (int z = 0; z < Z_CELLS; z++) {
            float wave = (float) Math.sin(progress * 10.0 - z * 0.28) * (0.008f + z * 0.001f) + flutter;
            for (int x = 0; x < X_CELLS; x++) {
                int[] color = FlagFlightRenderer.pixelColor(x, z);
                float x1 = -width / 2f + x * cellX;
                float x2 = x1 + cellX + 0.002f;
                float z1 = -height / 2f + z * cellZ;
                float z2 = z1 + cellZ + 0.002f;
                Models.box(buffer, matrix, x1, wave - 0.008f, z1,
                        x2, wave + 0.008f, z2,
                        color[0], color[1], color[2], 255, false);
            }
        }
        matrices.pop();
    }

    private D4CCloneRenderer() {}
}
