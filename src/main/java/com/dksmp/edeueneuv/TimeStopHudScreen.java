package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Drag-and-drop placement screen for the THE WORLD HUD. */
public final class TimeStopHudScreen extends Screen {
    private static final int PANEL_W = 190;
    private static final int PANEL_H = 30;
    private final Screen parent;
    private int previewX;
    private int previewY;
    private boolean dragging;
    private double dragOffsetX;
    private double dragOffsetY;

    public TimeStopHudScreen(Screen parent) {
        super(Text.literal("Расположение THE WORLD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int maxX = Math.max(0, width - PANEL_W);
        int maxY = Math.max(0, height - 42);
        previewX = maxX * EdeConfig.timeStopHudX / 1000;
        previewY = maxY * EdeConfig.timeStopHudY / 1000;
        int center = width / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("По центру"), b -> {
            previewX = Math.max(0, (width - PANEL_W) / 2);
            previewY = 8;
            savePosition();
        }).dimensions(center - 105, height - 34, 100, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            savePosition();
            close();
        }).dimensions(center + 5, height - 34, 100, 22).build());
    }

    private void savePosition() {
        int maxX = Math.max(1, width - PANEL_W);
        int maxY = Math.max(1, height - 42);
        EdeConfig.timeStopHudX = Math.max(0, Math.min(1000, Math.round(previewX * 1000f / maxX)));
        EdeConfig.timeStopHudY = Math.max(0, Math.min(1000, Math.round(previewY * 1000f / maxY)));
        EdeConfig.save();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= previewX && mouseX <= previewX + PANEL_W
                && mouseY >= previewY && mouseY <= previewY + PANEL_H) {
            dragging = true;
            dragOffsetX = mouseX - previewX;
            dragOffsetY = mouseY - previewY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging && button == 0) {
            previewX = Math.max(0, Math.min(width - PANEL_W, (int) Math.round(mouseX - dragOffsetX)));
            previewY = Math.max(0, Math.min(height - 42, (int) Math.round(mouseY - dragOffsetY)));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) {
            dragging = false;
            savePosition();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Custom opaque background; no vanilla blur.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF090B10);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 24, 0xFFFFD76A);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Зажми THE WORLD левой кнопкой мыши и перетащи куда удобно"),
                width / 2, 42, 0xFFE0E5ED);

        int x = previewX, y = previewY;
        context.fill(x, y, x + PANEL_W, y + PANEL_H, 0xD01E1A10);
        context.fill(x, y, x + PANEL_W, y + 2, 0xFFFFD45A);
        context.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFFFFD45A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("THE WORLD"),
                x + PANEL_W / 2, y + 5, 0xFFFFD76A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(String.format(java.util.Locale.ROOT, "%.1fs", EdeConfig.timeStopDuration * 1.0)),
                x + PANEL_W / 2, y + 17, 0xFFFFF0C0);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Положение сохраняется автоматически после перетаскивания"),
                width / 2, height - 55, 0xFFB8C0CC);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        savePosition();
        if (client != null) client.setScreen(parent);
    }
}
