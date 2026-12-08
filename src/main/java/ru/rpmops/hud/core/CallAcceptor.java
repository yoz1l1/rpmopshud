package ru.rpmops.hud.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;
import ru.rpmops.hud.model.CallCard.State;

import java.util.Locale;

/**
 * «Принять» одной кнопкой: /calls -> ждём меню -> ищем голову вызывающего -> один ЛКМ-клик -> закрываем меню.
 * Запускается только нажатием игрока и делает ровно один клик, как руками.
 */
public final class CallAcceptor {
    private enum Phase { IDLE, WAIT_MENU, WAIT_ITEMS }

    private Phase phase = Phase.IDLE;
    private CallCard target;
    private int ticks;
    private int itemTicks;
    private boolean rejectAfterAccept;

    public boolean busy() { return phase != Phase.IDLE; }

    /** Cancel a pending menu interaction if the server says this caller was already handled. */
    public void cancelForCaller(String caller) {
        if (target == null || caller == null
                || !target.caller.trim().equalsIgnoreCase(caller.trim())) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.currentScreen instanceof HandledScreen<?> hs
                && hs.getTitle().getString().contains(RpmOpsHudClient.config.callsMenuTitle)) {
            mc.player.closeHandledScreen();
        }
        reset();
    }

    public void start(CallCard card) { start(card, false); }

    public void startReject(CallCard card) { start(card, true); }

    private void start(CallCard card, boolean reject) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (busy() || card.state != State.ACTIVE) return;
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        long now = System.currentTimeMillis();
        target = card;
        rejectAfterAccept = reject;
        card.setState(State.ACCEPTING, now);
        card.setNote("Открываю меню вызовов...", 3000);
        phase = Phase.WAIT_MENU;
        ticks = 0;
        itemTicks = 0;
        mc.getNetworkHandler().sendChatCommand(RpmOpsHudClient.config.callsCommand);
    }

    public void tick(MinecraftClient mc) {
        if (phase == Phase.IDLE) return;
        HudConfig cfg = RpmOpsHudClient.config;
        long now = System.currentTimeMillis();

        if (mc.player == null || target == null) {
            reset();
            return;
        }
        ticks++;
        if (ticks > 80) {
            target.setState(State.ACTIVE, now);
            target.setNote("Меню вызовов не открылось", 4000);
            reset();
            return;
        }
        if (!(mc.currentScreen instanceof HandledScreen<?> hs)) return;
        if (!hs.getTitle().getString().contains(cfg.callsMenuTitle)) return;

        if (phase == Phase.WAIT_MENU) {
            phase = Phase.WAIT_ITEMS;
            itemTicks = 0;
        }
        itemTicks++;

        java.util.List<Slot> matches = findAll(mc, hs, target.caller);
        if (matches.size() != 1) {
            if (itemTicks < 6) return; // предметы могут прийти на пару тиков позже окна
            mc.player.closeHandledScreen();
            target.by = "";
            target.setState(State.FAILED, now);
            target.setNote(matches.isEmpty() ? "Вызов уже принят или истёк" : "Несколько совпадений. Откройте /calls вручную", 3500);
            reset();
            return;
        }

        Slot slot = matches.get(0);
        if (mc.interactionManager == null || mc.player.currentScreenHandler != hs.getScreenHandler()) {
            target.setState(State.ACTIVE, now);
            target.setNote("Меню изменилось. Повторите принятие вручную.", 4000);
            reset();
            return;
        }
        mc.interactionManager.clickSlot(hs.getScreenHandler().syncId, slot.id, 0, SlotActionType.PICKUP, mc.player);
        mc.player.closeHandledScreen();
        target.clickedAtMs = now;
        target.setNote(rejectAfterAccept ? "Вызов принят, отправляю отмену GPS..." : "Жду подтверждения...", 6000);
        boolean cancelGps = rejectAfterAccept;
        reset();
        if (cancelGps && mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().sendChatCommand("gps cancel");
        }
    }

    private void reset() {
        phase = Phase.IDLE;
        target = null;
        rejectAfterAccept = false;
    }

    private static java.util.List<Slot> findAll(MinecraftClient mc, HandledScreen<?> hs, String caller) {
        String needle = caller == null ? "" : caller.trim().toLowerCase(Locale.ROOT);
        java.util.List<Slot> matches = new java.util.ArrayList<>();
        if (needle.isEmpty()) return matches;
        for (Slot s : hs.getScreenHandler().slots) {
            if (s.inventory instanceof PlayerInventory) continue;
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            if (ItemText.joined(mc, st).toLowerCase(Locale.ROOT).contains(needle)) matches.add(s);
        }
        return matches;
    }
}
