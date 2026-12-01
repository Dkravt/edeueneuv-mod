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

/** Рисует зелёную стрелу, её обломки и светящийся глаз (видит только владелец мода). */
public final class EyeRenderer {

    private static final Identifier WHITE = Identifier.of("edeueneuv", "textures/white.png");
    private static final Identifier GLOW = Identifier.of("edeueneuv", "textures/glow_green.png");

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(EyeRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (!EyeArrow.flying && EyeArrow.debris.isEmpty()) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d cam = context.camera().getPos();
        float delta = client.getRenderTickCounter().getTickDelta(false);

        RenderLayer whiteLayer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer b = consumers.getBuffer(whiteLayer);

        Vec3d eye = null;
        boolean eyeVisible = false;
        if (EyeArrow.flying) {
            eye = EyeArrow.prevPos.lerp(EyeArrow.pos, delta);
            double t = Math.min(1.0, (EyeArrow.age + delta) / EyeArrow.CAM_BLEND_TICKS);
            eyeVisible = t < 0.97; // когда камера уже в глазу, его самого не видно
            if (eyeVisible) {
                drawArrow(b, matrices, cam, eye, EyeArrow.age < EyeArrow.SHAFT_BREAK_TICK);
            }
        }

        for (EyeArrow.Debris d : EyeArrow.debris) {
            drawDebris(b, matrices, cam, d);
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(whiteLayer);
        }

        if (eyeVisible) {
            drawGlow(context, consumers, matrices, cam, eye);
        }
    }

    /** Стрела (пока цело древко) или только шар-глаз. Локальная ось Z смотрит по полёту. */
    private static void drawArrow(VertexConsumer b, MatrixStack matrices, Vec3d cam, Vec3d at, boolean withShaft) {
        Vec3d h = EyeArrow.heading;
        float yaw = (float) Math.toDegrees(Math.atan2(h.x, h.z));
        float pitch = (float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, h.y))));

        matrices.push();
        matrices.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        Matrix4f m = matrices.peek().getPositionMatrix();

        if (withShaft) {
            Models.box(b, m, -0.02f, -0.02f, -0.90f, 0.02f, 0.02f, 0.0f, 60, 190, 90, 255, false);   // древко
            Models.box(b, m, -0.10f, -0.01f, -0.90f, 0.10f, 0.01f, -0.70f, 25, 120, 55, 255, false); // оперение
            Models.box(b, m, -0.01f, -0.10f, -0.90f, 0.01f, 0.10f, -0.70f, 25, 120, 55, 255, false);
        }
        // шар-наконечник: три пересекающиеся коробки
        Models.box(b, m, -0.09f, -0.09f, -0.05f, 0.09f, 0.09f, 0.13f, 120, 255, 150, 255, true);
        Models.box(b, m, -0.11f, -0.06f, -0.03f, 0.11f, 0.06f, 0.11f, 120, 255, 150, 255, true);
        Models.box(b, m, -0.06f, -0.11f, -0.03f, 0.06f, 0.11f, 0.11f, 120, 255, 150, 255, true);

        matrices.pop();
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

    /** Мягкое зелёное свечение вокруг глаза (всегда повёрнуто к камере). */
    private static void drawGlow(WorldRenderContext context, VertexConsumerProvider consumers,
                                 MatrixStack matrices, Vec3d cam, Vec3d at) {
        RenderLayer layer = RenderLayer.getEntityTranslucent(GLOW);
        VertexConsumer b = consumers.getBuffer(layer);

        matrices.push();
        matrices.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        matrices.multiply(context.camera().getRotation());
        Matrix4f m = matrices.peek().getPositionMatrix();

        float pulse = 0.9f + 0.1f * (float) Math.sin(System.nanoTime() / 1.0e8);
        float s = 0.55f * pulse;
        int a = 210;
        glowVertex(b, m, -s, s, 0f, 0f, a);
        glowVertex(b, m, -s, -s, 0f, 1f, a);
        glowVertex(b, m, s, -s, 1f, 1f, a);
        glowVertex(b, m, s, s, 1f, 0f, a);
        matrices.pop();

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    private static void glowVertex(VertexConsumer b, Matrix4f m, float x, float y, float u, float v, int alpha) {
        b.vertex(m, x, y, 0f)
                .color(255, 255, 255, alpha)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(0f, 0f, 1f);
    }

    private EyeRenderer() {}
}
