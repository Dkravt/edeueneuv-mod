package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;

/** Pixelated crimson visual language shared by Time Stop and The World teleport. */
public final class TheWorldVisuals {
    private static final int[] FIRE = {
            0x090609, // black
            0x4A0715, // dark red
            0x790D2B, // burgundy
            0xC51D3C, // red
            0xE9A9B8, // pale pink
            0xFFF4F5  // near white
    };

    public static void drawTimeStop(DrawContext ctx, int width, int height, int ticks, float strength) {
        drawPixelFire(ctx, width, height, strength, ticks);
        int clockSize = Math.max(1, Math.min(5, EdeConfig.timeStopClockSize));
        int clockX = (width - 1) * EdeConfig.timeStopHudX / 1000;
        int clockY = (height - 1) * EdeConfig.timeStopHudY / 1000;
        drawClock(ctx, clockX, clockY, ticks, 0xFFF1B8C4, 0xFFC51D3C, clockSize);
        int phase = Math.floorMod(ticks, 120);
        if (phase >= 22 && phase <= 58) {
            float fade = Math.min(1f, Math.min((phase - 22) / 7f, (58 - phase) / 7f));
            if (phase >= 43 && phase <= 45) {
                drawClosedEye(ctx, width / 2, height - 66, 1, (int)(fade * strength * 145));
            } else {
                drawEye(ctx, width / 2, height - 66, 1, (int)(fade * strength * 165));
            }
        }
    }

    public static void drawTeleport(DrawContext ctx, int width, int height, int ticksLeft) {
        float strength = Math.max(0f, Math.min(1f, ticksLeft / 20f));
        int elapsed = 20 - ticksLeft;
        drawPixelFire(ctx, width, height, strength, elapsed * 3 + 19);

        int cx = width / 2;
        int cy = height / 2;
        int eyeY = height - 66;
        int eyeAlpha = (int)(strength * 155);
        if (elapsed >= 8 && elapsed <= 10) drawClosedEye(ctx, cx, eyeY, 1, eyeAlpha);
        else drawEye(ctx, cx, eyeY, 1, eyeAlpha);

        int clockAlpha = (int)(strength * 235);
        int clock = (clockAlpha << 24) | 0x790D2B;
        int accent = (clockAlpha << 24) | 0xE9A9B8;
        drawClock(ctx, cx, cy + 2, elapsed, clock, accent, 1);
    }

    /** Short, sparse pixel tongues with the full gradient inside each flame. */
    private static void drawPixelFire(DrawContext ctx, int w, int h, float strength, int tick) {
        if (strength <= 0f) return;
        final int cell = 4;
        final int segment = 12;
        float opacity = Math.min(1f, strength) * 0.48f;
        for (int x = 0; x < w; x += cell) {
            int i = x / segment;
            drawTongue(ctx, x, 0, true, flameReach(i, tick, 0), cell, opacity, tick, x, 0);
            drawTongue(ctx, x, h, false, flameReach(i, tick, 1), cell, opacity, tick, x, 1);
        }
        for (int y = 0; y < h; y += cell) {
            int i = y / segment;
            drawSideTongue(ctx, 0, y, true, flameReach(i, tick, 2), cell, opacity, tick, y, 2);
            drawSideTongue(ctx, w, y, false, flameReach(i, tick, 3), cell, opacity, tick, y, 3);
        }
    }

    private static int flameReach(int segment, int tick, int edge) {
        return 4 + Math.floorMod(segment * 37 + tick * (edge + 3) * 11 + edge * 53, 7) * 2;
    }

    private static void drawTongue(DrawContext ctx, int x, int edgeY, boolean fromTop,
                                   int reach, int cell, float opacity, int tick, int seed, int edge) {
        for (int d = 0; d < reach; d += cell) {
            int noise = Math.floorMod(seed * 13 + d * 17 + tick * 7 + edge * 31, 11);
            if (d > 0 && noise < 4) continue;
            int band = Math.min(5, d * 6 / Math.max(cell, reach));
            int alpha = (int)(opacity * (145 - band * 17));
            int color = (alpha << 24) | FIRE[band];
            int y = fromTop ? edgeY + d : edgeY - d - cell;
            ctx.fill(x, y, x + cell, y + cell, color);
        }
    }

