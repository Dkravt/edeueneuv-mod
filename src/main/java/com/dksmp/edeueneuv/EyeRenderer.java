package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Рисует обломки стрелы; сам глаз скрыт, чтобы не закрывать центр обзора. */
public final class EyeRenderer {
    private static final Identifier WHITE = Identifier.of("edeueneuv", "textures/white.png");

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(EyeRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (EyeArrow.debris.isEmpty()) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        Vec3d cam = context.camera().getPos();
        RenderLayer whiteLayer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer b = consumers.getBuffer(whiteLayer);

        for (EyeArrow.Debris d : EyeArrow.debris) {
            drawDebris(b, matrices, cam, d);
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(whiteLayer);
        }
    }

    private static void drawDebris(VertexConsumer b, MatrixStack matrices, Vec3d cam, EyeArrow.Debris d) {
        int alpha = (int) (Math.max(0f, 1f - d.age / 30f) * 255f);
        if (alpha <= 0) return;
        matrices.push();
        matrices.translate(d.pos.x - cam.x, d.pos.y - cam.y, d.pos.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(d.rotY));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(d.rotX));
        Matrix4f m = matrices.peek().getPositionMatrix();
        Models.box(b, m, -0.02f, -0.02f, -0.15f, 0.02f, 0.02f, 0.15f, 60, 190, 90, alpha, false);
        matrices.pop();
    }

    private EyeRenderer() {}
}