package ru.rpmops.hud.ads;

import net.minecraft.client.MinecraftClient;

/** Отправляет текст объявления в чат с небольшой задержкой после ЛКМ по объявлению в меню. */
public final class AdSender {
    private static String pending;
    private static int ticks;

    private AdSender() {}

    public static void schedule(String text, int delayTicks) {
        pending = text;
        ticks = Math.max(1, delayTicks);
    }

    public static void tick(MinecraftClient mc) {
        if (pending == null) return;
        if (--ticks > 0) return;
        String t = pending;
        pending = null;
        if (mc.getNetworkHandler() != null) mc.getNetworkHandler().sendChatMessage(t);
    }
}
