package com.dksmp.edeueneuv;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Простые фигуры из цветных прямоугольников: коробки и призрак-человек. */
public final class Models {

    /** Размер одного пикселя модели игрока в блоках. */
    private static final float PX = 0.9375f / 16f;

    /** Коробка. flat = без затенения граней (для светящихся линий). */
    public static void box(VertexConsumer b, Matrix4f m, float x1, float y1, float z1,
                           float x2, float y2, float z2, int r, int g, int bl, int alpha, boolean flat) {
        float front = flat ? 1f : 0.88f;
        float back = flat ? 1f : 0.70f;
        float side = flat ? 1f : 0.78f;
        float top = 1f;
        float bottom = flat ? 1f : 0.55f;
        face(b, m, x1, y2, z2, x1, y1, z2, x2, y1, z2, x2, y2, z2, front, r, g, bl, alpha);
        face(b, m, x2, y2, z1, x2, y1, z1, x1, y1, z1, x1, y2, z1, back, r, g, bl, alpha);
        face(b, m, x1, y2, z1, x1, y1, z1, x1, y1, z2, x1, y2, z2, side, r, g, bl, alpha);
        face(b, m, x2, y2, z2, x2, y1, z2, x2, y1, z1, x2, y2, z1, side, r, g, bl, alpha);
        face(b, m, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, top, r, g, bl, alpha);
        face(b, m, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, bottom, r, g, bl, alpha);
    }

    private static void face(VertexConsumer b, Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float shade, int r, int g, int bl, int alpha) {
        int rr = Math.min(255, (int) (r * shade));
        int gg = Math.min(255, (int) (g * shade));
        int bb = Math.min(255, (int) (bl * shade));
        vertex(b, m, ax, ay, az, 0f, 0f, rr, gg, bb, alpha);
        vertex(b, m, bx, by, bz, 0f, 1f, rr, gg, bb, alpha);
        vertex(b, m, cx, cy, cz, 1f, 1f, rr, gg, bb, alpha);
        vertex(b, m, dx, dy, dz, 1f, 0f, rr, gg, bb, alpha);
    }

    private static void vertex(VertexConsumer b, Matrix4f m, float x, float y, float z, float u, float v,
                               int r, int g, int bl, int alpha) {
        b.vertex(m, x, y, z)
                .color(r, g, bl, Math.max(0, Math.min(255, alpha)))
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                .normal(0f, 1f, 0f);
    }

    /** Полупрозрачный призрак человека (как в мире у модели игрока), бежит: руки и ноги в противофазе. */
    public static void drawGhost(VertexConsumer b, MatrixStack matrices, Vec3d cam, Vec3d pos,
                                 float bodyYaw, float phase, int r, int g, int bl, int alpha) {
        drawGhostScaled(b, matrices, cam, pos, bodyYaw, phase, 1f, r, g, bl, alpha);
    }

    /** Тот же призрак, но можно изменить размер (для мобов выше или ниже игрока). */
    public static void drawGhostScaled(VertexConsumer b, MatrixStack matrices, Vec3d cam, Vec3d pos,
                                       float bodyYaw, float phase, float scale,
                                       int r, int g, int bl, int alpha) {
        matrices.push();
        matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        if (scale != 1f) {
            matrices.scale(scale, scale, scale);
        }

        float swing = (float) Math.sin(phase * 0.9f) * 38f;
        limb(b, matrices, 0f, 24f, 0f, -4f, 0f, -4f, 4f, 8f, 4f, r, g, bl, alpha);          // голова
        limb(b, matrices, 0f, 12f, 0f, -4f, 0f, -2f, 4f, 12f, 2f, r, g, bl, alpha);          // туловище
        limb(b, matrices, -6f, 22f, swing, -2f, -10f, -2f, 2f, 2f, 2f, r, g, bl, alpha);     // рука
        limb(b, matrices, 6f, 22f, -swing, -2f, -10f, -2f, 2f, 2f, 2f, r, g, bl, alpha);     // рука
        limb(b, matrices, -2f, 12f, -swing, -2f, -12f, -2f, 2f, 0f, 2f, r, g, bl, alpha);    // нога
        limb(b, matrices, 2f, 12f, swing, -2f, -12f, -2f, 2f, 0f, 2f, r, g, bl, alpha);      // нога

        matrices.pop();
    }

    /**
     * Призрак игрока в той же позе, что была у тебя: стоит или бежит (pose 0), пригнулся (1) или лежит
     * горизонтально, как при плавании, ползании и полёте на элитрах (2). swing = размах рук и ног в градусах.
     */
    public static void drawPoseGhost(VertexConsumer b, MatrixStack matrices, Vec3d cam, Vec3d pos,
                                     float bodyYaw, float swing, int pose, float pitch,
                                     int r, int g, int bl, int alpha) {
        drawPoseGhost(b, matrices, cam, pos, bodyYaw, swing, pose, pitch, 1f, r, g, bl, alpha);
    }

    /** То же, но с размером (для мобов выше или ниже игрока). */
    public static void drawPoseGhost(VertexConsumer b, MatrixStack matrices, Vec3d cam, Vec3d pos,
                                     float bodyYaw, float swing, int pose, float pitch, float scale,
                                     int r, int g, int bl, int alpha) {
        matrices.push();
        matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
        if (scale != 1f) {
            matrices.scale(scale, scale, scale);
        }

        if (pose == 2) {
            // горизонтально: голова вперёд, наклон по взгляду
            matrices.translate(0.0, 0.3, 0.0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f + pitch));
            matrices.translate(0.0, -1.0, 0.0);
        } else if (pose == 1) {
            // пригнулся: корпус наклонён вперёд и чуть ниже
            matrices.translate(0.0, -0.08, 0.0);
            matrices.translate(0.0, 0.70, 0.0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(26f));
            matrices.translate(0.0, -0.70, 0.0);
        }

        limb(b, matrices, 0f, 24f, 0f, -4f, 0f, -4f, 4f, 8f, 4f, r, g, bl, alpha);          // голова
        limb(b, matrices, 0f, 12f, 0f, -4f, 0f, -2f, 4f, 12f, 2f, r, g, bl, alpha);          // туловище
        limb(b, matrices, -6f, 22f, swing, -2f, -10f, -2f, 2f, 2f, 2f, r, g, bl, alpha);     // рука
        limb(b, matrices, 6f, 22f, -swing, -2f, -10f, -2f, 2f, 2f, 2f, r, g, bl, alpha);     // рука
        limb(b, matrices, -2f, 12f, -swing, -2f, -12f, -2f, 2f, 0f, 2f, r, g, bl, alpha);    // нога
        limb(b, matrices, 2f, 12f, swing, -2f, -12f, -2f, 2f, 0f, 2f, r, g, bl, alpha);      // нога

        matrices.pop();
    }

    private static void limb(VertexConsumer b, MatrixStack matrices, float pivotX, float pivotY, float angle,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             int r, int g, int bl, int alpha) {
        matrices.push();
        matrices.translate(pivotX * PX, pivotY * PX, 0.0);
        if (angle != 0f) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
        }
        Matrix4f m = matrices.peek().getPositionMatrix();
        box(b, m, x1 * PX, y1 * PX, z1 * PX, x2 * PX, y2 * PX, z2 * PX, r, g, bl, alpha, false);
        matrices.pop();
    }

    private Models() {}
}
