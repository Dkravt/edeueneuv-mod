package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Four-sector pixelated mode wheel. Selection is visual-only for now. */
public final class ModeWheelScreen extends Screen {
    private static final int PIXEL = 2;
    private static final int OUTER_RADIUS = 104;
    private static final int INNER_RADIUS = 27;
    private int selectedSector = -1;
    private int feedbackTicks = 0;

    public ModeWheelScreen() {
        super(Text.literal("EDEUENEUV — Mode Wheel"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int centerX() { return width / 2; }
    private int centerY() { return height / 2; }

    private int radius() {
        return Math.min(OUTER_RADIUS, Math.max(58, Math.min(width, height) / 2 - 34));
    }

    private int sectorAt(double mouseX, double mouseY) {
        double dx = mouseX - centerX();
        double dy = mouseY - centerY();
        double distance = Math.sqrt(dx * dx + dy * dy);
        int r = radius();
        if (distance < INNER_RADIUS * r / OUTER_RADIUS || distance > r) return -1;
        double angle = Math.atan2(dy, dx);
        if (angle < 0) angle += Math.PI * 2.0;
        return ((int) Math.floor((angle + Math.PI / 4.0) / (Math.PI / 2.0))) & 3;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // No blur or dark overlay: keep the world visible behind the wheel.
        int cx = centerX();
        int cy = centerY();
        int r = radius();
        int inner = INNER_RADIUS * r / OUTER_RADIUS;
        int hovered = sectorAt(mouseX, mouseY);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("E D E U E N E U V"), cx, cy - r - 18, 0xFFE5E5E8);

        for (int y = -r; y <= r; y += PIXEL) {
            for (int x = -r; x <= r; x += PIXEL) {
                double distance = Math.sqrt(x * x + y * y);
                if (distance < inner || distance > r) continue;
                int sector = sectorAt(cx + x + PIXEL / 2.0, cy + y + PIXEL / 2.0);
                if (sector < 0) continue;

                boolean highlighted = sector == hovered;
                boolean edge = highlighted && isSectorEdge(x, y, distance, r, inner, sector);
                int fill = highlighted ? 0xE02B252B
                        : ((sector & 1) == 0 ? 0xC9141218 : 0xC91D171D);
                context.fill(cx + x, cy + y, cx + x + PIXEL, cy + y + PIXEL,
                        edge ? 0xFFFFFFFF : fill);
            }
        }

        // Dark central eye / singularity, drawn in crisp square pixels.
        drawCenterBlackHole(context, cx, cy);

        if (feedbackTicks > 0) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("СИГНАЛ ПРИНЯТ"), cx, cy + r + 12, 0xFFFFE8EC);
            feedbackTicks--;
        } else {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("ВЫБЕРИ СЕКТОР"), cx, cy + r + 12, 0xFFB7B2BA);
        }
    }

    private boolean isSectorEdge(int x, int y, double distance, int r, int inner, int sector) {
        if (distance >= r - 2.5 || distance <= inner + 2.5) return true;
        double angle = Math.atan2(y, x);
        double center = sector * Math.PI / 2.0;
        double difference = angle - center;
        while (difference > Math.PI) difference -= Math.PI * 2.0;
        while (difference < -Math.PI) difference += Math.PI * 2.0;
        return Math.abs(Math.abs(difference) - Math.PI / 4.0) * distance <= 2.5;
    }

    private void drawCenterBlackHole(DrawContext context, int cx, int cy) {
        int[][] pixels = {
                {0,0,1,1,1,1,1,0,0},
                {0,1,2,2,2,2,2,1,0},
                {1,2,3,0,0,0,3,2,1},
                {1,2,0,0,0,0,0,2,1},
                {1,2,0,0,0,0,0,2,1},
                {1,2,3,0,0,0,3,2,1},
                {0,1,2,2,2,2,2,1,0},
                {0,0,1,1,1,1,1,0,0},
                {0,0,0,1,1,1,0,0,0}
        };
        int[] colors = {0x00000000, 0xFF4A0B18, 0xFF9E172B, 0xFF77777D};
        int scale = 3;
        int left = cx - pixels[0].length * scale / 2;
        int top = cy - pixels.length * scale / 2;
        for (int y = 0; y < pixels.length; y++) {
            for (int x = 0; x < pixels[y].length; x++) {
                int color = colors[pixels[y][x]];
                if ((color >>> 24) != 0) {
                    context.fill(left + x * scale, top + y * scale,
                            left + (x + 1) * scale, top + (y + 1) * scale, color);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int sector = sectorAt(mouseX, mouseY);
            if (sector >= 0) {
                selectedSector = sector;
                feedbackTicks = 35;
                // Placeholder only: do not change the active build or abilities yet.
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(null);
    }
}
