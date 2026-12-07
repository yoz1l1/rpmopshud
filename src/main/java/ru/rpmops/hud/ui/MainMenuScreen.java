package ru.rpmops.hud.ui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;

import java.util.ArrayList;
import java.util.List;

public final class MainMenuScreen extends Screen {
    private String page = "Обзор";
    private int panelX, panelY, panelW, panelH;
    private boolean dragging;
    private double dragX, dragY;
    private long openedAt;
    private double profilePosition;
    private double profileFrom;
    private double profileTo;
    private long profileAnimAt;
    private String profileNotice = "";
    private long profileNoticeAt;
    private final List<Ui.Btn> buttons = new ArrayList<>();
    private final List<String> tabs = List.of("Обзор", "Вызовы", "Внешний вид", "Профили", "Руководство");

    public MainMenuScreen() { this("Обзор"); }
    public MainMenuScreen(String startPage) { super(Text.literal("RPM Ops HUD")); this.page = startPage == null ? "Обзор" : startPage; }
    @Override public boolean shouldPause() { return false; }

    @Override protected void init() {
        panelW = Math.min(570, width - 28);
        panelH = Math.min(390, height - 28);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        openedAt = System.currentTimeMillis();
        profilePosition = profileIndex(RpmOpsHudClient.config.activeProfile);
        profileFrom = profileTo = profilePosition;
        rebuildButtons();
    }

