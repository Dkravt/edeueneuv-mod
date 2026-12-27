package com.dksmp.edeueneuv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.particle.ParticleTypes;
import org.lwjgl.glfw.GLFW;

/** Лёгкое колесо выбора четырёх билдов в стиле чёрной дыры. */
public final class BuildWheelScreen extends Screen {
    private static final String[] NAMES = {"D4C", "Requiem", "Black Hole", "Non Limits"};
    // D4C: cyan/pink; Requiem: crimson/ultraviolet; Black Hole: monochrome; Non Limits: purple.
    private static final int[] COLORS = {0xFF43DDEB, 0xFFB52B58, 0xFFBFC5D0, 0xFF9B55F2};
    private static final int[] ACCENTS = {0xFFFF77C8, 0xFF8A43C7, 0xFF707783, 0xFFD1A0FF};
    private static final int OUTER_RADIUS = 92;
    private static final int INNER_RADIUS = 29;
    private int hovered = -1;
    private int renderedRadius = OUTER_RADIUS;
    private int renderedInnerRadius = INNER_RADIUS;

    public BuildWheelScreen() {
        super(Text.literal("EDEUENEUV — Build Selection"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Disable vanilla menu blur behind the wheel. */
    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Intentionally empty: no blur shader and no vanilla dim overlay.
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int w = this.width;
        int h = this.height;
        int cx = w / 2;
        int cy = h / 2;
        int radius = Math.min(OUTER_RADIUS, Math.max(54, Math.min(w, h) / 2 - 18));
        int inner = Math.max(20, radius * INNER_RADIUS / OUTER_RADIUS);
        renderedRadius = radius;
        renderedInnerRadius = inner;
        hovered = sectorAt(mouseX - cx, mouseY - cy, radius, inner);

        ctx.fill(0, 0, w, h, 0x78000000);

        // Кольцо рисуется горизонтальными полосами: минимум вызовов отрисовки, без текстур и размытия.
        for (int y = -radius; y <= radius; y++) {
            int outerX = (int) Math.sqrt(Math.max(0, radius * radius - y * y));
            int innerX = Math.abs(y) < inner ? (int) Math.sqrt(Math.max(0, inner * inner - y * y)) : 0;
            int py = cy + y;
            if (y < 0) {
                fillSegment(ctx, cx - outerX, py, cx - innerX, py + 1, 3, hovered == 3);
                fillSegment(ctx, cx + innerX, py, cx + outerX + 1, py + 1, 0, hovered == 0);
            } else {
                fillSegment(ctx, cx - outerX, py, cx - innerX, py + 1, 2, hovered == 2);
                fillSegment(ctx, cx + innerX, py, cx + outerX + 1, py + 1, 1, hovered == 1);
            }
        }

        // Контур чёрной дыры и центральная тёмная область.
        drawCircleOutline(ctx, cx, cy, radius, 0xFF08090D);
        drawCircleOutline(ctx, cx, cy, radius - 2, 0xFF242832);
        ctx.fill(cx - inner, cy - inner, cx + inner, cy + inner, 0xFF030407);
        drawCircle(ctx, cx, cy, inner, 0xFF555B66);
        drawCircle(ctx, cx, cy, inner - 2, 0xFF050609);

        if (hovered >= 0) {
            drawSectorOutline(ctx, cx, cy, inner + 3, radius - 3, hovered);
        }

        // Подписи секторов.
        drawLabel(ctx, 0, cx + radius / 2, cy - radius / 2);
        drawLabel(ctx, 1, cx + radius / 2, cy + radius / 2);
        drawLabel(ctx, 2, cx - radius / 2, cy + radius / 2);
        drawLabel(ctx, 3, cx - radius / 2, cy - radius / 2);

        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("EDEUENEUV"), cx, cy - 5, 0xFFE5E8EF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("BUILD"), cx, cy + 7, 0xFF777F8E);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Нажми на сектор • B — закрыть"), cx, cy + radius + 18, 0xFFB8BEC9);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void fillSegment(DrawContext ctx, int x1, int y, int x2, int y2, int index, boolean active) {
        if (x2 <= x1) return;
        int base = COLORS[index];
        int accent = ACCENTS[index];
        ctx.fill(x1, y, x2, y2, (active ? 0xB0000000 : 0x85000000) | (base & 0x00FFFFFF));
        int mid = (x1 + x2) / 2;
        if (mid > x1) ctx.fill(x1, y, mid, y2, (active ? 0x50000000 : 0x28000000) | (accent & 0x00FFFFFF));
    }

    private void drawLabel(DrawContext ctx, int index, int x, int y) {
        int color = index == hovered ? 0xFFFFFFFF : COLORS[index];
        String label = NAMES[index];
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(label), x, y - 4, color);
        if (EdeConfig.selectedBuild == index) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("●"), x, y + 7, 0xFFFFFFFF);
        }
    }

    private static int sectorAt(double dx, double dy, int radius, int inner) {
        double d2 = dx * dx + dy * dy;
        if (d2 < inner * inner || d2 > radius * radius) return -1;
        if (dy < 0) return dx >= 0 ? 0 : 3;
        return dx >= 0 ? 1 : 2;
    }

    private static void drawCircleOutline(DrawContext ctx, int cx, int cy, int r, int color) {
        for (int y = -r; y <= r; y++) {
            int x = (int) Math.sqrt(Math.max(0, r * r - y * y));
            ctx.fill(cx - x, cy + y, cx - x + 2, cy + y + 1, color);
            ctx.fill(cx + x - 1, cy + y, cx + x + 1, cy + y + 1, color);
        }
    }

    private static void drawCircle(DrawContext ctx, int cx, int cy, int r, int color) {
        for (int y = -r; y <= r; y++) {
            int x = (int) Math.sqrt(Math.max(0, r * r - y * y));
            ctx.fill(cx - x, cy + y, cx + x + 1, cy + y + 1, color);
        }
    }

    private static void drawSectorOutline(DrawContext ctx, int cx, int cy, int inner, int outer, int sector) {
        // Белые границы сектора и внешняя дуга; короткие отрезки дают пиксельный вид.
        double start = switch (sector) { case 0 -> -90; case 1 -> 0; case 2 -> 90; default -> 180; };
        for (int i = 0; i <= 90; i += 2) {
            double a = Math.toRadians(start + i);
            int x = cx + (int) Math.round(Math.cos(a) * outer);
            int y = cy + (int) Math.round(Math.sin(a) * outer);
            ctx.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
        }
        for (double a : new double[]{start, start + 90}) {
            double rad = Math.toRadians(a);
            for (int r = inner; r <= outer; r += 2) {
                int x = cx + (int) Math.round(Math.cos(rad) * r);
                int y = cy + (int) Math.round(Math.sin(rad) * r);
                ctx.fill(x, y, x + 2, y + 2, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_1) return super.mouseClicked(mouseX, mouseY, button);
        int index = sectorAt(mouseX - width / 2.0, mouseY - height / 2.0, renderedRadius, renderedInnerRadius);
        if (index >= 0) {
            EdeConfig.selectedBuild = index;
            EdeConfig.activeBuild = switch (index) { case 0 -> "d4c"; case 1 -> "requiem"; case 2 -> "black_hole"; default -> "non_limits"; };
            EdeConfig.save();
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                client.player.sendMessage(Text.literal("Выбран билд: " + NAMES[index]), true);
                if (client.world != null) {
                    for (int i = 0; i < 12; i++) {
                        double a = Math.PI * 2.0 * i / 12.0;
                        client.world.addParticle(ParticleTypes.END_ROD,
                                client.player.getX() + Math.cos(a) * 0.65,
                                client.player.getY() + 1.0,
                                client.player.getZ() + Math.sin(a) * 0.65,
                                0.0, 0.035, 0.0);
                    }
                }
            }
            closeWheel();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_B || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void closeWheel() {
        if (client != null) client.setScreen(null);
    }
}
