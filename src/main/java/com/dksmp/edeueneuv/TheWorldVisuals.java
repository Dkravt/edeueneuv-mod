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
        int phase = Math.floorMod(ticks, 120);
        if (phase >= 22 && phase <= 58) {
            float fade = Math.min(1f, Math.min((phase - 22) / 7f, (58 - phase) / 7f));
            if (phase >= 43 && phase <= 45) {
                drawClosedEye(ctx, width / 2, height / 2, 3, (int)(fade * strength * 145));
            } else {
                drawEye(ctx, width / 2, height / 2, 3, (int)(fade * strength * 165));
            }
        }
    }

    public static void drawTeleport(DrawContext ctx, int width, int height, int ticksLeft) {
        float strength = Math.max(0f, Math.min(1f, ticksLeft / 20f));
        int elapsed = 20 - ticksLeft;
        drawPixelFire(ctx, width, height, strength, elapsed * 3 + 19);

        int cx = width / 2;
        int cy = height / 2;
        int eyeAlpha = (int)(strength * 155);
        if (elapsed >= 8 && elapsed <= 10) drawClosedEye(ctx, cx, cy - 9, 3, eyeAlpha);
        else drawEye(ctx, cx, cy - 9, 3, eyeAlpha);

        int clockAlpha = (int)(strength * 235);
        int clock = (clockAlpha << 24) | 0xFFF0D7;
        int accent = (clockAlpha << 24) | 0xC51D3C;
        drawClock(ctx, cx, cy + 2, elapsed, clock, accent);
    }

    private static void drawPixelFire(DrawContext ctx, int w, int h, float strength, int tick) {
        if (strength <= 0f) return;
        final int cell = 4;
        for (int x = 0; x < w; x += cell) {
            int reach = 12 + Math.floorMod(x * 31 + tick * 17, 7) * 4;
            for (int d = 0; d < reach; d += cell) {
                int noise = Math.floorMod(x * 13 + d * 29 + tick * 11, 9);
                if (d > 7 && noise < 2) continue;
                int band = Math.min(5, d * 6 / Math.max(1, reach));
                int alpha = (int)(Math.min(1f, strength) * (205 - band * 13));
                int color = (alpha << 24) | FIRE[band];
                ctx.fill(x, d, Math.min(w, x + cell), Math.min(h, d + cell), color);
                ctx.fill(x, h - d - cell, Math.min(w, x + cell), h - d, color);
            }
        }
        for (int y = 0; y < h; y += cell) {
            int reach = 12 + Math.floorMod(y * 23 + tick * 19, 7) * 4;
            for (int d = 0; d < reach; d += cell) {
                int noise = Math.floorMod(y * 17 + d * 31 + tick * 7, 9);
                if (d > 7 && noise < 2) continue;
                int band = Math.min(5, d * 6 / Math.max(1, reach));
                int alpha = (int)(Math.min(1f, strength) * (205 - band * 13));
                int color = (alpha << 24) | FIRE[band];
                ctx.fill(d, y, Math.min(w, d + cell), Math.min(h, y + cell), color);
                ctx.fill(w - d - cell, y, w - d, Math.min(h, y + cell), color);
            }
        }
    }

    private static void drawEye(DrawContext ctx, int cx, int cy, int scale, int alpha) {
        String[] pixels = {
                ".....BBBBBBBBB.....",
                "...BBRRRRRRRRRBB...",
                "..BRRRWWWWWWWRRRB..",
                ".BRRWWWWWWWWWWWRRB.",
                "BRRRWWWWIIIIWWWWRRB",
                ".BRRWWWWWWWWWWWRRB.",
                "..BRRRWWWWWWWRRRB..",
                "...BBRRRRRRRRRBB...",
                ".....BBBBBBBBB....."
        };
        for (int y = 0; y < pixels.length; y++) {
            for (int x = 0; x < pixels[y].length(); x++) {
                char p = pixels[y].charAt(x);
                if (p == '.') continue;
                int rgb = switch (p) {
                    case 'B' -> 0x790D2B;
                    case 'R' -> 0xC51D3C;
                    case 'W' -> 0xF1C5CE;
                    case 'I' -> 0x17070D;
                    default -> 0xFFFFFF;
                };
                int a = Math.max(0, Math.min(255, alpha));
                int color = (a << 24) | rgb;
                int px = cx - pixels[y].length() * scale / 2 + x * scale;
                int py = cy - pixels.length * scale / 2 + y * scale;
                ctx.fill(px, py, px + scale, py + scale, color);
            }
        }
    }

    private static void drawClosedEye(DrawContext ctx, int cx, int cy, int scale, int alpha) {
        int color = (Math.max(0, Math.min(255, alpha)) << 24) | 0xC51D3C;
        ctx.fill(cx - 27 * scale / 2, cy - scale / 2, cx + 27 * scale / 2, cy + scale / 2, color);
        int white = (Math.max(0, Math.min(255, alpha / 2)) << 24) | 0xF1C5CE;
        ctx.fill(cx - 9 * scale, cy, cx + 9 * scale, cy + scale, white);
    }

    private static void drawClock(DrawContext ctx, int cx, int cy, int tick, int face, int accent) {
        int r = 17;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            int x = cx + (int)Math.round(Math.sin(a) * r);
            int y = cy - (int)Math.round(Math.cos(a) * r);
            ctx.fill(x - 1, y - 1, x + 2, y + 2, face);
        }
        ctx.fill(cx - 2, cy - 2, cx + 2, cy + 2, accent);
        drawHand(ctx, cx, cy, (tick % 20) * Math.PI / 10.0, 13, face);
        drawHand(ctx, cx, cy, (tick % 240) * Math.PI / 120.0, 9, accent);
    }

    private static void drawHand(DrawContext ctx, int cx, int cy, double angle, int length, int color) {
        int x2 = cx + (int)Math.round(Math.sin(angle) * length);
        int y2 = cy - (int)Math.round(Math.cos(angle) * length);
        int steps = Math.max(Math.abs(x2 - cx), Math.abs(y2 - cy));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0f : i / (float)steps;
            int x = Math.round(cx + (x2 - cx) * t);
            int y = Math.round(cy + (y2 - cy) * t);
            ctx.fill(x, y, x + 2, y + 2, color);
        }
    }

    private TheWorldVisuals() {}
}
