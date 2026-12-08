package ru.rpmops.hud.ads;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.core.ItemText;
import ru.rpmops.hud.ui.Ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;

/**
 * Панель СМИ слева от меню «Доска объявлений»: полный текст каждого объявления и кнопки действий.
 * Принять и Отказать требуют второго нажатия (защита от случайного клика: «Принять» публикует объявление всем).
 */
public final class AdBoardPanel {
    private AdBoardPanel() {}

    private static final List<Ui.Btn> hits = new ArrayList<>();
    private static final Set<Screen> registeredScreens =
            Collections.newSetFromMap(new WeakHashMap<>());
    private static List<AdEntry> entries = new ArrayList<>();

    private static int confirmSlot = -1;
    private static int confirmAct = -1;
    private static long confirmUntil;
    private static int refreshTickCounter;
    private static boolean silentScanRequested;
    private static long silentScanStartedAt;
    private static long lastSilentScanAt;
    private static long silentScanDeadline;
    private static final long SILENT_SCAN_INTERVAL_MS = 30_000L;
    private static final Set<String> knownAds = new HashSet<>();
    private static boolean hasBaseline;
    private static int newAdsCount;

    public static boolean hasNewAds() { return newAdsCount > 0; }
    public static int newAdsCount() { return newAdsCount; }

    /** Opens the server board from the player's chat interaction. */
    public static void openFromChat(MinecraftClient mc) {
        if (mc == null || mc.player == null || mc.getNetworkHandler() == null) return;
        newAdsCount = 0;
        mc.getNetworkHandler().sendChatCommand("ad edit");
        mc.setScreen(null);
    }

    private static boolean isMediaProfile() {
        String profile = RpmOpsHudClient.config.activeProfile == null ? ""
                : RpmOpsHudClient.config.activeProfile.toLowerCase(java.util.Locale.ROOT);
        return profile.contains("сми") || profile.contains("радио");
    }

    private static void publishSnapshot(List<AdEntry> list) {
        Set<String> current = new HashSet<>();
        for (AdEntry e : list) current.add(e.author + "\u0000" + e.text);
        int discovered = 0;
        if (hasBaseline) {
            for (String key : current) if (!knownAds.contains(key)) discovered++;
        } else {
            // The first successful scan is also useful: surface the queue already waiting.
            discovered = current.size();
        }
        knownAds.clear();
        knownAds.addAll(current);
        hasBaseline = true;
        entries = list;
        if (discovered > 0) {
            newAdsCount = Math.min(99, newAdsCount + discovered);
            RpmOpsHudClient.toast("СМИ: обнаружено новых объявлений — " + discovered);
        }
    }

    /** Последнее количество объявлений, считанное из серверной очереди. */
    public static int cachedCount() { return entries.size(); }
    public static List<AdEntry> cachedEntries() { return new ArrayList<>(entries); }

