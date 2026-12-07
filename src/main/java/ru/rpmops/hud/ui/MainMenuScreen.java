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
    private final List<Ui.Btn> buttons = new ArrayList<>();
    private final List<String> tabs = List.of("Обзор", "Внешний вид", "Профили", "Помощь");

    public MainMenuScreen() { super(Text.literal("RPM Ops HUD")); }
    @Override public boolean shouldPause() { return false; }

    @Override protected void init() {
        panelW = Math.min(570, width - 28);
        panelH = Math.min(390, height - 28);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        openedAt = System.currentTimeMillis();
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
            button(x, y, w, "⇄   Переключить рабочий профиль", 0xFF24364A, RpmOpsHudClient::cycleProfile); y += 54;
            button(x, y, w, "×   Закрыть панель", 0xFF3B2932, this::close);
        } else if (page.equals("Внешний вид")) {
            HudConfig c = RpmOpsHudClient.config;
            button(x, y, w, "◐   Прозрачность интерфейса: " + c.opacity + "%", 0xFF24364A,
                    () -> { c.opacity = c.opacity >= 100 ? 35 : c.opacity + 5; c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "▤   Ширина карточек: " + c.cardWidth + " px", 0xFF24364A,
                    () -> { c.cardWidth = c.cardWidth >= 300 ? 170 : c.cardWidth + 10; c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "▦   Количество карточек: " + c.maxCards, 0xFF24364A,
                    () -> { c.maxCards = c.maxCards >= 6 ? 1 : c.maxCards + 1; c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "♫   Звуковые уведомления: " + (c.soundEnabled ? "ВКЛ" : "ВЫКЛ"), 0xFF24364A,
                    () -> { c.soundEnabled = !c.soundEnabled; c.save(); rebuildButtons(); }); y += 48;
            button(x, y, w, "◌   Скрывать дубли вызовов: " + (c.hideChatDuplicates ? "ДА" : "НЕТ"), 0xFF24364A,
                    () -> { c.hideChatDuplicates = !c.hideChatDuplicates; c.save(); rebuildButtons(); });
        } else if (page.equals("Профили")) {
            for (HudConfig.Profile profile : RpmOpsHudClient.config.profiles) {
                String name = profile.name;
                button(x, y, w, (name.equals(RpmOpsHudClient.config.activeProfile) ? "●  " : "○  ") + name,
                        name.equals(RpmOpsHudClient.config.activeProfile) ? 0xFF174E49 : 0xFF24364A,
                        () -> { RpmOpsHudClient.setProfile(name); rebuildButtons(); });
                y += 48;
            }
        } else {
            button(x, y, w, "01   Вызовы из чата превращаются в карточки на 5 минут", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "02   Принятие работает через штатное меню /calls", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "03   Очередь СМИ читается из меню /ad edit", 0xFF24364A, () -> {}); y += 48;
            button(x, y, w, "F8   Открыть эту панель · клавиши меняются в Управлении", 0xFF24364A, () -> {});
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
        for (Ui.Btn b : buttons) Ui.drawBtn(ctx, textRenderer, b, mouseX, mouseY);
        ctx.drawText(textRenderer, "RPM OPS HUD  •  Fabric 1.20.4", panelX + 24,
                panelY + panelH - 20, 0xFF647E94, false);
        super.render(ctx, mouseX, mouseY, delta);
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
