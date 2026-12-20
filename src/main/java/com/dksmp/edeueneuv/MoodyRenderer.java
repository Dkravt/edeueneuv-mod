package com.dksmp.edeueneuv;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class MoodyRenderer {
    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(MoodyRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || context.matrixStack() == null || context.consumers() == null) return;
        MoodyBlues.Sample sample = MoodyBlues.currentSample();
        Entity target = MoodyBlues.recordingTarget();
        if (sample == null && target == null) return;

        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider providers = context.consumers();
        RenderLayer lines = RenderLayer.getLines();
        VertexConsumer buffer = providers.getBuffer(lines);
        Vec3d camera = context.camera().getPos();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);
        try {
            if (target != null) {
                int phase = (int) (System.currentTimeMillis() / 55L % 6L);
                float[][] colors = {{0.95f,0.2f,0.55f},{0.55f,0.25f,0.95f},{0.15f,0.65f,1f},
                        {0.15f,0.95f,0.75f},{0.95f,0.8f,0.2f},{1f,0.3f,0.3f}};
                float[] c = colors[phase];
                WorldRenderer.drawBox(matrices, buffer, target.getBoundingBox().expand(0.08),
                        c[0], c[1], c[2], 0.95f);
            }
            if (sample != null && MoodyBlues.hasReplay()) {
                drawGhost(matrices, buffer, sample);
                for (MoodyBlues.BlockEvent event : MoodyBlues.visibleBlockEvents()) {
                    Box box = new Box(event.pos());
                    WorldRenderer.drawBox(matrices, buffer, box.expand(0.035),
                            0.72f, 0.08f, 0.22f, 0.9f);
                }
            }
        } finally {
            matrices.pop();
        }
        if (providers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(lines);
        }
    }

    private static void drawGhost(MatrixStack matrices, VertexConsumer buffer, MoodyBlues.Sample s) {
        double x=s.pos().x, y=s.pos().y, z=s.pos().z;
        double phase = MoodyBlues.tickForRenderer() * 0.22;
        double swing = s.sprinting() ? Math.sin(phase) * 0.13 : 0.0;
        float r=0.62f, g=0.62f, b=0.66f, a=0.72f;
        WorldRenderer.drawBox(matrices, buffer, new Box(x-0.18,y+1.48,z-0.18,x+0.18,y+1.84,z+0.18),r,g,b,a);
        WorldRenderer.drawBox(matrices, buffer, new Box(x-0.27,y+0.78,z-0.14,x+0.27,y+1.48,z+0.14),r,g,b,a);
        WorldRenderer.drawBox(matrices, buffer, new Box(x-0.42,y+0.82+ swing,z-0.12,x-0.27,y+1.42+ swing,z+0.12),r,g,b,a);
        WorldRenderer.drawBox(matrices, buffer, new Box(x+0.27,y+0.82- swing,z-0.12,x+0.42,y+1.42- swing,z+0.12),r,g,b,a);
        WorldRenderer.drawBox(matrices, buffer, new Box(x-0.23,y+0.05- swing,z-0.12,x-0.04,y+0.78- swing,z+0.12),r,g,b,a);
        WorldRenderer.drawBox(matrices, buffer, new Box(x+0.04,y+0.05+ swing,z-0.12,x+0.23,y+0.78+ swing,z+0.12),r,g,b,a);
    }

    private MoodyRenderer() {}
}
