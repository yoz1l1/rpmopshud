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

/** Рабочее место редактора СМИ: исходник, конструктор, предпросмотр и проверка. */
public final class AdComposerScreen extends Screen {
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
    private ButtonWidget saveBtn;

    private int panelX, panelY, panelW, panelH;
    private int paletteX, paletteY, paletteStep, paletteCell;

    public AdComposerScreen(HandledScreen<?> board, AdEntry entry) {
        super(Text.literal("Редактор объявлений СМИ"));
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

    @Override public boolean shouldPause() { return false; }

    @Override
    protected void init() {
        panelW = Math.min(620, Math.max(300, width - 20));
        panelH = Math.min(344, Math.max(300, height - 12));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        int x = panelX + 14;
        int w = panelW - 28;
        int y = panelY + 66;

        typeBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            typeIdx = (typeIdx + 1) % cfg.types.size();
            rebuild();
        }).dimensions(x, y, Math.min(164, w / 3), 20).build());
        int typeW = Math.min(164, w / 3);
        catBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            catIdx = (catIdx + 1) % cfg.categories.size();
            rebuild();
        }).dimensions(x + typeW + 6, y, w - typeW - 6, 20).build());

        y += 26;
        int priceW = Math.min(142, w / 3);
        nameField = new TextFieldWidget(textRenderer, x, y, w - priceW - 6, 20, Text.literal("Название"));
        nameField.setMaxLength(120);
        nameField.setText(nameVal);
        nameField.setPlaceholder(Text.literal("Название / марка / описание"));
        nameField.setChangedListener(s -> { nameVal = s; rebuild(); });
        addDrawableChild(nameField);

        priceField = new TextFieldWidget(textRenderer, x + w - priceW, y, priceW, 20, Text.literal("Цена"));
        priceField.setMaxLength(32);
        priceField.setText(priceVal);
        priceField.setPlaceholder(Text.literal("Цена / договорная"));
        priceField.setChangedListener(s -> { priceVal = s; rebuild(); });
        addDrawableChild(priceField);

        y += 26;
        int quoteW = Math.min(112, w / 3);
        contactBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            contactIdx = (contactIdx + 1) % cfg.contacts.size();
            rebuild();
        }).dimensions(x, y, w - quoteW - 6, 20).build());
        quoteBtn = addDrawableChild(ButtonWidget.builder(Text.literal(""), b -> {
            quote = !quote;
            rebuild();
        }).dimensions(x + w - quoteW, y, quoteW, 20).build());

        y += 26;
        finalField = new TextFieldWidget(textRenderer, x, y, w, 20, Text.literal("Итоговый текст"));
        finalField.setMaxLength(256);
        finalField.setText(finalVal);
        finalField.setPlaceholder(Text.literal("Итоговое объявление — можно отредактировать вручную"));
        finalField.setChangedListener(s -> finalVal = s);
        addDrawableChild(finalField);

        paletteStep = Math.max(10, Math.min(15, (w - 64) / 16));
        paletteCell = paletteStep - 2;
        paletteX = x + 54;
        paletteY = y + 25;

        int by = panelY + panelH - 24;
        int gap = 4;
        int saveW = Math.min(138, w / 3);
        int bw = (w - gap * 5 - saveW) / 5;
        addDrawableChild(ButtonWidget.builder(Text.literal("Исправить"), b -> {
            finalVal = AdRules.autofix(finalVal);
            finalField.setText(finalVal);
            status = "Косметическая автоправка применена. Проверь смысл.";
        }).dimensions(x, by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Проверить"), b -> {
            List<AdRules.Issue> found = AdRules.check(finalVal, cfg);
            long errors = found.stream().filter(issue -> issue.error).count();
            status = errors == 0 ? "Проверка завершена: критичных ошибок нет. Перепроверь вручную."
                    : "Проверка завершена: критичных замечаний — " + errors + ".";
        }).dimensions(x + bw + gap, by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Исходный"), b -> {
            finalVal = entry.text;
            finalField.setText(finalVal);
            status = "Восстановлен исходный текст.";
        }).dimensions(x + (bw + gap) * 2, by, bw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("История"), b -> nextHistory())
                .dimensions(x + (bw + gap) * 3, by, bw, 18).build());
        saveBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить изменения"), b -> saveChanges())
                .dimensions(x + (bw + gap) * 4, by, saveW, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), b -> close())
                .dimensions(x + (bw + gap) * 4 + saveW + gap, by,
                        Math.max(38, w - ((bw + gap) * 4 + saveW + gap)), 18).build());
        refreshLabels();
    }

    private void refreshLabels() {
        TextRenderer tr = textRenderer;
        typeBtn.setMessage(Text.literal(tr.trimToWidth("Тип: " + typeName(), typeBtn.getWidth() - 8)));
        String cat = catName().isBlank() ? "без категории" : catName();
        catBtn.setMessage(Text.literal(tr.trimToWidth("Категория: " + cat, catBtn.getWidth() - 8)));
        String contact = contactVal().isBlank() ? "Связь: не указана" : "Связь: " + contactVal();
        contactBtn.setMessage(Text.literal(tr.trimToWidth(contact, contactBtn.getWidth() - 8)));
        quoteBtn.setMessage(Text.literal(quote ? "Кавычки: вкл." : "Кавычки: выкл."));
    }

    private void rebuild() {
        finalVal = AdText.build(typeName(), catName(), nameVal, priceVal, contactVal(), quote);
        if (finalField != null) finalField.setText(finalVal);
        if (typeBtn != null) refreshLabels();
    }

    private void nextHistory() {
        List<String> h = TemplateHistory.all();
        if (h.isEmpty()) { status = "История пока пуста."; return; }
        historyIdx = (historyIdx + 1) % h.size();
        finalVal = h.get(historyIdx);
        finalField.setText(finalVal);
        status = "Шаблон " + (historyIdx + 1) + " из " + h.size();
    }

    private void saveChanges() {
        List<AdRules.Issue> issues = AdRules.check(finalVal, cfg);
        if (AdRules.hasError(issues) || finalVal.isBlank()) {
            status = "Есть критичные ошибки. Сначала исправь их.";
            return;
        }
        if (client == null || client.player == null || client.interactionManager == null) return;
        if (client.player.currentScreenHandler != handler) {
            status = "Меню объявлений закрыто. Открой /ad edit заново.";
            return;
        }
        if (entry.slotId < 0 || entry.slotId >= handler.slots.size()) {
            status = "Исходный слот больше недоступен.";
            return;
        }
        Slot slot = handler.getSlot(entry.slotId);
        ItemStack st = slot.getStack();
        AdEntry now = st.isEmpty() ? null : AdEntry.parse(entry.slotId, ItemText.tooltip(client, st));
        if (now == null || !now.author.equals(entry.author) || !now.text.equals(entry.text)) {
            status = "Объявление уже изменилось или обработано. Обнови очередь.";
            return;
        }
        String text = finalVal.trim();
        client.interactionManager.clickSlot(handler.syncId, entry.slotId, 0, SlotActionType.PICKUP, client.player);
        TemplateHistory.add(text);
        AdSender.schedule(text, RpmOpsHudClient.config.adEditChatDelayTicks, client.getNetworkHandler());
        client.player.closeHandledScreen();
        client.setScreen(null);
    }

    @Override
    public void close() {
        if (client == null) return;
        if (client.player != null && client.player.currentScreenHandler == handler) client.setScreen(parent);
        else client.setScreen(null);
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {}

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        TextRenderer tr = textRenderer;
        List<AdRules.Issue> issues = AdRules.check(finalVal, cfg);
        ctx.fill(0, 0, width, height, 0xB8000000);
        // Layered surface with a restrained accent rail.
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20C1420);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + 2, 0xFF5B91D8);
        ctx.drawBorder(panelX, panelY, panelW, panelH, 0x665D7898);

        int x = panelX + 14;
        int w = panelW - 28;
        ctx.drawText(tr, "РЕДАКТОР ОБЪЯВЛЕНИЙ", x, panelY + 9, 0xFFF0F5FC, true);
        String who = "АВТОР  " + entry.author;
        ctx.drawText(tr, tr.trimToWidth(who, w / 2), panelX + panelW - 14 - tr.getWidth(tr.trimToWidth(who, w / 2)),
                panelY + 9, 0xFF91A6BD, false);

        int sourceY = panelY + 27;
        ctx.fill(x, sourceY, x + w, sourceY + 32, 0xAA172536);
        ctx.drawText(tr, "ИСХОДНОЕ ОБЪЯВЛЕНИЕ", x + 8, sourceY + 4, 0xFF8EA4BC, true);
        List<OrderedText> orig = tr.wrapLines(Text.literal(entry.text), w - 16);
        for (int i = 0; i < Math.min(2, orig.size()); i++)
            ctx.drawText(tr, orig.get(i), x + 8, sourceY + 15 + i * 9, 0xFFCFD9E5, false);

        ctx.drawText(tr, "СОСТАВ ОБЪЯВЛЕНИЯ", x, panelY + 59, 0xFF8EA4BC, true);
        ctx.drawText(tr, "ИТОГОВЫЙ ТЕКСТ", x, paletteY - 21, 0xFF8EA4BC, true);

        ctx.drawText(tr, "ЦВЕТ", x, paletteY + 4, 0xFF8EA4BC, false);
        if (cfg.allowColors) {
            for (int i = 0; i < 16; i++) {
                int sx = paletteX + i * paletteStep;
                ctx.fill(sx, paletteY, sx + paletteCell, paletteY + 12, 0xFF000000 | COLORS[i]);
                ctx.drawBorder(sx, paletteY, paletteCell, 12, 0x668FA6C0);
                if (mx >= sx && mx < sx + paletteCell && my >= paletteY && my < paletteY + 12)
                    ctx.drawText(tr, "&" + CODES.charAt(i), sx, paletteY + 14, 0xFFFFFFFF, false);
            }
        } else ctx.drawText(tr, "отключены", paletteX, paletteY + 3, 0xFF6E7681, false);

        int previewY = paletteY + 19;
        String counter = finalVal.length() + "/" + cfg.maxLength;
        ctx.drawText(tr, "ПРЕДПРОСМОТР", x, previewY, 0xFF8EA4BC, true);
        ctx.drawText(tr, counter, panelX + panelW - 14 - tr.getWidth(counter), previewY, 
                finalVal.length() > cfg.maxLength ? 0xFFF85149 : 0xFF8BABC8, false);
        List<OrderedText> prev = tr.wrapLines(Text.literal(finalVal.replace('&', '\u00A7')), w);
        for (int i = 0; i < Math.min(2, prev.size()); i++)
            ctx.drawText(tr, prev.get(i), x, previewY + 11 + i * 9, 0xFFE7EEF7, false);

        int issuesY = previewY + 31;
        if (issues.isEmpty()) {
            ctx.drawText(tr, "✓ Автоматическая проверка не нашла замечаний", x, issuesY, 0xFF65D6A4, false);
        } else {
            int shown = 0;
            for (AdRules.Issue issue : issues) {
                if (shown >= 2) break;
                String prefix = issue.error ? "✕ " : "• ";
                ctx.drawText(tr, tr.trimToWidth(prefix + issue.message, w), x, issuesY + shown * 10,
                        issue.error ? 0xFFFF777F : 0xFFFFC56D, false);
                shown++;
            }
            if (issues.size() > shown)
                ctx.drawText(tr, "Ещё замечаний: " + (issues.size() - shown), x, issuesY + shown * 10, 0xFF9FB1C4, false);
        }

        int noteY = panelY + panelH - 64;
        ctx.drawText(tr, tr.trimToWidth("ВАЖНО: редактор даёт только подсказки и не гарантирует соответствие правилам сервера.", w),
                x, noteY, 0xFFFFC56D, false);
        ctx.drawText(tr, tr.trimToWidth("Создатель мода не несёт ответственности за редакцию. Всегда перепроверяй текст сам.", w),
                x, noteY + 10, 0xFFB7C7D8, false);
        if (!status.isEmpty())
            ctx.drawText(tr, tr.trimToWidth(status, w), x, noteY + 22, 0xFF79B8FF, false);

        if (saveBtn != null) saveBtn.active = !AdRules.hasError(issues) && !finalVal.isBlank();
        super.render(ctx, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && cfg.allowColors) {
            for (int i = 0; i < 16; i++) {
                int sx = paletteX + i * paletteStep;
                if (mx >= sx && mx < sx + paletteCell && my >= paletteY && my < paletteY + 12) {
                    finalField.write("&" + CODES.charAt(i));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