    private static void drawSideTongue(DrawContext ctx, int edgeX, int y, boolean fromLeft,
                                       int reach, int cell, float opacity, int tick, int seed, int edge) {
        for (int d = 0; d < reach; d += cell) {
            int noise = Math.floorMod(seed * 19 + d * 23 + tick * 5 + edge * 29, 11);
            if (d > 0 && noise < 4) continue;
            int band = Math.min(5, d * 6 / Math.max(cell, reach));
            int alpha = (int)(opacity * (145 - band * 17));
            int color = (alpha << 24) | FIRE[band];
            int x = fromLeft ? edgeX + d : edgeX - d - cell;
            ctx.fill(x, y, x + cell, y + cell, color);
        }
    }

    private static void drawEye(DrawContext ctx, int cx, int cy, int scale, int alpha) {
        String[] pixels = {
                "....BBBBBBBBB....",
                "..BBRRRRRRRRRBB..",
                ".BRRWWWWWWWWWRRB.",
                "BRRWWWWIIIIWWWRRB",
                ".BRRWWWWIIIIWRRB.",
                "..BBRRRRRRRRRBB..",
                "....BBBBBBBBB...."
        };
        for (int y = 0; y < pixels.length; y++) {
            for (int x = 0; x < pixels[y].length(); x++) {
                char p = pixels[y].charAt(x);
                if (p == '.') continue;
                int rgb = switch (p) {
                    case 'B' -> 0x4A0715;
                    case 'R' -> 0xC51D3C;
                    case 'W' -> 0xF1C5CE;
                    case 'I' -> 0x17070D;
                    default -> 0xFFFFFF;
                };
                int color = (Math.max(0, Math.min(255, alpha)) << 24) | rgb;
                int px = cx - pixels[y].length() * scale / 2 + x * scale;
                int py = cy - pixels.length * scale / 2 + y * scale;
                ctx.fill(px, py, px + scale, py + scale, color);
            }
        }
    }

    private static void drawClosedEye(DrawContext ctx, int cx, int cy, int scale, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        int color = (a << 24) | 0xC51D3C;
        ctx.fill(cx - 9 * scale, cy, cx + 9 * scale, cy + scale, color);
        int highlight = ((a / 2) << 24) | 0xF1C5CE;
        ctx.fill(cx - 3 * scale, cy, cx + 3 * scale, cy + scale, highlight);
    }

    public static void drawClock(DrawContext ctx, int cx, int cy, int tick, int face, int accent, int scale) {
        int r = 9 * scale;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            int x = cx + (int)Math.round(Math.sin(a) * r);
            int y = cy - (int)Math.round(Math.cos(a) * r);
            ctx.fill(x - scale, y - scale, x + scale, y + scale, face);
        }
        ctx.fill(cx - scale, cy - scale, cx + scale, cy + scale, accent);
        drawHand(ctx, cx, cy, (tick % 20) * Math.PI / 10.0, 7 * scale, accent, scale);
        drawHand(ctx, cx, cy, (tick % 240) * Math.PI / 120.0, 5 * scale, face, scale);
    }

    private static void drawHand(DrawContext ctx, int cx, int cy, double angle, int length, int color, int scale) {
        int x2 = cx + (int)Math.round(Math.sin(angle) * length);
        int y2 = cy - (int)Math.round(Math.cos(angle) * length);
        int steps = Math.max(Math.abs(x2 - cx), Math.abs(y2 - cy));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0f : i / (float)steps;
            int x = Math.round(cx + (x2 - cx) * t);
            int y = Math.round(cy + (y2 - cy) * t);
            ctx.fill(x, y, x + scale, y + scale, color);
        }
    }

    private TheWorldVisuals() {}
}
