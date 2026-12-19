package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import java.util.function.IntConsumer;

public class EdeConfigScreen extends Screen {
    private final Screen parent;
    private int page = 0;

    public EdeConfigScreen(Screen parent) {
        super(Text.literal("EDEUENEUV"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        int center = width / 2;
        int tabY = 48;
        addDrawableChild(tab("TIME STOP", center - 176, tabY, 84, 0));
        addDrawableChild(tab("RETURN TO ZERO", center - 86, tabY, 96, 1));
        addDrawableChild(tab("SANDEVISTAN", center + 14, tabY, 94, 2));
        addDrawableChild(tab("THE WORLD", center + 112, tabY, 86, 3));

        int x = center - 145;
        int y = 91;
        int w = 290;
        if (page == 0) {
            addDrawableChild(new ConfigSlider(x, y, w, "Длительность остановки (сек)", 1, 30,
                    EdeConfig.timeStopDuration, v -> EdeConfig.timeStopDuration = v));
            addDrawableChild(new ConfigSlider(x, y + 38, w, "Интенсивность золотого свечения", 10, 100,
                    EdeConfig.timeStopVisualIntensity, v -> EdeConfig.timeStopVisualIntensity = v));
            addDrawableChild(toggle(x, y + 82, w, "Автокоманды сервера", EdeConfig.timeStopAutoCommands,
                    v -> EdeConfig.timeStopAutoCommands = v));
            addDrawableChild(toggle(x, y + 112, w, "Визуальные эффекты Time Stop", EdeConfig.timeStopVisuals,
                    v -> EdeConfig.timeStopVisuals = v));
            addDrawableChild(toggle(x, y + 142, w, "Тиканье часов", EdeConfig.timeStopClockSound,
                    v -> EdeConfig.timeStopClockSound = v));
            addDrawableChild(ButtonWidget.builder(Text.literal("Переместить HUD THE WORLD"), b -> {
                if (client != null) client.setScreen(new TimeStopHudScreen(this));
            }).dimensions(x, y + 178, w, 22).build());
            addDrawableChild(labelButton(x, y + 207, w, "G — включить / выключить Time Stop"));
        } else if (page == 1) {
            addDrawableChild(new ConfigSlider(x, y, w, "Скорость зелёной стрелы (блоков/с)", 5, 60,
                    EdeConfig.eyeSpeed, v -> EdeConfig.eyeSpeed = v));
            addDrawableChild(new ConfigSlider(x, y + 42, w, "Время полёта стрелы (сек)", 2, 20,
                    EdeConfig.eyeSeconds, v -> EdeConfig.eyeSeconds = v));
        } else if (page == 2) {
            addDrawableChild(new ConfigSlider(x, y, w, "Макс. скорость (блоков/с)", 5, 30,
                    EdeConfig.sandMaxSpeed, v -> EdeConfig.sandMaxSpeed = v));
            addDrawableChild(new ConfigSlider(x, y + 38, w, "Копий в шлейфе", 20, 36,
                    EdeConfig.sandTrailGhosts, v -> EdeConfig.sandTrailGhosts = v));
            addDrawableChild(new ConfigSlider(x, y + 76, w, "Копий пассивного уклонения", 4, 20,
                    EdeConfig.sandGhosts, v -> EdeConfig.sandGhosts = v));
            addDrawableChild(toggle(x, y + 120, w, "Пассивный уворот", EdeConfig.passiveDodge,
                    v -> EdeConfig.passiveDodge = v));
            addDrawableChild(toggle(x, y + 150, w, "Камера от лица стрелы", EdeConfig.realArrowCam,
                    v -> EdeConfig.realArrowCam = v));
            addDrawableChild(toggle(x, y + 180, w, "3D-модель Сандевистана", EdeConfig.showSandevistanModel,
                    v -> EdeConfig.showSandevistanModel = v));
            addDrawableChild(new ConfigSlider(x, y + 220, w, "Положение HUD по X", 0, 500,
                    EdeConfig.sandevistanHudX, v -> EdeConfig.sandevistanHudX = v));
        } else {
            addDrawableChild(new ConfigSlider(x, y, w, "Дальность телепорта (блоки)", 1, 30,
                    EdeConfig.worldTeleportRange, v -> EdeConfig.worldTeleportRange = v));
            addDrawableChild(labelButton(x, y + 42, w, "T — телепорт по направлению взгляда"));
            addDrawableChild(labelButton(x, y + 72, w, "Максимум 30 блоков · значение по умолчанию 15"));
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            EdeConfig.save();
            close();
        }).dimensions(center - 145, height - 39, 140, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close())
                .dimensions(center + 5, height - 39, 140, 22).build());
    }

    private ButtonWidget tab(String title, int x, int y, int w, int targetPage) {
        return ButtonWidget.builder(Text.literal((page == targetPage ? "◆ " : "") + title), b -> {
            page = targetPage;
            init();
        }).dimensions(x, y, w, 22).build();
    }

    private ButtonWidget toggle(int x, int y, int w, String title, boolean value,
                                java.util.function.Consumer<Boolean> setter) {
        return ButtonWidget.builder(toggleText(title, value), b -> {
            setter.accept(!value);
            init();
        }).dimensions(x, y, w, 22).build();
    }

    private static Text toggleText(String title, boolean value) {
        return Text.literal(title + "     " + (value ? "§aВКЛ" : "§cВЫКЛ"));
    }

    private ButtonWidget labelButton(int x, int y, int w, String title) {
        return ButtonWidget.builder(Text.literal(title), b -> {}).dimensions(x, y, w, 22).build();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, 0xB8101118);
        int panelW = Math.min(360, width - 24);
        int left = width / 2 - panelW / 2;
        int top = 34;
        context.fill(left, top, left + panelW, height - 25, 0xE51B2029);
        context.fill(left, top, left + panelW, top + 2, 0xFFFFC94F);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, 0xFFFFD66B);
        String subtitle = switch (page) {
            case 0 -> "ОСТАНОВКА ВРЕМЕНИ • SERVER COMMANDS";
            case 1 -> "ВОЗВРАТ К НУЛЮ • GREEN ARROW";
            case 2 -> "САНДЕВИСТАН • CYBERWARE";
            default -> "THE WORLD • TELEPORT";
        };
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(subtitle), width / 2, 30, 0xFFB8C0CC);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        EdeConfig.save();
        if (client != null) client.setScreen(parent);
    }

    private static class ConfigSlider extends SliderWidget {
        private final String label;
        private final int min, max;
        private final IntConsumer setter;

        ConfigSlider(int x, int y, int w, String label, int min, int max, int current, IntConsumer setter) {
            super(x, y, w, 20, Text.empty(), (current - min) / (double) (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            updateMessage();
        }

        private int intValue() { return min + (int) Math.round(value * (max - min)); }
        @Override protected void updateMessage() { setMessage(Text.literal(label + ": " + intValue())); }
        @Override protected void applyValue() { setter.accept(intValue()); }
    }
}
