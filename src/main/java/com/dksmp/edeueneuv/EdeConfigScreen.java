package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.IntConsumer;

/** Экран настроек, открывается из Mod Menu (кнопка настроек у мода). */
public class EdeConfigScreen extends Screen {

    private final Screen parent;

    public EdeConfigScreen(Screen parent) {
        super(Text.literal("EDEUENEUV"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = this.width / 2 - 100;
        int y = this.height / 6;

        this.addDrawableChild(new ConfigSlider(x, y, 200, "Скорость зелёной стрелы (блоков/с)",
                5, 60, EdeConfig.eyeSpeed, v -> EdeConfig.eyeSpeed = v));
        this.addDrawableChild(new ConfigSlider(x, y + 28, 200, "Время полёта стрелы (сек)",
                2, 20, EdeConfig.eyeSeconds, v -> EdeConfig.eyeSeconds = v));

        this.addDrawableChild(new ConfigSlider(x, y + 56, 200, "Макс. скорость Сандевистана (блоков/с)",
                5, 30, EdeConfig.sandMaxSpeed, v -> EdeConfig.sandMaxSpeed = v));
        this.addDrawableChild(new ConfigSlider(x, y + 84, 200, "Копий в шлейфе Сандевистана",
                20, 36, EdeConfig.sandTrailGhosts, v -> EdeConfig.sandTrailGhosts = v));
        this.addDrawableChild(new ConfigSlider(x, y + 112, 200, "Копий пассивного уклонения",
                4, 20, EdeConfig.sandGhosts, v -> EdeConfig.sandGhosts = v));

        this.addDrawableChild(ButtonWidget.builder(camLabel(), button -> {
                    EdeConfig.realArrowCam = !EdeConfig.realArrowCam;
                    button.setMessage(camLabel());
                })
                .dimensions(x, y + 140, 200, 20)
                .build());

        this.addDrawableChild(ButtonWidget.builder(dodgeLabel(), button -> {
                    EdeConfig.passiveDodge = !EdeConfig.passiveDodge;
                    button.setMessage(dodgeLabel());
                })
                .dimensions(x, y + 168, 200, 20)
                .build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), button -> this.close())
                .dimensions(x, this.height - 40, 200, 20)
                .build());
    }

    private static Text camLabel() {
        return Text.literal("Камера от лица настоящей стрелы: " + (EdeConfig.realArrowCam ? "ВКЛ" : "ВЫКЛ"));
    }

    private static Text dodgeLabel() {
        return Text.literal("Пассивный уворот: " + (EdeConfig.passiveDodge ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 20, 0xFFFFFF);
    }

    @Override
    public void close() {
        EdeConfig.save();
        this.client.setScreen(this.parent);
    }

    /** Ползунок с целыми значениями. */
    private static class ConfigSlider extends SliderWidget {
        private final String label;
        private final int min;
        private final int max;
        private final IntConsumer setter;

        ConfigSlider(int x, int y, int width, String label, int min, int max, int current, IntConsumer setter) {
            super(x, y, width, 20, Text.empty(), (current - min) / (double) (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            this.updateMessage();
        }

        private int intValue() {
            return this.min + (int) Math.round(this.value * (this.max - this.min));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Text.literal(this.label + ": " + this.intValue()));
        }

        @Override
        protected void applyValue() {
            this.setter.accept(this.intValue());
        }
    }
}
