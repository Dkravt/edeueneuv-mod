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
    private long transitionStartNanos = 0L;
    private int transitionPage = -1;

    public EdeConfigScreen(Screen parent) {
        super(Text.literal("EDEUENEUV"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        clearChildren();
        int center = width / 2;
        int tabY = 48;
        addDrawableChild(tab("TIME", center - 142, tabY, 66, 0));
        addDrawableChild(tab("ZERO", center - 70, tabY, 66, 1));
        addDrawableChild(tab("SAND", center + 2, tabY, 66, 2));
        addDrawableChild(tab("D4C", center + 74, tabY, 58, 3));
        addDrawableChild(tab("VISION", center + 138, tabY, 68, 4));

        int x = center - 145;
        int y = 91;
        int w = 290;
        if (page == 0) {
            addDrawableChild(new ConfigSlider(x, y, w, "Длительность Time Stop (сек)", 1, 30,
                    EdeConfig.timeStopDuration, v -> EdeConfig.timeStopDuration = v));
            addDrawableChild(new ConfigSlider(x, y + 34, w, "Интенсивность эффектов", 10, 100,
                    EdeConfig.timeStopVisualIntensity, v -> EdeConfig.timeStopVisualIntensity = v));
            addDrawableChild(toggle(x, y + 72, w, "Автокоманды сервера", EdeConfig.timeStopAutoCommands,
                    v -> EdeConfig.timeStopAutoCommands = v));
            addDrawableChild(toggle(x, y + 100, w, "Визуальные эффекты", EdeConfig.timeStopVisuals,
                    v -> EdeConfig.timeStopVisuals = v));
            addDrawableChild(toggle(x, y + 128, w, "Звук тиканья", EdeConfig.timeStopClockSound,
                    v -> EdeConfig.timeStopClockSound = v));
            addDrawableChild(new ConfigSlider(x, y + 166, w, "Дальность телепорта (блоки)", 1, 30,
                    EdeConfig.worldTeleportRange, v -> EdeConfig.worldTeleportRange = v));
            addDrawableChild(ButtonWidget.builder(Text.literal("Настроить положение и размер часов"), b -> {
                if (client != null) client.setScreen(new TimeStopHudScreen(this));
            }).dimensions(x, y + 204, w, 22).build());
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
            addDrawableChild(labelButton(x, y + 120, w, "H — включить / выключить автоуклонение"));
            addDrawableChild(toggle(x, y + 150, w, "Камера от лица стрелы", EdeConfig.realArrowCam,
                    v -> EdeConfig.realArrowCam = v));
            addDrawableChild(toggle(x, y + 180, w, "3D-модель Сандевистана", EdeConfig.showSandevistanModel,
                    v -> EdeConfig.showSandevistanModel = v));
            addDrawableChild(ButtonWidget.builder(Text.literal("Мини-меню: " + sandHudModeName()), b -> { EdeConfig.sandHudMode = (EdeConfig.sandHudMode + 1) % 4; init(); }).dimensions(x, y + 208, w, 22).build());
            addDrawableChild(new ConfigSlider(x, y + 236, w, "Положение HUD по X", 0, 500,
                    EdeConfig.sandevistanHudX, v -> EdeConfig.sandevistanHudX = v));
        } else if (page == 3) {
            addDrawableChild(toggle(x, y, w, "Blink (T): клиентская невидимость", EdeConfig.d4cBlink,
                    v -> EdeConfig.d4cBlink = v));
            addDrawableChild(labelButton(x, y + 34, w, "Blink ВКЛ — T скрывает твою модель на клиенте"));
            addDrawableChild(labelButton(x, y + 64, w, "Blink ВЫКЛ — T работает без локального Blink"));
            addDrawableChild(labelButton(x, y + 94, w, "OP-невидимость применяется в обоих случаях"));
            addDrawableChild(labelButton(x, y + 124, w, "Для серверной невидимости нужны права OP"));
        } else {
            addDrawableChild(labelButton(x, y, w, "N — открыть / закрыть ясновидение"));
            addDrawableChild(labelButton(x, y + 30, w, "Блоки · мобы · предметы · игроки"));
            addDrawableChild(labelButton(x, y + 60, w, "Поиск по названию и нику"));
            addDrawableChild(labelButton(x, y + 90, w, "Подсветка трёх ближайших найденных целей"));
            addDrawableChild(labelButton(x, y + 120, w, "Радиус зависит от дальности прорисовки"));
            addDrawableChild(labelButton(x, y + 150, w, "Хранилища запоминаются после открытия"));
            addDrawableChild(labelButton(x, y + 180, w, "Закрытые сундуки не сканируются"));
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            EdeConfig.save();
            close();
        }).dimensions(center - 145, height - 39, 140, 22).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> close())
                .dimensions(center + 5, height - 39, 140, 22).build());
    }

    private static String sandHudModeName() { return switch (EdeConfig.sandHudMode) { case 1 -> "Прозрачное"; case 2 -> "Ультрапрозрачное"; case 3 -> "Полностью выключено"; default -> "Обычное"; }; }

    private ButtonWidget tab(String title, int x, int y, int w, int targetPage) {
        return ButtonWidget.builder(Text.literal((page == targetPage ? "◆ " : "") + title), b -> {
            page = targetPage;
            transitionPage = targetPage;
            transitionStartNanos = System.nanoTime();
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
        return Text.literal(title + "     " + (value ? "§dВКЛ" : "§cВЫКЛ"));
    }

    private ButtonWidget labelButton(int x, int y, int w, String title) {
        return ButtonWidget.builder(Text.literal(title), b -> {}).dimensions(x, y, w, 22).build();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Fully custom opaque background; never invoke Minecraft's blurred screen background.
    }

    private int[] pageColors() {
        return switch (page) {
            default -> new int[]{0xFFCF244A, 0xFFFFDCE4, 0xFF650B24}; // Unified crimson theme
        };
    }

    private void drawFallingTransition(DrawContext context) {
        if (transitionPage < 0) return;
        double elapsed = (System.nanoTime() - transitionStartNanos) / 1_000_000_000.0;
        if (elapsed > 1.15) { transitionPage = -1; return; }
        int[] colors = pageColors();
        for (int i = 0; i < 34; i++) {
            int x = Math.floorMod(i * 73 + (i % 5) * 19, Math.max(1, width));
            double speed = 170.0 + (i % 6) * 38.0;
            int y = (int)((i * 31 + elapsed * speed) % (height + 24)) - 12;
            int color = colors[i % colors.length];
            int size = (i % 4 == 0) ? 3 : 2;
            context.fill(x, y, x + size, y + 9 + (i % 3) * 3, color);
            if (i % 3 == 0) context.fill(x - 2, y - 5, x + size + 2, y - 2, color);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF08050A);
        drawFallingTransition(context);
        int[] colors = pageColors();
        int panelW = Math.min(360, width - 24);
        int left = width / 2 - panelW / 2;
        int top = 34;
        context.fill(left, top, left + panelW, height - 25, 0xFF24202A);
        context.fill(left, top, left + panelW, top + 4, colors[0]);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 14, colors[1]);
        String subtitle = switch (page) {
            case 0 -> "TIME STOP • TELEPORT";
            case 1 -> "ВОЗВРАТ К НУЛЮ";
            case 2 -> "САНДЕВИСТАН";
            case 3 -> "D4C • BLINK";
            default -> "ЯСНОВИДЕНИЕ • CLAIRVOYANCE";
        };
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(subtitle), width / 2, 30, colors[1]);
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