    private void rebuildButtons() {
        buttons.clear();
        int x = panelX + 24, y = panelY + 126, w = panelW - 48;
        if (page.equals("Обзор")) {
            button(x, y, w, "⌘   Управление клавишами и биндами", 0xFF24364A,
                    () -> client.setScreen(new ControlsOptionsScreen(this, client.options))); y += 54;
            button(x, y, w, "◉   Не беспокоить: " + (RpmOpsHudClient.config.dnd ? "ВКЛЮЧЕНО" : "ВЫКЛЮЧЕНО"),
                    RpmOpsHudClient.config.dnd ? 0xFF245B50 : 0xFF24364A, RpmOpsHudClient::toggleDnd); y += 54;
            button(x, y, w, "◈   Выбрать рабочий профиль", 0xFF24364A, () -> { page = "Профили"; rebuildButtons(); }); y += 54;
            button(x, y, w, "×   Закрыть панель", 0xFF3B2932, this::close);
        } else if (page.equals("Вызовы")) {
            List<ru.rpmops.hud.model.CallCard> calls = RpmOpsHudClient.CARDS.visible();
            if (calls.isEmpty()) {
                button(x, y, w, "✓   Активных вызовов нет", 0xFF1E3B36, () -> {});
            } else {
                int shown = 0;
                for (ru.rpmops.hud.model.CallCard call : calls) {
                    if (shown >= 3) break;
                    final ru.rpmops.hud.model.CallCard selected = call;
                    String summary = selected.caller + "  ·  " + selected.faction + "  ·  " + selected.reason;
                    buttons.add(new Ui.Btn(x, y, w, 26,
                            "✚   " + textRenderer.trimToWidth(summary, w - 42), 0xFF1D3042, () -> {}));
                    y += 30;
                    int half = (w - 8) / 2;
                    buttons.add(new Ui.Btn(x, y, half, 24, "Принять", 0xFF176B4B,
                            () -> RpmOpsHudClient.ACCEPTOR.start(selected)));
                    buttons.add(new Ui.Btn(x + half + 8, y, half, 24, "Скрыть карточку", 0xFF5A3038, () -> {
                        selected.hidden = true;
                        RpmOpsHudClient.toast("Карточка скрыта. Серверный вызов не отменён.");
                        rebuildButtons();
                    }));
                    y += 32;
                    shown++;
                }
                if (calls.size() > shown) {
                    button(x, y, w, "Ещё вызовы: " + (calls.size() - shown), 0xFF24364A, () -> {});
                }
            }
        } else if (page.equals("Внешний вид")) {
            HudConfig c = RpmOpsHudClient.config;
            button(x, y, w, "◐   Прозрачность интерфейса: " + c.opacity + "%", 0xFF24364A,
                    () -> { c.opacity = c.opacity >= 100 ? 35 : c.opacity + 5; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "▤   Ширина карточек: " + c.cardWidth + " px", 0xFF24364A,
                    () -> { c.cardWidth = c.cardWidth >= 300 ? 170 : c.cardWidth + 10; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "▦   Количество карточек: " + c.maxCards, 0xFF24364A,
                    () -> { c.maxCards = c.maxCards >= 6 ? 1 : c.maxCards + 1; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "♫   Звуковые уведомления: " + (c.soundEnabled ? "ВКЛ" : "ВЫКЛ"), 0xFF24364A,
                    () -> { c.soundEnabled = !c.soundEnabled; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "◌   Скрывать дубли вызовов: " + (c.hideChatDuplicates ? "ДА" : "НЕТ"), 0xFF24364A,
                    () -> { c.hideChatDuplicates = !c.hideChatDuplicates; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); });
        } else if (page.equals("Профили")) {
            // Profile carousel is rendered independently.
        } else {
            button(x, y, w, "01   Вызовы из чата превращаются в карточки с таймером", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "02   Принятие работает через штатное меню /calls", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "03   Очередь СМИ читается из открытого меню /ad edit", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "F8   Открыть планшет · звук вызова: опыт (experience orb pickup)", 0xFF24364A, () -> {});
        }
    }

    private void button(int x, int y, int w, String label, int color, Runnable action) {
        buttons.add(new Ui.Btn(x, y, w, 38, label, color, action));
    }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx, mouseX, mouseY, delta);
        float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 190f);
        int alpha = (int)(238 * (1f - (1f - t) * (1f - t)));
        int panel = (alpha << 24) | 0x0C1420;
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, panel);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 4, 0xFF4CC9F0);
        ctx.fill(panelX, panelY + 4, panelX + 5, panelY + panelH, 0xFF286D91);
        ctx.drawBorder(panelX, panelY, panelW, panelH, 0x995B7894);
        ctx.drawText(textRenderer, "RPM", panelX + 24, panelY + 18, 0xFF55D8F2, true);
        ctx.drawText(textRenderer, "OPS  /  DISPATCH CENTER", panelX + 60, panelY + 18, 0xFFF0F6FC, false);
        ctx.drawText(textRenderer, "ПАНЕЛЬ УПРАВЛЕНИЯ  •  " + RpmOpsHudClient.config.activeProfile.toUpperCase(),
                panelX + 24, panelY + 38, 0xFF8DA8BE, false);
        ctx.fill(panelX + 24, panelY + 58, panelX + panelW - 24, panelY + 59, 0x554F718A);

        int tx = panelX + 24;
        for (String tab : tabs) {
            int tw = Math.max(82, textRenderer.getWidth(tab) + 24);
            boolean selected = page.equals(tab);
            boolean hover = mouseX >= tx && mouseX <= tx + tw && mouseY >= panelY + 76 && mouseY <= panelY + 108;
            ctx.fill(tx, panelY + 76, tx + tw, panelY + 108,
                    selected ? 0xFF174D65 : (hover ? 0xFF263D50 : 0xCC172535));
            if (selected) ctx.fill(tx, panelY + 105, tx + tw, panelY + 108, 0xFF4CC9F0);
            ctx.drawText(textRenderer, tab, tx + 12, panelY + 88, selected ? 0xFFFFFFFF : 0xFF9FB4C7, false);
            tx += tw + 8;
        }
        if (page.equals("Профили")) renderProfiles(ctx, mouseX, mouseY);
        for (Ui.Btn b : buttons) Ui.drawBtn(ctx, textRenderer, b, mouseX, mouseY);
        ctx.drawText(textRenderer, "RPM OPS HUD  •  Fabric 1.20.4", panelX + 24,
                panelY + panelH - 20, 0xFF647E94, false);
        super.render(ctx, mouseX, mouseY, delta);
    }


    private int profileIndex(String name) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        for (int i = 0; i < profiles.size(); i++) if (profiles.get(i).name.equals(name)) return i;
        return 0;
    }

    private void renderProfiles(DrawContext ctx, int mx, int my) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        if (profiles.isEmpty()) return;
        long now = System.currentTimeMillis();
        double t = Math.min(1.0, (now - profileAnimAt) / 360.0);
        double eased = 1.0 - Math.pow(1.0 - t, 3.0);
        double position = profileFrom + (profileTo - profileFrom) * eased;
        profilePosition = position;
        int center = panelX + panelW / 2;
        int cy = panelY + 214;
        ctx.drawText(textRenderer, "ВЫБЕРИ РАБОЧИЙ ПРОФИЛЬ", panelX + 24, panelY + 128, 0xFF8DA8BE, false);
        ctx.drawText(textRenderer, "Нажми на карточку, чтобы переключиться", panelX + 24, panelY + 141, 0xFF607D93, false);

        int count = Math.min(3, profiles.size());
        for (int i = 0; i < count; i++) {
            double offset = i - position;
            while (offset > count / 2.0) offset -= count;
            while (offset < -count / 2.0) offset += count;
            if (Math.abs(offset) > 1.05) continue;
            double distance = Math.min(1.0, Math.abs(offset));
            double scale = 1.0 - 0.22 * distance;
            int cw = (int)(164 * scale), ch = (int)(112 * scale);
            int x = center + (int)(offset * 151) - cw / 2;
            int y = cy - ch / 2 + (int)(distance * 8);
            boolean active = Math.abs(offset) < 0.08 && t >= 1.0;
            boolean hover = mx >= x && mx <= x + cw && my >= y && my <= y + ch;
            int bg = active ? 0xFF153D4C : hover ? 0xFF263B4E : 0xFF172535;
            ctx.fill(x, y, x + cw, y + ch, bg);
            ctx.fill(x, y, x + cw, y + 3, active ? 0xFF4CC9F0 : 0xFF35536A);
            ctx.drawBorder(x, y, cw, ch, active ? 0xFF4CC9F0 : 0x885B7894);
            String icon = profileIcon(profiles.get(i).name);
            ctx.drawText(textRenderer, icon, x + (cw - textRenderer.getWidth(icon)) / 2, y + 17,
                    active ? 0xFF7BE2F7 : 0xFF9BB4C8, true);
            String name = textRenderer.trimToWidth(profiles.get(i).name, cw - 14);
            ctx.drawText(textRenderer, name, x + (cw - textRenderer.getWidth(name)) / 2, y + 52, 0xFFF0F6FC, true);
            String subtitle = profileSubtitle(profiles.get(i).name);
            ctx.drawText(textRenderer, subtitle, x + (cw - textRenderer.getWidth(subtitle)) / 2, y + 68,
                    active ? 0xFF8CE4D0 : 0xFF829BAF, false);
            if (active) {
                String tag = "УСТАНОВЛЕН";
                ctx.drawText(textRenderer, tag, x + (cw - textRenderer.getWidth(tag)) / 2, y + 88, 0xFF61DDB4, true);
            }
        }
        if (now - profileNoticeAt < 2400 && !profileNotice.isEmpty()) {
            float fade = Math.min(1f, (2400 - (now - profileNoticeAt)) / 350f);
            int alpha = Math.max(0, Math.min(255, (int)(255 * fade)));
            int color = (alpha << 24) | 0x006FE0B2;
            String notice = "✦  " + profileNotice;
            String shown = textRenderer.trimToWidth(notice, panelW - 48);
            ctx.drawText(textRenderer, shown, center - textRenderer.getWidth(shown) / 2, panelY + 296, color, true);
        } else {
            ctx.drawText(textRenderer, "ПРОФИЛЬ ПРИМЕНЯЕТСЯ СРАЗУ И СОХРАНЯЕТСЯ", panelX + 24,
                    panelY + 296, 0xFF607D93, false);
        }
    }

    private String profileIcon(String name) {
        String n = name.toLowerCase(java.util.Locale.ROOT);
        if (n.contains("больниц")) return "✚";
        if (n.contains("цпд") || n.contains("полиц")) return "⚑";
        if (n.contains("сми") || n.contains("радио")) return "◈";
        return "◆";
    }

    private String profileSubtitle(String name) {
        String n = name.toLowerCase(java.util.Locale.ROOT);
        if (n.contains("больниц")) return "МЕДИЦИНА";
        if (n.contains("цпд") || n.contains("полиц")) return "ПРАВОПОРЯДОК";
        if (n.contains("сми") || n.contains("радио")) return "МЕДИАЦЕНТР";
        return "РАБОЧИЙ РЕЖИМ";
    }

    private boolean clickProfile(double mx, double my) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        int count = Math.min(3, profiles.size());
        if (count == 0) return false;
        int center = panelX + panelW / 2;
        int cy = panelY + 214;
        for (int i = 0; i < count; i++) {
            double offset = i - profilePosition;
            while (offset > count / 2.0) offset -= count;
            while (offset < -count / 2.0) offset += count;
            if (Math.abs(offset) > 1.05) continue;
            double distance = Math.min(1.0, Math.abs(offset));
            double scale = 1.0 - 0.22 * distance;
            int cw = (int)(164 * scale), ch = (int)(112 * scale);
            int x = center + (int)(offset * 151) - cw / 2;
            int y = cy - ch / 2 + (int)(distance * 8);
            if (mx < x || mx > x + cw || my < y || my > y + ch) continue;
            if (Math.abs(offset) < 0.12) return true;
            int current = profileIndex(RpmOpsHudClient.config.activeProfile);
            int shift = i - current;
            if (shift > count / 2) shift -= count;
            if (shift < -count / 2) shift += count;
            profileFrom = profilePosition;
            profileTo = profilePosition + shift;
            profileAnimAt = System.currentTimeMillis();
            RpmOpsHudClient.setProfile(profiles.get(i).name);
            profileNotice = "Профиль «" + profiles.get(i).name + "» установлен";
            profileNoticeAt = profileAnimAt;
            return true;
        }
        return false;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int tx = panelX + 24;
        for (String tab : tabs) {
            int tw = Math.max(82, textRenderer.getWidth(tab) + 24);
            if (mouseX >= tx && mouseX <= tx + tw && mouseY >= panelY + 76 && mouseY <= panelY + 108) {
                page = tab; rebuildButtons(); return true;
            }
            tx += tw + 8;
        }
        if (page.equals("Профили") && clickProfile(mouseX, mouseY)) return true;
        for (Ui.Btn b : buttons) if (b.contains(mouseX, mouseY)) { b.action.run(); return true; }
        if (mouseX >= panelX && mouseX <= panelX + panelW && mouseY >= panelY && mouseY <= panelY + 58) {
            dragging = true; dragX = mouseX - panelX; dragY = mouseY - panelY; return true;
        }
        return true;
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging && button == 0) {
            panelX = Math.max(0, Math.min(width - panelW, (int)(mouseX - dragX)));
            panelY = Math.max(0, Math.min(height - panelH, (int)(mouseY - dragY)));
            rebuildButtons(); return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging) { dragging = false; return true; }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
