package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Four-slot mode wheel scaffold. Slots remain empty until builds are added. */
public final class ModeWheelScreen extends Screen {
    private static final int OUTER = 104, INNER = 34;

    public ModeWheelScreen() { super(Text.literal("EDEUENEUV — Mode Wheel")); }
    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2, cy = height / 2 - 12;
        ctx.fill(0, 0, width, height, 0x99000000);
        int hover = slotAt(mouseX, mouseY, cx, cy);

        // Four pixel-art ring sectors around the central black hole.
        for (int y = -OUTER; y <= OUTER; y += 2) for (int x = -OUTER; x <= OUTER; x += 2) {
            double d = Math.sqrt(x * x + y * y);
            if (d < INNER || d > OUTER) continue;
            int slot = slotFor(x, y);
            int color = slot == hover ? 0xFF888888
                    : (d < 55 ? 0xFF754019 : d < 78 ? 0xFF9A5B20 : 0xFF60300F);
            ctx.fill(cx + x, cy + y, cx + x + 2, cy + y + 2, color);
        }
        // Bright rim and event horizon.
        for (int y = -INNER; y <= INNER; y++) for (int x = -INNER; x <= INNER; x++) {
            double d = Math.sqrt(x * x + y * y);
            if (d >= INNER - 2 && d <= INNER + 1) ctx.fill(cx+x, cy+y, cx+x+1, cy+y+1, 0xFFFFD98A);
            else if (d < INNER - 2) ctx.fill(cx+x, cy+y, cx+x+1, cy+y+1, 0xFF050505);
        }
        int line = hover >= 0 ? 0xFFB0B0B0 : 0xFF666666;
        ctx.fill(cx-128, cy-1, cx+128, cy+1, line);
        ctx.fill(cx-1, cy-128, cx+1, cy+128, line);
        ctx.fill(cx-2, cy-122, cx+2, cy-112, 0xFFB8B8B8);

        int bw = 190, bh = 22, bx = cx-bw/2, by = cy+OUTER+20;
        boolean over = mouseX >= bx && mouseX < bx+bw && mouseY >= by && mouseY < by+bh;
        int edge = over ? 0xFFB8B8B8 : 0xFF777777;
        ctx.fill(bx,by,bx+bw,by+bh, over ? 0xFF4A4A4A : 0xFF171717);
        ctx.fill(bx,by,bx+bw,by+1,edge); ctx.fill(bx,by+bh-1,bx+bw,by+bh,edge);
        ctx.fill(bx,by,bx+1,by+bh,edge); ctx.fill(bx+bw-1,by,bx+bw,by+bh,edge);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Сменить на стандартный билд"), cx, by+7, 0xFFFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);
    }

    private static int slotAt(double mx, double my, int cx, int cy) {
        int x=(int)mx-cx, y=(int)my-cy;
        double d=Math.sqrt(x*x+y*y);
        return d < INNER || d > OUTER ? -1 : slotFor(x,y);
    }
    private static int slotFor(int x, int y) {
        if (y < 0) return x < 0 ? 0 : 1;
        return x >= 0 ? 2 : 3;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx,my,button);
        int cx=width/2, cy=height/2-12, bw=190, bh=22, bx=cx-bw/2, by=cy+OUTER+20;
        if (mx>=bx && mx<bx+bw && my>=by && my<by+bh) {
            ModeWheel.selectStandardBuild();
            close();
            return true;
        }
        // The four slots are intentionally empty in this first version.
        if (slotAt(mx,my,cx,cy)>=0) return true;
        return super.mouseClicked(mx,my,button);
    }
    @Override public void close() { if (client != null) client.setScreen(null); }
}
