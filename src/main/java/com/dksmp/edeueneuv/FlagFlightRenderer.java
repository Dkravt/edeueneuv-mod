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
 * На полотне — только песочные часы в чёрно-бордовой гамме, без глаза и древка.
 */
public final class FlagFlightRenderer {
    private static final Identifier WHITE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    // Полотно: около 1 блока в ширину и 1.5 блока в длину.
    private static final int X_CELLS = 18;
    private static final int Z_CELLS = 27;
    private static final float CELL_X = 1.0f / X_CELLS;
    private static final float CELL_Z = 1.5f / Z_CELLS;

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(FlagFlightRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        if (!FlagFlight.isActive() && FlagFlight.getDroppedFlagTicks() <= 0) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        Vec3d camera = context.camera().getPos();
        float delta = client.getRenderTickCounter().getTickDelta(false);
        Vec3d pos = FlagFlight.isActive() && player != null
                ? player.getLerpedPos(delta) : FlagFlight.getDroppedFlagPos();
        float yaw = FlagFlight.isActive() && player != null
                ? MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw)
                : FlagFlight.getDroppedFlagYaw();
        double time = System.nanoTime() / 1.0e9;

        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer buffer = consumers.getBuffer(layer);

        matrices.push();
        boolean dropped = !FlagFlight.isActive();
        matrices.translate(pos.x - camera.x, pos.y - camera.y + (dropped ? 0.035 : 1.05), pos.z - camera.z);
        if (dropped) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        Matrix4f m = matrices.peek().getPositionMatrix();

        // Полотно тянется горизонтально за игроком; волна идёт от крепления к свободному краю.
        for (int z = 0; z < Z_CELLS; z++) {
            float distance = z / (float) (Z_CELLS - 1);
            float wave = dropped ? 0f : (float) Math.sin(time * 3.0 - z * 0.34) * (0.012f + distance * 0.035f);
            float flutter = dropped ? 0f : (float) Math.sin(time * 1.8 - z * 0.19) * 0.012f;
            for (int x = 0; x < X_CELLS; x++) {
                int[] color = pixelColor(x, z);
                float x1 = -0.5f + x * CELL_X;
                float x2 = x1 + CELL_X + 0.002f;
                float z1 = -0.05f - z * CELL_Z;
                float z2 = z1 - CELL_Z - 0.002f;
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

    static int[] pixelColor(int x, int z) {
        if (x == 0 || x == X_CELLS - 1 || z == 0 || z == Z_CELLS - 1) {
            return new int[]{91, 5, 43};
        }
        if ((x + z * 2) % 11 == 0) return new int[]{48, 5, 30};

        int row = z - 3;
        int[] halfWidths = {6, 6, 5, 4, 3, 3, 4, 5, 6, 6};
        if (row >= 0 && row < halfWidths.length) {
            int center = 9;
            int dx = Math.abs(x - center);
            int half = halfWidths[row];
            if (dx <= half) {
                if (dx == half || row == 0 || row == halfWidths.length - 1) {
                    return new int[]{137, 8, 48};
                }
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
