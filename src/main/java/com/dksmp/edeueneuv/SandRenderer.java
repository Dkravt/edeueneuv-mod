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

import java.util.ArrayDeque;

/** Рисует афтеримиджи Сандевистана (мои и окружающих) и имплант-позвоночник у тебя на спине. */
public final class SandRenderer {

    private static final Identifier WHITE = Identifier.of("edeueneuv", "textures/white.png");

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SandRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        boolean back = Sandevistan.active();
        if (Sandevistan.ownGhosts.isEmpty() && Sandevistan.otherTrails.isEmpty() && !back) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d cam = context.camera().getPos();
        int life = Sandevistan.GHOST_LIFE;

        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);
        VertexConsumer b = consumers.getBuffer(layer);

        // Мои афтеримиджи: цвета идут по кругу, поза и шаг повторяют мои
        for (Sandevistan.Ghost g : Sandevistan.ownGhosts) {
            float fade = 1f - g.age / (float) life;
            if (fade <= 0f) continue;
            int[] c = Sandevistan.COLORS[g.color % Sandevistan.COLORS.length];
            Models.drawPoseGhost(b, matrices, cam, g.pos, g.yaw, g.swing, g.pose, g.pitch,
                    c[0], c[1], c[2], alpha(0.46f * fade));
        }

        // Синие следы всех остальных вокруг
        for (ArrayDeque<Sandevistan.Ghost> trail : Sandevistan.otherTrails.values()) {
            for (Sandevistan.Ghost g : trail) {
                float fade = 1f - g.age / (float) Sandevistan.OTHER_LIFE;
                if (fade <= 0f) continue;
                drawOther(b, matrices, cam, g, alpha(0.36f * fade));
            }
        }

        // Имплант на спине (виден от третьего лица)
        ClientPlayerEntity player = client.player;
        if (back && player != null && !client.options.getPerspective().isFirstPerson()) {
            drawBackSpine(b, matrices, cam, player, client.getRenderTickCounter().getTickDelta(false));
        }

        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(layer);
        }
    }

    private static int alpha(float a) {
        return (int) (Math.max(0f, Math.min(1f, a)) * 255f);
    }

    /** Афтеримидж чужого моба/игрока: людей рисуем как человека, остальных как коробку. */
    private static void drawOther(VertexConsumer b, MatrixStack matrices, Vec3d cam, Sandevistan.Ghost g, int alpha) {
        int[] c = Sandevistan.OTHER_COLOR;
        if (g.height / g.width >= 2.0f) {
            Models.drawPoseGhost(b, matrices, cam, g.pos, g.yaw, g.swing, 0, 0f, g.height / 1.8f,
                    c[0], c[1], c[2], alpha);
        } else {
            matrices.push();
            matrices.translate(g.pos.x - cam.x, g.pos.y - cam.y, g.pos.z - cam.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-g.yaw));
            Matrix4f m = matrices.peek().getPositionMatrix();
            float hw = g.width / 2f;
            Models.box(b, m, -hw, 0f, -hw, hw, g.height, hw, c[0], c[1], c[2], alpha, false);
            matrices.pop();
        }
    }

    /**
     * Позвоночник-имплант: тонкие сегменты прижаты к спине вдоль позвоночника (от шеи до пояса),
     * на двух из них зелёные огоньки, как на картинке.
     */
    private static void drawBackSpine(VertexConsumer b, MatrixStack matrices, Vec3d cam,
                                      ClientPlayerEntity player, float delta) {
        Vec3d pos = player.getLerpedPos(delta);
        float yaw = MathHelper.lerpAngleDegrees(delta, player.prevBodyYaw, player.bodyYaw);

        matrices.push();
        matrices.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        Matrix4f m = matrices.peek().getPositionMatrix();

        float pulse = 0.75f + 0.25f * (float) Math.sin(System.nanoTime() / 1.5e8);
        // спина модели игрока находится на z = -0.117, сегменты наполовину врезаны в неё: сидят плотно
        for (int i = 0; i < 6; i++) {
            float yTop = 1.38f - i * 0.098f;
            float yBot = yTop - 0.080f;
            Models.box(b, m, -0.050f, yBot, -0.150f, 0.050f, yTop, -0.108f, 36, 66, 62, 255, false);
            if (i == 1 || i == 4) {
                // зелёный огонёк на сегменте
                Models.box(b, m, -0.026f, yBot + 0.022f, -0.158f, 0.026f, yTop - 0.022f, -0.140f,
                        (int) (120 * pulse), (int) (255 * pulse), (int) (110 * pulse), 255, true);
            }
        }
        matrices.pop();
    }

    private SandRenderer() {}
}
