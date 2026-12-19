package com.dksmp.edeueneuv;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** Локальная панель наблюдения: показывает только экипировку, которую клиент уже получил. */
public final class TargetObserverScreen extends Screen {
    private final Entity target;

    public TargetObserverScreen(Entity target) {
        super(Text.literal("Наблюдение за целью"));
        this.target = target;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int center = width / 2;
        int panelWidth = Math.min(330, width - 24);
        int left = center - panelWidth / 2;
        int top = height / 2 - 92;

        context.fill(left, top, left + panelWidth, top + 184, 0xE51B2029);
        context.fill(left, top, left + panelWidth, top + 2, 0xFFFFC94F);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(target == null ? "Цель недоступна" : "Наблюдение: " + target.getName().getString()),
                center, top + 12, 0xFFFFD66B);

        if (target instanceof LivingEntity living) {
            int slotY = top + 47;
            drawEquipmentSlot(context, "Голова", living.getEquippedStack(EquipmentSlot.HEAD), center - 132, slotY);
            drawEquipmentSlot(context, "Нагрудник", living.getEquippedStack(EquipmentSlot.CHEST), center - 132, slotY + 27);
            drawEquipmentSlot(context, "Поножи", living.getEquippedStack(EquipmentSlot.LEGS), center - 132, slotY + 54);
            drawEquipmentSlot(context, "Ботинки", living.getEquippedStack(EquipmentSlot.FEET), center - 132, slotY + 81);
            drawEquipmentSlot(context, "Правая рука", living.getEquippedStack(EquipmentSlot.MAINHAND), center + 10, slotY + 27);
            drawEquipmentSlot(context, "Левая рука", living.getEquippedStack(EquipmentSlot.OFFHAND), center + 10, slotY + 54);
        } else {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("У этой цели нет доступной экипировки."), center, top + 75, 0xFFB8C0CC);
        }

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Броня и предметы в обеих руках • Esc — закрыть"),
                center, top + 158, 0xFFB8C0CC);
        super.render(context, mouseX, mouseY, delta);
    }

    private void drawEquipmentSlot(DrawContext context, String label, ItemStack stack, int x, int y) {
        context.fill(x, y, x + 24, y + 24, 0xFF303846);
        if (!stack.isEmpty()) {
            context.drawItem(stack, x + 4, y + 4);
            if (stack.getCount() > 1) {
                context.drawTextWithShadow(textRenderer, Text.literal(Integer.toString(stack.getCount())),
                        x + 14, y + 14, 0xFFFFFFFF);
            }
        }
        context.drawTextWithShadow(textRenderer, Text.literal(label), x + 30, y + 7, 0xFFE3E7ED);
        if (stack.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("Пусто"), x + 104, y + 7, 0xFF929BA8);
        } else {
            context.drawTextWithShadow(textRenderer, stack.getName(), x + 104, y + 7, 0xFFFFD66B);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
