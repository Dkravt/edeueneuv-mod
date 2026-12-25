package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Four-slot mode wheel using the user's original wheel artwork. */
public final class ModeWheelScreen extends Screen {
    private static final Identifier WHEEL_TEXTURE =
            Identifier.of("edeueneuv", "textures/gui/mode_wheel.png");
    private static final int TEXTURE_SIZE = 128;
    private static final int BUTTON_HEIGHT = 20;

    public ModeWheelScreen() {
        super(Text.literal("EDEUENEUV — Mode Wheel"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int wheelSize() {
        return Math.max(160, Math.min(300, Math.min(width - 24, height - 54)));
    }

    private int wheelCenterX() {
        return width / 2;
    }

    private int wheelCenterY() {
        return height / 2;
    }

    private int buttonTop() {
        return wheelCenterY() + wheelSize() / 2 + 4;
    }

    private int buttonWidth() {
        return Math.min(230, width - 24);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Deliberately do not call Screen.render/renderBackground: the world stays
        // sharp and at its normal brightness, with no blur or dark overlay.
        int size = wheelSize();
        int left = wheelCenterX() - size / 2;
        int top = wheelCenterY() - size / 2;

        // The texture is the user's own artwork, with transparent pixels around it.
        context.drawTexture(RenderLayer::getGuiTextured, WHEEL_TEXTURE,
                left, top, 0.0f, 0.0f, size, size, TEXTURE_SIZE, TEXTURE_SIZE);

        int bw = buttonWidth();
        int bx = wheelCenterX() - bw / 2;
        int by = buttonTop();
        boolean hovered = mouseX >= bx && mouseX < bx + bw
                && mouseY >= by && mouseY < by + BUTTON_HEIGHT;

        int fill = hovered ? 0xE52A2118 : 0xD9121110;
        int edge = hovered ? 0xFFFFD58A : 0xFF8B6337;
        context.fill(bx, by, bx + bw, by + BUTTON_HEIGHT, fill);
        context.fill(bx, by, bx + bw, by + 1, edge);
        context.fill(bx, by + BUTTON_HEIGHT - 1, bx + bw, by + BUTTON_HEIGHT, edge);
        context.fill(bx, by, bx + 1, by + BUTTON_HEIGHT, edge);
        context.fill(bx + bw - 1, by, bx + bw, by + BUTTON_HEIGHT, edge);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Сменить на стандартный билд"),
                wheelCenterX(), by + 6, 0xFFFFFFFF);
    }

    private boolean isInsideWheel(double mouseX, double mouseY) {
        double dx = mouseX - wheelCenterX();
        double dy = mouseY - wheelCenterY();
        double radius = Math.sqrt(dx * dx + dy * dy);
        double scale = wheelSize() / 300.0;
        return radius >= 38.0 * scale && radius <= 111.0 * scale;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int bw = buttonWidth();
        int bx = wheelCenterX() - bw / 2;
        int by = buttonTop();
        if (mouseX >= bx && mouseX < bx + bw
                && mouseY >= by && mouseY < by + BUTTON_HEIGHT) {
            ModeWheel.selectStandardBuild();
            close();
            return true;
        }

        // The four sectors are intentionally empty in this build.
        if (isInsideWheel(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(null);
        }
    }
}