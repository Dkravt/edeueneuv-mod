package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Горизонтально летящее пиксельное полотнище D4C.
 * Рисунок повторяет мотив R3: тёмный фон, бордовая окантовка,
 * чёрный круг и красные песочные часы в центре.
 */
public final class FlagFlightRenderer {
    private static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    private static final int X_CELLS = 10;
    private static final int Z_CELLS = 12;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(FlagFlightRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (!FlagFlight.isActive()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (player == null || consumers == null || matrices == null) return;

        Vec3d camera = context.camera().getPos();
        float delta = client.getRenderTickCounter().getTickDelta(false);
        Vec3d pos = player.getLerpedPos(delta);
        float yaw = MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);
        double time = System.nanoTime() / 1.0e9;

        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer buffer = consumers.getBuffer(layer);

        matrices.push();
        matrices.translate(pos.x - camera.x, pos.y - camera.y + 1.05, pos.z - camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        Matrix4f m = matrices.peek().getPositionMatrix();

        // Полотно лежит горизонтально и тянется за игроком; вертикальной древки нет.
        for (int z = 0; z < Z_CELLS; z++) {
            float wave = (float) Math.sin(time * 3.2 - z * 0.48) * (0.018f + z * 0.0025f);
            float flutter = (float) Math.sin(time * 1.7 - z * 0.24) * 0.012f;
            for (int x = 0; x < X_CELLS; x++) {
                int[] color = pixelColor(x, z);
                float x1 = -0.48f + x * 0.096f;
                float x2 = x1 + 0.099f;
                float z1 = -0.62f - z * 0.078f;
                float z2 = z1 - 0.082f;
                float y = wave + flutter;
                Models.box(buffer, m, x1, y - 0.012f, z2,
                        x2, y + 0.012f, z1,
                        color[0], color[1], color[2], 255, false);
            }
        }

        matrices.pop();
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    private static int[] pixelColor(int x, int z) {
        int cx = 4;
        int cz = 5;
        int dx = x - cx;
        int dz = z - cz;
        int radius = dx * dx + dz * dz;

        // Тёмный сливово-бордовый фон с пиксельной рамкой.
        if (x == 0 || x == X_CELLS - 1 || z == 0 || z == Z_CELLS - 1) {
            return new int[]{112, 8, 55};
        }
        if (radius <= 12) {
            // Чёрное ядро с тонкой красной окружностью.
            if (radius >= 9) return new int[]{126, 8, 48};
            // Пиксельные песочные часы внутри ядра.
            if ((x == 4 && z >= 3 && z <= 8)
                    || (x == 5 && z >= 3 && z <= 8)
                    || (z == 3 && x >= 3 && x <= 6)
                    || (z == 8 && x >= 3 && x <= 6)
                    || (z == 4 && (x == 3 || x == 6))
                    || (z == 7 && (x == 3 || x == 6))) {
                return new int[]{145, 12, 25};
            }
            return new int[]{5, 3, 9};
        }
        if ((x + z) % 4 == 0) return new int[]{54, 7, 35};
        return new int[]{30, 5, 25};
    }

    private FlagFlightRenderer() {}
}