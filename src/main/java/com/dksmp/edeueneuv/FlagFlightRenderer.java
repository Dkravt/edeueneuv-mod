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
 * Горизонтальное летающее полотнище D4C.
 * На полотне — только песочные часы в чёрно-бордовой гамме R3, без глаза и древка.
 */
public final class FlagFlightRenderer {
    private static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    // 20 x 15 ячеек: примерно 2 x 1.5 блока.
    private static final int X_CELLS = 20;
    private static final int Z_CELLS = 15;
    private static final float CELL = 0.1f;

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

        // Полотно шириной 2 блока и длиной 1.5 блока тянется горизонтально за игроком.
        // Волна идёт от крепления к свободному краю, без вращения всей конструкции.
        for (int z = 0; z < Z_CELLS; z++) {
            float distance = z / (float) (Z_CELLS - 1);
            float wave = (float) Math.sin(time * 3.0 - z * 0.34) * (0.012f + distance * 0.035f);
            float flutter = (float) Math.sin(time * 1.8 - z * 0.19) * 0.012f;
            for (int x = 0; x < X_CELLS; x++) {
                int[] color = pixelColor(x, z);
                float x1 = -1.0f + x * CELL;
                float x2 = x1 + CELL + 0.002f;
                float z1 = -0.05f - z * CELL;
                float z2 = z1 - CELL - 0.002f;
                float y = wave + flutter;
                Models.box(buffer, m, x1, y - 0.009f, z2,
                        x2, y + 0.009f, z1,
                        color[0], color[1], color[2], 255, false);
            }
        }

        matrices.pop();
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    private static int[] pixelColor(int x, int z) {
        // Основа полотна: почти чёрный сливовый цвет с тёмно-бордовыми переливами.
        if (x == 0 || x == X_CELLS - 1 || z == 0 || z == Z_CELLS - 1) {
            return new int[]{91, 5, 43};
        }
        if ((x + z * 2) % 11 == 0) return new int[]{48, 5, 30};

        // Пиксельный силуэт песочных часов: без глаза, круга или других символов.
        int row = z - 2;
        int[] halfWidths = {7, 6, 5, 4, 3, 3, 4, 5, 6, 7};
        if (row >= 0 && row < halfWidths.length) {
            int center = 10;
            int dx = Math.abs(x - center);
            int half = halfWidths[row];
            if (dx <= half) {
                // Бордовая рамка стекла.
                if (dx == half || row == 0 || row == halfWidths.length - 1) {
                    return new int[]{137, 8, 48};
                }
                // Красный песок и тонкая струйка в перетяжке.
                if ((row <= 2 && dx <= 1) || (row >= 7 && dx <= 2)
                        || (row >= 4 && row <= 5 && dx == 0)) {
                    return new int[]{190, 18, 42};
                }
                return new int[]{5, 3, 10};
            }
        }
        return new int[]{25, 4, 22};
    }

    private FlagFlightRenderer() {}
}
