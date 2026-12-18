package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;

/** Мелкие помощники для рисования на экране. */
public final class Hud {

    /** Мягкая цветная обводка по краям экрана. strength 0..1, rgb = цвет. */
    public static void edgeStrips(DrawContext ctx, int w, int h, int rgb, float strength) {
        if (strength <= 0f) return;
        int strips = 10;
        int stripW = Math.max(2, w / 70);
        for (int i = 0; i < strips; i++) {
            float k = 1f - i / (float) strips;
            int a = (int) (Math.min(1f, strength) * k * 0.75f * 255f);
            int c = (a << 24) | rgb;
            ctx.fill(i * stripW, 0, (i + 1) * stripW, h, c);
            ctx.fill(w - (i + 1) * stripW, 0, w - i * stripW, h, c);
            ctx.fill(0, i * stripW, w, (i + 1) * stripW, c);
            ctx.fill(0, h - (i + 1) * stripW, w, h - i * stripW, c);
        }
    }

    /** Лёгкая RGB-кайма по краям: имитация цветового расхождения без тяжёлого полноэкранного шейдера. */
    public static void chromaticEdge(DrawContext ctx, int w, int h, float strength) {
        if (strength <= 0f) return;
        int a = (int) (Math.min(1f, strength) * 72f);
        int cyan = (a << 24) | 0x28DFFF;
        int magenta = (a << 24) | 0xFF3B8D;
        int thickness = Math.max(1, Math.min(3, w / 500));
        ctx.fill(0, 0, thickness, h, cyan);
        ctx.fill(w - thickness, 0, w, h, magenta);
        ctx.fill(0, 0, w, thickness, magenta);
        ctx.fill(0, h - thickness, w, h, cyan);
    }

    private Hud() {}
}
