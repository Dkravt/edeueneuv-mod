package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Drag-and-drop placement and size screen for the Time Stop clock. */
public final class TimeStopHudScreen extends Screen {
    private final Screen parent;
    private int previewX;
    private int previewY;
    private int previewSize;
    private boolean dragging;
    private double dragOffsetX;
    private double dragOffsetY;

    public TimeStopHudScreen(Screen parent) {
        super(Text.literal("Часы Time Stop"));
        this.parent = parent;
    }

    private int clockRadius() { return 12 * previewSize; }

    @Override
    protected void init() {
        previewSize = Math.max(1, Math.min(5, EdeConfig.timeStopClockSize));
        int r = clockRadius();
        int maxX = Math.max(0, width - r * 2);
        int maxY = Math.max(0, height - r * 2 - 44);
        previewX = maxX * EdeConfig.timeStopHudX / 1000;
        previewY = maxY * EdeConfig.timeStopHudY / 1000;

        int center = width / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("−"), b -> {
            previewSize = Math.max(1, previewSize - 1);
            clampPreview();
            initButtonsOnly();
        }).dimensions(center - 106, height - 36, 32, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Размер: " + previewSize), b -> {}).dimensions(center - 70, height - 36, 140, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            previewSize = Math.min(5, previewSize + 1);
            clampPreview();
            initButtonsOnly();
        }).dimensions(center + 74, height - 36, 32, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("По центру"), b -> {
            previewX = Math.max(0, (width - clockRadius() * 2) / 2);
            previewY = 12;
        }).dimensions(center - 105, height - 64, 100, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            savePosition();
            close();
        }).dimensions(center + 5, height - 64, 100, 22).build());
    }

    private void initButtonsOnly() {
        clearChildren();
        int center = width / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("−"), b -> {
            previewSize = Math.max(1, previewSize - 1);
            clampPreview();
            initButtonsOnly();
        }).dimensions(center - 106, height - 36, 32, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Размер: " + previewSize), b -> {}).dimensions(center - 70, height - 36, 140, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            previewSize = Math.min(5, previewSize + 1);
            clampPreview();
            initButtonsOnly();
        }).dimensions(center + 74, height - 36, 32, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("По центру"), b -> {
            previewX = Math.max(0, (width - clockRadius() * 2) / 2);
            previewY = 12;
        }).dimensions(center - 105, height - 64, 100, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            savePosition();
            close();
        }).dimensions(center + 5, height - 64, 100, 22).build());
    }

    private void clampPreview() {
        int r = clockRadius();
        previewX = Math.max(0, Math.min(width - r * 2, previewX));
        previewY = Math.max(0, Math.min(height - r * 2 - 72, previewY));
    }

    private void savePosition() {
        int r = clockRadius();
        int maxX = Math.max(1, width - r * 2);
        int maxY = Math.max(1, height - r * 2 - 72);
        EdeConfig.timeStopHudX = Math.max(0, Math.min(1000, Math.round(previewX * 1000f / maxX)));
        EdeConfig.timeStopHudY = Math.max(0, Math.min(1000, Math.round(previewY * 1000f / maxY)));
        EdeConfig.timeStopClockSize = previewSize;
        EdeConfig.save();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int r = clockRadius();
        if (button == 0 && mouseX >= previewX && mouseX <= previewX + r * 2
                && mouseY >= previewY && mouseY <= previewY + r * 2) {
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
            previewX = (int)Math.round(mouseX - dragOffsetX);
            previewY = (int)Math.round(mouseY - dragOffsetY);
            clampPreview();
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
        context.fill(0, 0, width, height, 0xFF09070B);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 18, 0xFFF1B8C4);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Зажми часы ЛКМ и перетащи. Размер меняется кнопками ниже."),
                width / 2, 36, 0xFFE8D6DC);
        int cx = previewX + clockRadius();
        int cy = previewY + clockRadius();
        TheWorldVisuals.drawClock(context, cx, cy, (int)(System.currentTimeMillis() / 50L),
                0xFFF1B8C4, 0xFFC51D3C, previewSize);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        savePosition();
        if (client != null) client.setScreen(parent);
    }
}
