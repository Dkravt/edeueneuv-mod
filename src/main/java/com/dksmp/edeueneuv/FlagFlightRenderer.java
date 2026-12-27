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

/** Локальный белый флаг D4C с мягкой волной по полотну. */
public final class FlagFlightRenderer {
    private static final Identifier WHITE = Identifier.of("edeueneuv", "textures/white.png");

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
        matrices.translate(pos.x - camera.x, pos.y - camera.y + 0.72, pos.z - camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        Matrix4f m = matrices.peek().getPositionMatrix();

        // Тонкая тёмно-серая древка и маленький наконечник.
        Models.box(buffer, m, -0.34f, -0.03f, -0.205f, -0.315f, 0.78f, -0.185f,
                75, 78, 84, 255, false);
        Models.box(buffer, m, -0.365f, 0.72f, -0.22f, -0.29f, 0.80f, -0.17f,
                145, 148, 154, 255, false);

        // Шесть секций позволяют полотну изгибаться, не превращая его в жёсткую плоскость.
        for (int i = 0; i < 6; i++) {
            float x1 = -0.315f + i * 0.102f;
            float x2 = x1 + 0.108f;
            float wave1 = (float) Math.sin(time * 3.0 - i * 0.62) * (0.018f + i * 0.006f);
            float wave2 = (float) Math.sin(time * 3.0 - (i + 1) * 0.62) * (0.018f + (i + 1) * 0.006f);
            float sway = (float) Math.sin(time * 1.6) * 0.018f;
            float z1 = -0.18f + wave1 + sway;
            float z2 = -0.18f + wave2 + sway;
            int shade = 238 - i * 2;
            Models.box(buffer, m, x1, 0.23f + wave1 * 0.35f, z1 - 0.008f,
                    x2, 0.73f + wave2 * 0.35f, z2 + 0.008f,
                    shade, shade, shade, 255, false);
        }
        matrices.pop();

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    private FlagFlightRenderer() {}
}
