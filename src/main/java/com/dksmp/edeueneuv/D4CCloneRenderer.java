package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Same pixel flag as Flag Flight: vertical orbit/inward pull on spawn, horizontal drop on removal. */
public final class D4CCloneRenderer {
    private static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    private static final int X_CELLS = 18;
    private static final int Z_CELLS = 27;
    private static final float CELL_X = 1.0f / X_CELLS;
    private static final float CELL_Z = 1.5f / Z_CELLS;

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
        double time = System.nanoTime() / 1.0e9;

        for (D4CCloneManager.FlagVisual flag : D4CCloneManager.getFlagVisuals()) {
            float progress = flag.progress();
            Vec3d position = flag.position();
            float scale;
            float yOffset;
            boolean vertical;
            float spin;
            if (flag.falling()) {
                vertical = false;
                scale = 1f;
                yOffset = 1.1f - 2.0f * progress;
                spin = 0f;
            } else {
                vertical = true;
                scale = 1f - 0.72f * progress;
                yOffset = 0.95f * (1f - progress);
                spin = progress * 1080f + (float) Math.sin(time * 7.0) * 8f;
            }
            drawFlag(buffer, matrices, camera, position.add(0, yOffset, 0), spin, scale, vertical, time);
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(layer);
    }

    private static void drawFlag(VertexConsumer buffer, MatrixStack matrices, Vec3d camera,
                                 Vec3d position, float spin, float scale,
                                 boolean vertical, double time) {
        matrices.push();
        matrices.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
        if (vertical) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
        matrices.scale(scale, scale, scale);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        for (int z = 0; z < Z_CELLS; z++) {
            float distance = z / (float) (Z_CELLS - 1);
            float wave = (float) Math.sin(time * 3.0 - z * 0.34) * (0.012f + distance * 0.035f);
            float flutter = (float) Math.sin(time * 1.8 - z * 0.19) * 0.012f;
            for (int x = 0; x < X_CELLS; x++) {
                int[] color = FlagFlightRenderer.pixelColor(x, z);
                float x1 = -0.5f + x * CELL_X;
                float x2 = x1 + CELL_X + 0.002f;
                float z1 = -0.05f - z * CELL_Z;
                float z2 = z1 - CELL_Z - 0.002f;
                float y = wave + flutter;
                Models.box(buffer, matrix, x1, y - 0.009f, z2,
                        x2, y + 0.009f, z1,
                        color[0], color[1], color[2], 255, false);
            }
        }
        matrices.pop();
    }

    private D4CCloneRenderer() {}
}
