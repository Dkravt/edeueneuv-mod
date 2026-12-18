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
    private static final int[][] TRAIL_COLORS = {
            {35, 245, 75},
            {20, 235, 220},
            {35, 105, 255},
            {135, 45, 245},
            {245, 65, 205},
            {255, 45, 55}
    };

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SandRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        boolean back = Sandevistan.active() && EdeConfig.showSandevistanModel;
        if (Sandevistan.ownGhosts.isEmpty() && Sandevistan.otherTrails.isEmpty() && !back) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        Vec3d cam = context.camera().getPos();
        int life = Sandevistan.GHOST_LIFE;

        RenderLayer layer = RenderLayer.getEntityTranslucent(WHITE);

        // Мои афтеримиджи: непрерывный градиент от зелёного у игрока к красному в хвосте.
        // Старые копии плавно исчезают, а пониженная альфа не даёт слоям стать непрозрачной массой.
        int totalTrailGhosts = 0;
        for (Sandevistan.Ghost ghost : Sandevistan.ownGhosts) {
            if (!ghost.dodgeGhost) totalTrailGhosts++;
        }
        int trailIndex = 0;
        for (Sandevistan.Ghost g : Sandevistan.ownGhosts) {
            int ghostLife = g.dodgeGhost ? 24 : life;
            // В Blink копии стоят на своих координатах и не исчезают все 30 секунд режима.
            float fade;
            if (Sandevistan.blinkActive && !g.dodgeGhost) {
                fade = 1.0f;
            } else {
                float remaining = Math.max(0f, 1f - g.age / (float) ghostLife);
                fade = remaining * remaining * (3f - 2f * remaining);
            }
            if (fade > 0f) {
                int red;
                int green;
                int blue;
                float opacity;
                if (!g.dodgeGhost) {
                    float alongTrail = totalTrailGhosts <= 1 ? 0f
                            : 1f - trailIndex / (float) (totalTrailGhosts - 1);
                    int rgb = trailColor(alongTrail);
                    red = (rgb >> 16) & 0xFF;
                    green = (rgb >> 8) & 0xFF;
                    blue = rgb & 0xFF;
                    opacity = 0.24f * fade;
                } else {
                    // Сохраняем прежнюю палитру и длительность отдельных призраков пассивного уклонения.
                    int[] c = Sandevistan.COLORS[g.color % Sandevistan.COLORS.length];
                    red = c[0];
                    green = c[1];
                    blue = c[2];
                    opacity = 0.46f * fade;
                }
                GhostPlayerRenderer.render(client, playerForGhost(client), matrices, consumers, cam, g,
                        red, green, blue, opacity, client.getRenderTickCounter().getTickDelta(false));
            }
            if (!g.dodgeGhost) trailIndex++;
        }

        // PlayerEntityRenderer переключает внутренние буферы Immediate между RenderLayer.
        // Поэтому буфер для геометрических следов нужно получать только после рендера фантомов:
        // ранее полученный VertexConsumer уже может ссылаться на завершённый builder (Not building!).
        VertexConsumer b = consumers.getBuffer(layer);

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
            immediate.draw();
        }
    }

    private static ClientPlayerEntity playerForGhost(MinecraftClient client) {
        return client.player;
    }

    /** Плавная палитра шлейфа: зелёный → голубой → синий → фиолетовый → розовый → красный. */
    private static int trailColor(float progress) {
        float scaled = MathHelper.clamp(progress, 0f, 1f) * (TRAIL_COLORS.length - 1);
        int segment = Math.min(TRAIL_COLORS.length - 2, (int) scaled);
        float blend = scaled - segment;
        // Smoothstep убирает линейные переломы между цветовыми участками.
        blend = blend * blend * (3f - 2f * blend);

        int[] from = TRAIL_COLORS[segment];
        int[] to = TRAIL_COLORS[segment + 1];
        int red = Math.round(from[0] + (to[0] - from[0]) * blend);
        int green = Math.round(from[1] + (to[1] - from[1]) * blend);
        int blue = Math.round(from[2] + (to[2] - from[2]) * blend);
        return (red << 16) | (green << 8) | blue;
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
        // При плавании корпус игрока лежит горизонтально: поворачиваем имплант
        // вокруг центра торса, чтобы он оставался на спине, а не торчал вертикально.
        if (player.getPose() == net.minecraft.entity.EntityPose.SWIMMING
                || player.getPose() == net.minecraft.entity.EntityPose.FALL_FLYING) {
            matrices.translate(0.0, 0.92, 0.0);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f + player.getPitch()));
            matrices.translate(0.0, -0.92, 0.0);
        }
        Matrix4f m = matrices.peek().getPositionMatrix();

        float pulse = 0.75f + 0.25f * (float) Math.sin(System.nanoTime() / 1.5e8);
        // Объёмный модуль по центру спины: передние грани выступают, задняя сторона закрыта тёмным корпусом.
        // Координаты привязаны к телу игрока, поэтому конструкция следует за поворотом корпуса.
        Models.box(b, m, -0.066f, 0.76f, -0.145f, 0.066f, 1.43f, -0.112f, 12, 18, 18, 255, false);
        for (int i = 0; i < 7; i++) {
            float yTop = 1.40f - i * 0.092f;
            float yBot = yTop - 0.072f;
            // отдельные металлические пластины и боковые выступы
            Models.box(b, m, -0.052f, yBot, -0.166f, 0.052f, yTop, -0.112f, 42, 54, 53, 255, false);
            Models.box(b, m, -0.074f, yBot + 0.012f, -0.145f, -0.050f, yTop - 0.012f, -0.116f, 24, 34, 33, 255, false);
            Models.box(b, m, 0.050f, yBot + 0.012f, -0.145f, 0.074f, yTop - 0.012f, -0.116f, 24, 34, 33, 255, false);
            if (i == 1 || i == 3 || i == 5) {
                Models.box(b, m, -0.030f, yBot + 0.020f, -0.173f, 0.030f, yTop - 0.020f, -0.163f,
                        (int)(100 * pulse), (int)(255 * pulse), (int)(105 * pulse), 255, true);
            }
        }
        matrices.pop();
    }

    private SandRenderer() {}
}
