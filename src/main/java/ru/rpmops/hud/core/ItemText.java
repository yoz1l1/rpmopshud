package ru.rpmops.hud.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;

/** Чтение текста предметов из меню сервера (названия и описание). */
public final class ItemText {
    private ItemText() {}

    public static List<Text> tooltip(MinecraftClient mc, ItemStack stack) {
        return stack.getTooltip(mc.player, TooltipContext.BASIC);
    }

    public static String joined(MinecraftClient mc, ItemStack stack) {
        StringBuilder sb = new StringBuilder();
        for (Text t : tooltip(mc, stack)) sb.append(t.getString()).append('\n');
        return sb.toString();
    }
}