    /**
     * Poll the server queue only while the media profile is active and no other
     * screen is in use. The temporary handled menu is captured and closed by the screen hook.
     */
    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.getNetworkHandler() == null) {
            silentScanRequested = false;
            return;
        }
        long now = System.currentTimeMillis();
        if (silentScanRequested) {
            if (now > silentScanDeadline) silentScanRequested = false;
            else return;
        }
        if (!isMediaProfile()) return;
        if (now - lastSilentScanAt < SILENT_SCAN_INTERVAL_MS) return;
        if (mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
        lastSilentScanAt = now;
        silentScanDeadline = now + 8_000L;
        silentScanRequested = true;
        mc.getNetworkHandler().sendChatCommand("ad edit");
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (silentScanRequested && screen instanceof HandledScreen<?> pendingMenu && isBoard(screen)) {
                // Only close the exact menu opened by our poll. Never close an unrelated
                // inventory/container if the server or player opens one during the scan.
                ScreenEvents.afterTick(screen).register(s -> {
                    if (silentScanRequested && client.currentScreen == s && client.player != null
                            && client.player.currentScreenHandler == pendingMenu.getScreenHandler()) {
                        refresh(client, pendingMenu);
                        silentScanRequested = false;
                        client.player.closeHandledScreen();
                    }
                });
                return;
            }
            if (!isBoard(screen)) return;
            HandledScreen<?> hs = (HandledScreen<?>) screen;
            entries = new ArrayList<>();
            hits.clear();
            refresh(client, hs);
            // The same handled screen can be reopened after cancelling the composer.
            // Avoid stacking duplicate render/click/tick listeners on that instance.
            if (!registeredScreens.add(screen)) return;
            ScreenEvents.afterTick(screen).register(s -> {
                if (++refreshTickCounter >= 5) {
                    refreshTickCounter = 0;
                    refresh(client, (HandledScreen<?>) s);
                }
            });
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> render(client, (HandledScreen<?>) s, ctx, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> !handleClick(mx, my, button));
        });
    }

    private static boolean isBoard(Screen screen) {
        return screen instanceof HandledScreen<?>
                && screen.getTitle().getString().contains(RpmOpsHudClient.config.adMenuTitle);
    }

    private static void refresh(MinecraftClient mc, HandledScreen<?> hs) {
        if (mc.player == null) return;
        List<AdEntry> list = new ArrayList<>();
        for (Slot s : hs.getScreenHandler().slots) {
            if (s.inventory instanceof PlayerInventory) continue;
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            AdEntry e = AdEntry.parse(s.id, ItemText.tooltip(mc, st));
            if (e != null) list.add(e);
        }
        publishSnapshot(list);
    }

    private static boolean confirming(int slot, int act, long now) {
        return confirmSlot == slot && confirmAct == act && now < confirmUntil;
    }

    private static void confirmOrRun(int slot, int act, Runnable r) {
        long now = System.currentTimeMillis();
        if (confirming(slot, act, now)) {
            confirmSlot = -1;
            r.run();
        } else {
            confirmSlot = slot;
            confirmAct = act;
            confirmUntil = now + 2500;
        }
    }

    private static void performAction(MinecraftClient mc, HandledScreen<?> hs, AdEntry expected,
                                      int button, SlotActionType type) {
        if (mc.interactionManager == null || mc.player == null
                || mc.currentScreen != hs
                || mc.player.currentScreenHandler != hs.getScreenHandler()) return;
        if (expected.slotId < 0 || expected.slotId >= hs.getScreenHandler().slots.size()) return;

        Slot slot = hs.getScreenHandler().getSlot(expected.slotId);
        ItemStack current = slot.getStack();
        AdEntry actual = current.isEmpty() ? null
                : AdEntry.parse(expected.slotId, ItemText.tooltip(mc, current));
        if (actual == null || !actual.author.equals(expected.author) || !actual.text.equals(expected.text)) {
            refresh(mc, hs);
            RpmOpsHudClient.toast("Объявление изменилось. Обновил очередь.");
            return;
        }
        mc.interactionManager.clickSlot(hs.getScreenHandler().syncId, expected.slotId, button, type, mc.player);
    }

    private static void render(MinecraftClient mc, HandledScreen<?> hs, DrawContext ctx, int mx, int my) {
        hits.clear();
        TextRenderer tr = mc.textRenderer;
        long now = System.currentTimeMillis();
        int free = (hs.width - 176) / 2 - 12;
        int pw = Math.max(130, Math.min(240, free));
        int x = 6;
        int y = 22;

        ctx.fill(x, y, x + pw, y + 24, 0xD00D1117);
        ctx.drawBorder(x, y, pw, 24, 0x33FFFFFF);
        ctx.drawText(tr, tr.trimToWidth("СМИ: очередь (" + entries.size() + ")", pw - 10), x + 6, y + 4, 0xFFE6EDF3, false);
        ctx.drawText(tr, tr.trimToWidth("Принять = публикация всем", pw - 10), x + 6, y + 14, 0xFF8B949E, false);
        y += 28;

        for (AdEntry e : entries) {
            List<OrderedText> lines = tr.wrapLines(Text.literal(e.text), pw - 12);
            int n = Math.min(4, lines.size());
            int h = 14 + n * 10 + 4 + 14 + 6;
            if (y + h > hs.height - 4) break;

            ctx.fill(x, y, x + pw, y + h, 0xD00D1117);
            ctx.drawBorder(x, y, pw, h, 0x22FFFFFF);
            ctx.drawText(tr, tr.trimToWidth(e.author, pw - 12), x + 6, y + 4, 0xFFE3B341, false);
            for (int i = 0; i < n; i++) ctx.drawText(tr, lines.get(i), x + 6, y + 14 + i * 10, 0xFFC9D1D9, false);

            int by = y + 14 + n * 10 + 4;
            int avail = pw - 12 - 8;
            int wE = avail * 30 / 100;
            int wA = avail * 40 / 100;
            int wR = avail - wE - wA;
            final int slotId = e.slotId;

            Ui.Btn edit = new Ui.Btn(x + 6, by, wE, 14, "Изм.", 0xFF1F6FEB,
                    () -> mc.setScreen(new AdComposerScreen(hs, e)));
            boolean cAcc = confirming(slotId, 1, now);
            Ui.Btn accept = new Ui.Btn(x + 6 + wE + 4, by, wA, 14, cAcc ? "Точно?" : "Принять",
                    cAcc ? 0xFFD29922 : 0xFF238636,
                    () -> confirmOrRun(slotId, 1, () -> performAction(mc, hs, e, 1, SlotActionType.QUICK_MOVE)));
            boolean cRej = confirming(slotId, 2, now);
            Ui.Btn reject = new Ui.Btn(x + 6 + wE + wA + 8, by, wR, 14, cRej ? "Точно?" : "Отказ",
                    cRej ? 0xFFD29922 : 0xFFB62324,
                    () -> confirmOrRun(slotId, 2, () -> performAction(mc, hs, e, 1, SlotActionType.PICKUP)));
            for (Ui.Btn b : new Ui.Btn[] {edit, accept, reject}) {
                Ui.drawBtn(ctx, tr, b, mx, my);
                hits.add(b);
            }
            y += h + 4;
        }
    }

    private static boolean handleClick(double mx, double my, int button) {
        if (button != 0) return false;
        for (Ui.Btn b : new ArrayList<>(hits)) {
            if (b.enabled && b.contains(mx, my)) {
                b.action.run();
                return true;
            }
        }
        return false;
    }
}
