package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Рисует в мире: обводку блока с переливами (жёлтый, чёрный, зелёный, тёмно-зелёный),
 * песочные часы с вечно текущим песком и призраков пройденного пути.
 */
public final class PointRenderer {

    private static final Identifier WHITE = Identifier.of("edeueneuv", "textures/white.png");

    /** Переливающиеся цвета обводки: чёрный → серый → белый → золотой. */
    private static final int[][] PALETTE = {
            {8, 8, 8},
            {125, 125, 125},
            {245, 245, 245},
            {235, 185, 55}
    };

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(PointRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (!ClientState.hasPoint && !ClientState.rewindShown) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;
        if (!client.world.getRegistryKey().getValue().toString().equals(ClientState.dimension)) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        Vec3d cam = context.camera().getPos();
        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer buffer = consumers.getBuffer(layer);
        double t = System.nanoTime() / 1.0e9;

        if (ClientState.hasPoint) {
            drawOutline(buffer, matrices, cam, ClientState.block, t);
            drawHourglass(buffer, matrices, cam, ClientState.block, t);
        }
        if (ClientState.rewindShown) {
            drawPath(buffer, matrices, cam, t);
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    // ===================== ОБВОДКА БЛОКА =====================

    private static int[] shimmer(double t, double offset) {
        double x = ((t * 0.9 + offset) % 4.0 + 4.0) % 4.0;
        int i = (int) x;
        double f = x - i;
        f = f * f * (3.0 - 2.0 * f);
        int[] a = PALETTE[i % 4];
        int[] b = PALETTE[(i + 1) % 4];
        return new int[]{
                (int) (a[0] + (b[0] - a[0]) * f),
                (int) (a[1] + (b[1] - a[1]) * f),
                (int) (a[2] + (b[2] - a[2]) * f)
        };
    }

    private static void drawOutline(VertexConsumer b, MatrixStack matrices, Vec3d cam, BlockPos bp, double t) {
        matrices.push();
        matrices.translate(bp.getX() - cam.x, bp.getY() - cam.y, bp.getZ() - cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        float lo = -0.015f;
        float hi = 1.015f;
        float th = 0.045f;
        int k = 0;
        for (int ix = 0; ix < 2; ix++) {
            for (int iz = 0; iz < 2; iz++) {
                float x0 = ix == 0 ? lo : hi - th;
                float z0 = iz == 0 ? lo : hi - th;
                int[] c = shimmer(t, k * 0.33);
                // вертикальное ребро
                Models.box(b, m, x0, lo, z0, x0 + th, hi, z0 + th, c[0], c[1], c[2], 255, true);
                k++;
            }
        }
        for (int iy = 0; iy < 2; iy++) {
            for (int iz = 0; iz < 2; iz++) {
                float y0 = iy == 0 ? lo : hi - th;
                float z0 = iz == 0 ? lo : hi - th;
                int[] c = shimmer(t, k * 0.33);
                // ребро вдоль X
                Models.box(b, m, lo, y0, z0, hi, y0 + th, z0 + th, c[0], c[1], c[2], 255, true);
                k++;
            }
        }
        for (int iy = 0; iy < 2; iy++) {
            for (int ix = 0; ix < 2; ix++) {
                float y0 = iy == 0 ? lo : hi - th;
                float x0 = ix == 0 ? lo : hi - th;
                int[] c = shimmer(t, k * 0.33);
                // ребро вдоль Z
                Models.box(b, m, x0, y0, lo, x0 + th, y0 + th, hi, c[0], c[1], c[2], 255, true);
                k++;
            }
        }
        // мягкое свечение сверху блока
        int[] glow = shimmer(t, 1.7);
        Models.box(b, m, 0f, 1.0f, 0f, 1f, 1.004f, 1f, glow[0], glow[1], glow[2], 70, true);

        matrices.pop();
    }

    // ===================== ПЕСОЧНЫЕ ЧАСЫ =====================

    /** Половина ширины нижней колбы на высоте y (широкая внизу, узкая у горлышка). */
    private static float glassLow(float y) {
        return 0.23f - 0.205f * ((y - 0.07f) / 0.53f);
    }

    /** Половина ширины верхней колбы на высоте y (узкая у горлышка, широкая вверху). */
    private static float glassUp(float y) {
        return 0.025f + 0.205f * ((y - 0.60f) / 0.53f);
    }

    private static void drawHourglass(VertexConsumer b, MatrixStack matrices, Vec3d cam, BlockPos bp, double t) {
        matrices.push();
        matrices.translate(bp.getX() + 0.5 - cam.x, bp.getY() + 1.0 - cam.y, bp.getZ() + 0.5 - cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        // деревянная рама: основание, крышка и четыре стойки
        Models.box(b, m, -0.30f, 0.00f, -0.30f, 0.30f, 0.07f, 0.30f, 135, 135, 135, 255, false);
        Models.box(b, m, -0.30f, 1.13f, -0.30f, 0.30f, 1.20f, 0.30f, 120, 78, 40, 255, false);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float cx = sx * 0.27f;
                float cz = sz * 0.27f;
                Models.box(b, m, cx - 0.025f, 0.07f, cz - 0.025f, cx + 0.025f, 1.13f, cz + 0.025f,
                        120, 78, 40, 255, false);
            }
        }

        // 12 секунд: 10 секунд песок течёт, 2 секунды часы переворачиваются и всё начинается заново
        double cycle = 12.0;
        double flow = 10.0;
        double ph = t % cycle;
        float level;
        float angle;
        if (ph < flow) {
            level = (float) (ph / flow);
            angle = 0f;
        } else {
            double f = (ph - flow) / (cycle - flow);
            f = f * f * (3.0 - 2.0 * f);
            level = 1f;
            angle = (float) (180.0 * f);
        }

        matrices.push();
        matrices.translate(0.0, 0.6, 0.0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
        matrices.translate(0.0, -0.6, 0.0);
        Matrix4f g = matrices.peek().getPositionMatrix();

        // стекло: нижняя и верхняя колбы
        int layers = 8;
        float lh = 0.53f / layers;
        for (int i = 0; i < layers; i++) {
            float y0 = 0.07f + i * lh;
            float hw = glassLow(y0 + lh / 2f);
            Models.box(b, g, -hw, y0, -hw, hw, y0 + lh, hw, 190, 225, 240, 55, false);
            float yu = 0.60f + i * lh;
            hw = glassUp(yu + lh / 2f);
            Models.box(b, g, -hw, yu, -hw, hw, yu + lh, hw, 190, 225, 240, 55, false);
        }

        // песок внизу растёт
        float lowH = level * 0.40f;
        for (float y = 0.09f; y < 0.09f + lowH; y += 0.03f) {
            float top = Math.min(y + 0.03f, 0.09f + lowH);
            float hw = Math.max(0.012f, glassLow(y + 0.015f) - 0.03f);
            Models.box(b, g, -hw, y, -hw, hw, top, hw, 235, 205, 120, 255, false);
        }
        // песок вверху убывает
        float upH = (1f - level) * 0.40f;
        for (float y = 0.60f; y < 0.60f + upH; y += 0.03f) {
            float top = Math.min(y + 0.03f, 0.60f + upH);
            float hw = Math.max(0.012f, glassUp(y + 0.015f) - 0.03f);
            Models.box(b, g, -hw, y, -hw, hw, top, hw, 235, 205, 120, 255, false);
        }
        // тонкая струйка через горлышко
        if (level > 0f && level < 1f) {
            Models.box(b, g, -0.01f, 0.09f + lowH, -0.01f, 0.01f, 0.60f, 0.01f, 235, 205, 120, 255, false);
        }

        matrices.pop();
        matrices.pop();
    }

    // ===================== ПУТЬ ПРИЗРАКАМИ =====================

    private static void drawPath(VertexConsumer b, MatrixStack matrices, Vec3d cam, double t) {
        List<ClientState.PathSample> path = ClientState.path;
        int show = Math.min(ClientState.showIndex, path.size());
        int from = Math.min(ClientState.pathStart, show);
        int span = show - from;
        if (span <= 0) return;

        int count = Math.min(40, span);
        float step = span / (float) count;
        int alpha = (int) ((0.30f + 0.08f * Math.sin(t * 5.0)) * 255f);
        for (int k = 0; k < count; k++) {
            int idx = Math.min(show - 1, from + (int) (k * step));
            ClientState.PathSample s = path.get(idx);
            // Призраки пути чередуются: серый, белый, серый, белый.
            boolean whiteGhost = (k & 1) == 1;
            int shade = whiteGhost ? 245 : 145;
            Models.drawGhost(b, matrices, cam, s.pos(), s.bodyYaw(), idx * 0.5f,
                    shade, shade, shade, alpha);
        }
    }

    private PointRenderer() {}
}
