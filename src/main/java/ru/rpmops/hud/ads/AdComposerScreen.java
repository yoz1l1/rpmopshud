package ru.rpmops.hud.ads;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.core.ItemText;

import java.util.List;

/** Конструктор объявления: тип, категория, название, цена, связь, проверка по правилам, палитра, история. */
public final class AdComposerScreen extends Screen {
    private static final int PANEL_H = 240;
    private static final String CODES = "0123456789abcdef";
    private static final int[] COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    private final Screen parent;
    private final ScreenHandler handler;
    private final AdEntry entry;
    private final HudConfig.AdSettings cfg;

    private int typeIdx;
    private int catIdx;
    private int contactIdx;
    private int historyIdx = -1;
    private boolean quote;
    private String nameVal = "";
    private String priceVal = "";
    private String finalVal = "";
    private String status = "";

    private TextFieldWidget nameField;
    private TextFieldWidget priceField;
    private TextFieldWidget finalField;
    private ButtonWidget typeBtn;
    private ButtonWidget catBtn;
    private ButtonWidget contactBtn;
    private ButtonWidget quoteBtn;
    private ButtonWidget sendBtn;

    private int panelX;
    private int panelY;
    private int panelW;
    private int paletteX;
    private int paletteY;

    public AdComposerScreen(HandledScreen<?> board, AdEntry entry) {
        super(Text.literal("Конструктор объявления"));
        this.parent = board;
        this.handler = board.getScreenHandler();
        this.entry = entry;
        this.cfg = RpmOpsHudClient.config.ads;
        this.quote = cfg.quoteNames;

        AdText.Parsed p = AdText.parse(entry.text, cfg);
        this.typeIdx = p.typeIdx >= 0 ? p.typeIdx : 0;
        this.catIdx = p.catIdx;
        this.nameVal = p.name;
        this.priceVal = p.price;
        this.finalVal = AdText.build(typeName(), catName(), nameVal, priceVal, contactVal(), quote);
    }

    private String typeName() { return cfg.types.get(typeIdx % cfg.types.size()); }

    private String catName() { return cfg.categories.get(catIdx % cfg.categories.size()); }

    private String contactVal() { return cfg.contacts.get(contactIdx % cfg.contacts.size()); }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        panelW = Math.min(360, width - 12);
        panelX = (width - panelW) / 2;
        panelY = Math.max(4, (height - PANEL_H) / 2);
        int x = panelX + 6;
        int w = panelW - 12;
        int y = panelY + 18;

        typeBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            typeIdx = (typeIdx + 1) % cfg.types.size();
            rebuild();
        }).dimensions(x, y, 110, 18).build());
        catBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            catIdx = (catIdx + 1) % cfg.categories.size();
            rebuild();
        }).dimensions(x + 114, y, w - 114, 18).build());

        y += 22;
        nameField = new TextFieldWidget(textRenderer, x, y, w - 104, 18, Text.literal("Название"));
        nameField.setMaxLength(100);
        nameField.setText(nameVal);
        nameField.setPlaceholder(Text.literal("Название / марка / описание"));
        nameField.setChangedListener(s -> {
            nameVal = s;
            rebuild();
        });
        addDrawableChild(nameField);

        priceField = new TextFieldWidget(textRenderer, x + w - 100, y, 100, 18, Text.literal("Цена"));
        priceField.setMaxLength(30);
        priceField.setText(priceVal);
        priceField.setPlaceholder(Text.literal("Цена"));
        priceField.setChangedListener(s -> {
            priceVal = s;
            rebuild();
        });
        addDrawableChild(priceField);

        y += 22;
        contactBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            contactIdx = (contactIdx + 1) % cfg.contacts.size();
            rebuild();
        }).dimensions(x, y, w - 64, 18).build());
        quoteBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            quote = !quote;
            rebuild();
        }).dimensions(x + w - 60, y, 60, 18).build());

        y += 22 + 24;
        finalField = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal("Итоговый текст"));
        finalField.setMaxLength(256);
        finalField.setText(finalVal);
        finalField.setChangedListener(s -> finalVal = s);
        addDrawableChild(finalField);

        y += 22;
        paletteX = x + 44;
        paletteY = y;

        int by = panelY + PANEL_H - 24;
        int gap = 4;
        int bw = (w - gap * 4) / 5;
        addDrawableChild(ButtonWidget.builder(Text.literal("Исправить"), b -> {
            finalVal = AdRules.autofix(finalVal);
            finalField.setText(finalVal);
        }).dimensions(x, by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Восстановить"), b -> {
            finalVal = entry.text;
            finalField.setText(finalVal);
        }).dimensions(x + (bw + gap), by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("История"), b -> nextHistory())
                .dimensions(x + (bw + gap) * 2, by, bw, 18).build());
        sendBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Отправить"), b -> send())
                .dimensions(x + (bw + gap) * 3, by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Отменить"), b -> close())
                .dimensions(x + (bw + gap) * 4, by, bw, 18).build());

        refreshLabels();
    }

    private void refreshLabels() {
        TextRenderer tr = textRenderer;
        typeBtn.setMessage(Text.literal("Тип: " + typeName()));
        String cat = catName().isBlank() ? "-" : catName();
        catBtn.setMessage(Text.literal(tr.trimToWidth("Категория: " + cat, catBtn.getWidth() - 8)));
        String contact = contactVal().isBlank() ? "нет" : contactVal();
        contactBtn.setMessage(Text.literal(tr.trimToWidth("Связь: " + contact, contactBtn.getWidth() - 8)));
        quoteBtn.setMessage(Text.literal(quote ? "Кавычки: да" : "Кавычки: нет"));
    }

    private void rebuild() {
        finalVal = AdText.build(typeName(), catName(), nameVal, priceVal, contactVal(), quote);
        if (finalField != null) finalField.setText(finalVal);
        if (typeBtn != null) refreshLabels();
    }

    private void nextHistory() {
        List<String> h = TemplateHistory.all();
        if (h.isEmpty()) {
            status = "История пока пуста";
            return;
        }
        historyIdx = (historyIdx + 1) % h.size();
        finalVal = h.get(historyIdx);
        finalField.setText(finalVal);
        status = "Шаблон " + (historyIdx + 1) + " из " + h.size();
    }

    private void send() {
        List<AdRules.Issue> issues = AdRules.check(finalVal, cfg);
        if (AdRules.hasError(issues) || finalVal.isBlank()) {
            status = "Исправь ошибки перед отправкой";
            return;
        }
        if (client == null || client.player == null || client.interactionManager == null) return;
        if (client.player.currentScreenHandler != handler) {
            status = "Меню объявлений закрыто. Открой /ad edit заново";
            return;
        }
        if (entry.slotId < 0 || entry.slotId >= handler.slots.size()) {
            status = "Исходный слот больше недоступен";
            return;
        }
        Slot slot = handler.getSlot(entry.slotId);
        ItemStack st = slot.getStack();
        AdEntry now = st.isEmpty() ? null : AdEntry.parse(entry.slotId, ItemText.tooltip(client, st));
        if (now == null || !now.author.equals(entry.author) || !now.text.equals(entry.text)) {
            status = "Объявление уже изменилось или обработано";
            return;
        }
        String text = finalVal.trim();
        // ЛКМ по объявлению (сервер ждёт новый текст в чате), затем закрываем меню и пишем текст
        client.interactionManager.clickSlot(handler.syncId, entry.slotId, 0, SlotActionType.PICKUP, client.player);
        TemplateHistory.add(text);
        AdSender.schedule(text, RpmOpsHudClient.config.adEditChatDelayTicks, client.getNetworkHandler());
        client.player.closeHandledScreen();
        client.setScreen(null);
    }

    /**
     * Cancel only the local editor and return to the still-open server board.
     * Closing the handled screen here would discard the user's place in /ad edit.
     */
    @Override
    public void close() {
        if (client == null) return;
        if (client.player != null && client.player.currentScreenHandler == handler) {
            client.setScreen(parent);
        } else {
            client.setScreen(null);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        // фон рисуем сами в render()
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        TextRenderer tr = textRenderer;
        ctx.fill(0, 0, width, height, 0x99000000);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + PANEL_H, 0xF00D1117);
        ctx.drawBorder(panelX, panelY, panelW, PANEL_H, 0x44FFFFFF);

        int x = panelX + 6;
        int w = panelW - 12;
        ctx.drawText(tr, "Конструктор объявления", x, panelY + 6, 0xFFE6EDF3, false);
        String who = "Автор: " + entry.author;
        ctx.drawText(tr, who, panelX + panelW - 6 - tr.getWidth(who), panelY + 6, 0xFF8B949E, false);

        // исходный текст игрока
        int oy = panelY + 18 + 22 + 22 + 3;
        List<OrderedText> orig = tr.wrapLines(Text.literal("Исходный: " + entry.text), w);
        for (int i = 0; i < Math.min(2, orig.size()); i++) {
            ctx.drawText(tr, orig.get(i), x, oy + i * 10, 0xFF8B949E, false);
        }

        // палитра
        ctx.drawText(tr, "Цвета:", x, paletteY + 3, 0xFF8B949E, false);
        String hover = "";
        if (cfg.allowColors) {
            for (int i = 0; i < 16; i++) {
                int sx = paletteX + i * 15;
                ctx.fill(sx, paletteY, sx + 13, paletteY + 13, 0xFF000000 | COLORS[i]);
                ctx.drawBorder(sx, paletteY, 13, 13, 0x66FFFFFF);
                if (mx >= sx && mx < sx + 13 && my >= paletteY && my < paletteY + 13) hover = "&" + CODES.charAt(i);
            }
            if (!hover.isEmpty()) ctx.drawText(tr, hover, paletteX + 16 * 15 + 2, paletteY + 3, 0xFFFFFFFF, false);
        } else {
            ctx.drawText(tr, "отключены в конфиге", paletteX, paletteY + 3, 0xFF6E7681, false);
        }

        // счётчик длины
        String counter = finalVal.length() + "/" + cfg.maxLength;
        int cc = finalVal.length() > cfg.maxLength ? 0xFFF85149 : 0xFF8B949E;
        ctx.drawText(tr, counter, panelX + panelW - 6 - tr.getWidth(counter), paletteY + 16, cc, false);

        // предпросмотр
        int py = paletteY + 16;
        ctx.drawText(tr, "Предпросмотр:", x, py, 0xFF8B949E, false);
        List<OrderedText> prev = tr.wrapLines(Text.literal(finalVal.replace('&', '\u00A7')), w);
        for (int i = 0; i < Math.min(3, prev.size()); i++) {
            ctx.drawText(tr, prev.get(i), x, py + 10 + i * 10, 0xFFFFFFFF, false);
        }

        // проверка по правилам
        List<AdRules.Issue> issues = AdRules.check(finalVal, cfg);
        int iy = py + 10 + 30 + 4;
        int shown = 0;
        for (AdRules.Issue is : issues) {
            if (shown >= 2) break;
            ctx.drawText(tr, tr.trimToWidth("! " + is.message, w), x, iy + shown * 10,
                    is.error ? 0xFFF85149 : 0xFFE3B341, false);
            shown++;
        }
        if (issues.isEmpty()) {
            ctx.drawText(tr, "Замечаний нет", x, iy, 0xFF3FB950, false);
        } else if (issues.size() > shown) {
            ctx.drawText(tr, "...и ещё " + (issues.size() - shown), x, iy + shown * 10, 0xFF8B949E, false);
        }
        if (!status.isEmpty()) {
            ctx.drawText(tr, tr.trimToWidth(status, w), x, panelY + PANEL_H - 36, 0xFF58A6FF, false);
        }

        if (sendBtn != null) sendBtn.active = !AdRules.hasError(issues) && !finalVal.isBlank();
        super.render(ctx, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && cfg.allowColors) {
            for (int i = 0; i < 16; i++) {
                int sx = paletteX + i * 15;
                if (mx >= sx && mx < sx + 13 && my >= paletteY && my < paletteY + 13) {
                    finalField.write("&" + CODES.charAt(i));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
