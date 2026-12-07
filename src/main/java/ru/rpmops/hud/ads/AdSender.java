package ru.rpmops.hud.ads;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;

/** Отправляет текст после клика по объявлению, только в том же подключении к серверу. */
public final class AdSender {
    private static String pending;
    private static int ticks;
    private static ClientPlayNetworkHandler owner;

    private AdSender() {}

    public static void schedule(String text, int delayTicks, ClientPlayNetworkHandler handler) {
        if (text == null || text.isBlank() || handler == null) {
            cancel();
            return;
        }
        pending = text;
        ticks = Math.max(1, delayTicks);
        owner = handler;
    }

    public static void cancel() {
        pending = null;
        ticks = 0;
        owner = null;
    }

    public static void tick(MinecraftClient mc) {
        if (pending == null) return;
        if (mc.player == null || mc.getNetworkHandler() == null || mc.getNetworkHandler() != owner) {
            cancel();
            return;
        }
        if (--ticks > 0) return;
        String text = pending;
        ClientPlayNetworkHandler handler = owner;
        cancel();
        if (mc.getNetworkHandler() == handler) handler.sendChatMessage(text);
    }
}
