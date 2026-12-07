package ru.rpmops.hud.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;

public final class MainMenuScreen extends Screen {
    private String page = "Обзор";
    private int panelX, panelY, panelW, panelH;

    public MainMenuScreen() {
        super(Text.literal("RPM Ops HUD"));
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        clearChildren();
        panelW = Math.min(520, width - 32);
        panelH = Math.min(330, height - 32);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int tabY = panelY + 48;
        int tabX = panelX + 16;
        String[] tabs = {"Обзор", "Персонализация", "Профили", "Руководство"};
        for (String tab : tabs) {
            final String selected = tab;
            addDrawableChild(ButtonWidget.builder(Text.literal(tab), b -> { page = selected; init(); })
                    .dimensions(tabX, tabY, 116, 20).build());
            tabX += 120;
        }

        int x = panelX + 20;
        int y = panelY + 82;
        int w = panelW - 40;
        if (page.equals("Обзор")) {
            addButton("Открыть настройки управления и биндов", x, y, w,
                    () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
            y += 26;
            addButton(RpmOpsHudClient.config.dnd ? "Не беспокоить: ВКЛ" : "Не беспокоить: ВЫКЛ",
                    x, y, w, RpmOpsHudClient::toggleDnd);
            y += 26;
            addButton("Переключить профиль", x, y, w, RpmOpsHudClient::cycleProfile);
            y += 34;
            addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                    .dimensions(x, y, w, 20).build());
        } else if (page.equals("Персонализация")) {
            HudConfig c = RpmOpsHudClient.config;
            addButton("Прозрачность: " + c.opacity + "%  (нажми для +5)", x, y, w, () -> {
                c.opacity = c.opacity >= 100 ? 35 : c.opacity + 5; c.save(); init();
            });
            y += 26;
            addButton("Ширина карточек: " + c.cardWidth + " px  (изменить)", x, y, w, () -> {
                c.cardWidth = c.cardWidth >= 300 ? 170 : c.cardWidth + 10; c.save(); init();
            });
            y += 26;
            addButton("Количество карточек: " + c.maxCards + "  (изменить)", x, y, w, () -> {
                c.maxCards = c.maxCards >= 6 ? 1 : c.maxCards + 1; c.save(); init();
            });
            y += 26;
            addButton("Звук уведомлений: " + (c.soundEnabled ? "ВКЛ" : "ВЫКЛ"), x, y, w, () -> {
                c.soundEnabled = !c.soundEnabled; c.save(); init();
            });
            y += 26;
            addButton("Скрывать дубли вызовов в чате: " + (c.hideChatDuplicates ? "ДА" : "НЕТ"), x, y, w, () -> {
                c.hideChatDuplicates = !c.hideChatDuplicates; c.save(); init();
            });
        } else if (page.equals("Профили")) {
            for (HudConfig.Profile profile : RpmOpsHudClient.config.profiles) {
                final String name = profile.name;
                addButton((name.equals(RpmOpsHudClient.config.activeProfile) ? "● " : "") + name,
                        x, y, w, () -> { RpmOpsHudClient.setProfile(name); init(); });
                y += 26;
            }
        } else {
            addDrawableChild(ButtonWidget.builder(Text.literal("Вызовы: сообщения чата создают карточки; срок — 5 минут."),
                    b -> {}).dimensions(x, y, w, 20).build());
            y += 26;
            addDrawableChild(ButtonWidget.builder(Text.literal("Принятие открывает штатное меню /calls и выбирает вызов."),
                    b -> {}).dimensions(x, y, w, 20).build());
            y += 26;
            addDrawableChild(ButtonWidget.builder(Text.literal("СМИ: открой /ad edit для просмотра очереди объявлений."),
                    b -> {}).dimensions(x, y, w, 20).build());
            y += 26;
            addDrawableChild(ButtonWidget.builder(Text.literal("F8 — это меню. Все клавиши меняются в Управление."),
                    b -> {}).dimensions(x, y, w, 20).build());
        }
    }

    private void addButton(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(x, y, w, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx, mouseX, mouseY, delta);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20D1117);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 3, 0xFF3B82F6);
        ctx.drawBorder(panelX, panelY, panelW, panelH, 0x557C91A8);
        ctx.drawText(textRenderer, "RPM OPS  /  DISPATCH CONSOLE", panelX + 18, panelY + 14, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Клиентская панель управления RP-процессами", panelX + 18, panelY + 29, 0xFF8B949E, false);
        super.render(ctx, mouseX, mouseY, delta);
    }
}
