package ru.rpmops.hud.ui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.core.Sounds;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainMenuScreen extends Screen {
    private static final float MENU_SCALE = 2f / 3f;
    private static boolean isMediaProfile() {
        String p = RpmOpsHudClient.config == null || RpmOpsHudClient.config.activeProfile == null ? "" :
                RpmOpsHudClient.config.activeProfile.toLowerCase(Locale.ROOT);
        return p.contains("сми") || p.contains("радио");
    }
    private static String[] tabs() {
        boolean media = isMediaProfile();
        return media
                ? new String[] {"Обзор", "Объявления", "Персонализация", "Профили", "Руководство"}
                : new String[] {"Обзор", "Вызовы", "Персонализация", "Профили", "Руководство"};
    }
    private String page = "Обзор";
    private int px, py, pw, ph;
    private boolean draggingPanel, draggingOpacity, draggingBrightness, draggingWidth;
    private double dragX, dragY;
    private long openedAt, profileAnimAt, profileNoticeAt, pageChangedAt;
    private double profilePosition, profileFrom, profileTo;
    private String profileNotice = "";
    private double guideScroll, guideScrollTarget;
    private final List<Ui.Btn> buttons = new ArrayList<>();
    private final java.util.Map<String, Float> tabHover = new java.util.HashMap<>();
    private int paletteX, paletteY, paletteW, paletteH;
    private int opacityX, opacityY, opacityW;
    private int brightnessX, brightnessY, brightnessW;
    private int widthX, widthY, widthW;
    private int rightColumnX, rightColumnW, leftColumnW;
    private int soundVolumeX, soundVolumeY, soundVolumeW;
    private boolean draggingSoundVolume;
    private int deviceScaleX, deviceScaleY, deviceScaleW;
    private boolean draggingDeviceScale;
    private String paletteTarget = "accent";
    private static final String[] CALL_SOUNDS = {
            "minecraft:block.amethyst_block.chime",
            "minecraft:block.note_block.pling",
            "minecraft:block.note_block.bell",
            "minecraft:block.note_block.chime",
            "minecraft:block.note_block.harp",
            "minecraft:block.note_block.bit",
            "minecraft:block.bell.use",
            "minecraft:entity.player.levelup",
            "minecraft:entity.experience_orb.pickup",
            "minecraft:entity.item.pickup",
            "minecraft:block.conduit.activate",
            "minecraft:block.note_block.iron_xylophone",
            "minecraft:block.note_block.xylophone",
            "minecraft:block.note_block.guitar",
            "minecraft:block.note_block.flute",
            "minecraft:block.note_block.cow_bell",
            "minecraft:block.note_block.didgeridoo",
            "minecraft:block.note_block.banjo"
    };
    private static final String[] CALL_SOUND_LABELS = {
            "Кристальный звон", "Мягкий пинг", "Чёткий сигнал", "Колокольчик",
            "Спокойная нота", "Короткий бит", "Колокол", "Яркое уведомление", "Сфера опыта",
            "Подбор предмета", "Морской проводник",
            "Железный ксилофон", "Ксилофон", "Гитара", "Флейта", "Коровий колокольчик",
            "Диджериду", "Банджо"
    };

    public MainMenuScreen() { this("Обзор"); }
    public MainMenuScreen(String startPage) {
        super(Text.literal("RPM Ops Tablet"));
        this.page = startPage == null ? "Обзор" : startPage;
        if ("Внешний вид".equals(this.page)) this.page = "Персонализация";
    }
    @Override public boolean shouldPause() { return false; }

    private int toUiX(double mouseX) {
        return (int)Math.round(width / 2.0 + (mouseX - width / 2.0) / MENU_SCALE);
    }

    private int toUiY(double mouseY) {
        return (int)Math.round(height / 2.0 + (mouseY - height / 2.0) / MENU_SCALE);
    }

    @Override protected void init() {
        pw = Math.min(720, width - 24);
        ph = Math.min(470, height - 24);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        openedAt = pageChangedAt = System.currentTimeMillis();
        profilePosition = profileIndex(RpmOpsHudClient.config.activeProfile);
        profileFrom = profileTo = profilePosition;
        rebuildButtons();
    }

    private static int mixColor(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private int accent() { return HudConfig.rgb(RpmOpsHudClient.config.accentColor, 0x79A8FF); }
    private int tint(int rgb, int a) { return ((a & 255) << 24) | (rgb & 0xFFFFFF); }

    private void rebuildButtons() {
        buttons.clear();
        int x = px + 34, y = py + 148, w = pw - 68;
        if (page.equals("Обзор")) {
            y = py + 190;
            add(x, y, w, "НЕ БЕСПОКОИТЬ     " + (RpmOpsHudClient.config.dnd ? "ВКЛЮЧЕНО" : "ВЫКЛЮЧЕНО"),
                    RpmOpsHudClient.config.dnd ? 0xFF1E594D : 0xFF202D40, () -> {
                        RpmOpsHudClient.toggleDnd();
                        rebuildButtons();
                    }); y += 52;
            add(x, y, w, isMediaProfile() ? "ОТКРЫТЬ ОЧЕРЕДЬ ОБЪЯВЛЕНИЙ" : "ОТКРЫТЬ ЦЕНТР ВЫЗОВОВ", 0xFF202D40, () -> setPage(isMediaProfile() ? "Объявления" : "Вызовы")); y += 52;
            add(x, y, w, "РАБОЧИЙ ПРОФИЛЬ: " + RpmOpsHudClient.config.activeProfile.toUpperCase(Locale.ROOT),
                    0xFF202D40, () -> setPage("Профили"));
        } else if (page.equals("Вызовы")) {
            y = py + 190;
            List<ru.rpmops.hud.model.CallCard> calls = RpmOpsHudClient.CARDS.activeForMenu();
            if (calls.isEmpty()) {
                add(x, y, w, "НЕТ АКТИВНЫХ ВЫЗОВОВ", 0xFF1C3B37, () -> {});
            } else {
                int shown = 0;
                for (ru.rpmops.hud.model.CallCard c : calls) {
                    if (shown++ >= 3) break;
                    final ru.rpmops.hud.model.CallCard selected = c;
                    String title = selected.caller + "  ·  " + selected.faction + (selected.hidden ? "  ·  СКРЫТА НА HUD" : "");
                    add(x, y, w, title, selected.hidden ? 0xFF293544 : 0xFF1D3544, () -> {}); y += 42;
                    int third = (w - 20) / 3;
                    addSized(x, y, third, 30, "ПРИНЯТЬ", 0xFF176B4B, () -> RpmOpsHudClient.ACCEPTOR.start(selected));
                    addSized(x + third + 10, y, third, 30, "ОТКЛОНИТЬ", 0xFF805044, () -> RpmOpsHudClient.ACCEPTOR.startReject(selected));
                    addSized(x + (third + 10) * 2, y, third, 30, selected.hidden ? "ПОКАЗАТЬ" : "СКРЫТЬ",
                            0xFF303D4C, () -> { selected.hidden = !selected.hidden; rebuildButtons(); });
                    y += 42;
                }
            }
        } else if (page.equals("Объявления")) {
            y = py + 190;
            List<ru.rpmops.hud.ads.AdEntry> ads = ru.rpmops.hud.ads.AdBoardPanel.cachedEntries();
            add(x, y, w, "ОЧЕРЕДЬ ОБЪЯВЛЕНИЙ  ·  " + ads.size(), 0xFF1D3544, () -> {});
            y += 44;
            if (ads.isEmpty()) {
                add(x, y, w, "ОБЪЯВЛЕНИЯ ПОКА НЕ ОБНАРУЖЕНЫ", 0xFF202D40, () -> {});
            } else {
                int shown = 0;
                for (ru.rpmops.hud.ads.AdEntry ad : ads) {
                    if (shown++ >= 5) break;
                    add(x, y, w, ad.author + "  ·  " + ad.text, 0xFF202D40, () -> {});
                    y += 42;
                }
            }
        } else if (page.equals("Профили")) {
            // Animated three-card profile carousel is rendered independently.
        } else if (page.equals("Персонализация")) {
            HudConfig c = RpmOpsHudClient.config;
            addSized(px + 169, py + 158, 48, 22, "АКЦЕНТ", paletteTarget.equals("accent") ? 0xFF35536A : 0xFF202D40,
                    () -> { paletteTarget = "accent"; rebuildButtons(); });
            addSized(px + 220, py + 158, 42, 22, "ФОН", paletteTarget.equals("background") ? 0xFF35536A : 0xFF202D40,
                    () -> { paletteTarget = "background"; rebuildButtons(); });
            addSized(px + 265, py + 158, 48, 22, "КРАЙ", paletteTarget.equals("border") ? 0xFF35536A : 0xFF202D40,
                    () -> { paletteTarget = "border"; rebuildButtons(); });
            int sx = rightColumnX(), sw = rightColumnW();
            addSized(sx, py + 322, Math.max(70, sw - 42), 28,
                    "ЗВУК УВЕДОМЛЕНИЙ: " + (c.soundEnabled ? "ВКЛ" : "ВЫКЛ"),
                    0xFF202D40, () -> { c.soundEnabled = !c.soundEnabled; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); });
            addSized(sx + sw - 36, py + 322, 36, 28, "♪", 0xFF263B52,
                    () -> Sounds.preview(c.callSound));
            addSized(sx, py + 356, sw, 28, "МЕЛОДИЯ УВЕДОМЛЕНИЙ: " + callSoundLabel(c.callSound) + "   ›",
                    0xFF202D40, () -> cycleCallSound());
            addSized(sx, py + 390, Math.max(70, sw - 72), 28,
                    "КНОПКИ: " + callSoundLabel(c.menuClickSound),
                    0xFF263B52, () -> cycleMenuClickSound());
            addSized(sx + sw - 66, py + 390, 66, 28,
                    c.menuClickSoundEnabled ? "ВЫКЛ" : "ВКЛ",
                    0xFF202D40, () -> { c.menuClickSoundEnabled = !c.menuClickSoundEnabled; c.save(); rebuildButtons(); });
            addSized(sx, py + 424, sw, 24,
                    "ДУБЛИ В ЧАТЕ: " + (c.hideChatDuplicates ? "СКРЫВАТЬ" : "ПОКАЗЫВАТЬ"),
                    0xFF202D40, () -> { c.hideChatDuplicates = !c.hideChatDuplicates; c.storeActiveProfileSettings(); c.save(); rebuildButtons(); });
            int resetW = Math.min(250, Math.max(150, (pw - 90) / 2));
            addSized(px + 34, py + 410, resetW, 28, "СБРОСИТЬ ЦВЕТ", 0xFF303449, () -> {
                paletteTarget = "accent";
                c.accentHue = .61f; c.accentSaturation = .52f; c.accentBrightness = 1f;
                updateAccent(); c.save(); rebuildButtons();
            });
        }
    }

    private void add(int x, int y, int w, String label, int color, Runnable action) {
        buttons.add(new Ui.Btn(x, y, w, 38, label, color, action));
    }

    private void addSized(int x, int y, int w, int h, String label, int color, Runnable action) {
        buttons.add(new Ui.Btn(x, y, w, h, label, color, action));
    }

    private static String callSoundLabel(String id) {
        for (int i = 0; i < CALL_SOUNDS.length; i++) {
            if (CALL_SOUNDS[i].equals(id)) return CALL_SOUND_LABELS[i];
        }
        return "Пользовательский";
    }

    private void cycleCallSound() {
        HudConfig c = RpmOpsHudClient.config;
        int current = 0;
        for (int i = 0; i < CALL_SOUNDS.length; i++) {
            if (CALL_SOUNDS[i].equals(c.callSound)) { current = i; break; }
        }
        c.callSound = CALL_SOUNDS[(current + 1) % CALL_SOUNDS.length];
        c.storeActiveProfileSettings();
        c.save();
        Sounds.preview(c.callSound);
        rebuildButtons();
    }

    private void cycleMenuClickSound() {
        HudConfig c = RpmOpsHudClient.config;
        int current = 0;
        for (int i = 0; i < CALL_SOUNDS.length; i++) {
            if (CALL_SOUNDS[i].equals(c.menuClickSound)) { current = i; break; }
        }
        c.menuClickSound = CALL_SOUNDS[(current + 1) % CALL_SOUNDS.length];
        c.save();
        Sounds.preview(c.menuClickSound);
        rebuildButtons();
    }
    private int rightColumnX() { return px + pw / 2 + 12; }
    private int rightColumnW() { return Math.max(120, px + pw - 34 - rightColumnX()); }

    private void setPage(String value) { page = value; pageChangedAt = System.currentTimeMillis(); rebuildButtons(); }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        int a = accent();
        if (page.equals("Обзор") && !buttons.isEmpty()) {
            buttons.get(0).label = "НЕ БЕСПОКОИТЬ     " +
                    (RpmOpsHudClient.config.dnd ? "ВКЛЮЧЕНО" : "ВЫКЛЮЧЕНО");
            buttons.get(0).bg = RpmOpsHudClient.config.dnd ? 0xFF1E594D : 0xFF202D40;
        }
        float openT = Math.min(1f, (System.currentTimeMillis() - openedAt) / 260f);
        float openEase = 1f - (float)Math.pow(1f - openT, 4);
        float entranceScale = 0.985f + 0.015f * openEase;
        int uiMx = toUiX(mx), uiMy = toUiY(my);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(width / 2.0, height / 2.0, 0);
        ctx.getMatrices().scale(entranceScale * MENU_SCALE, entranceScale * MENU_SCALE, 1f);
        ctx.getMatrices().translate(-width / 2.0, -height / 2.0, 0);
        // Floating tablet body, layered glass and a restrained edge glow.
        Ui.roundedRect(ctx, px - 5, py - 5, pw + 10, ph + 10, 24, 0x55000000);
        int glassAlpha = Math.max(0, Math.min(100, RpmOpsHudClient.config.opacity)) * 255 / 100;
        int menuBg = HudConfig.rgb(RpmOpsHudClient.config.menuBackgroundColor, 0x0A101B);
        int menuEdge = HudConfig.rgb(RpmOpsHudClient.config.menuBorderColor, 0x75859A);
        Ui.roundedRect(ctx, px, py, pw, ph, 22, (glassAlpha << 24) | menuBg);
        Ui.roundedRect(ctx, px + 2, py + 2, pw - 4, ph - 4, 20, (glassAlpha << 24) | mixColor(menuBg, 0x172638, 0.35f));
        ctx.drawBorder(px + 14, py + 1, pw - 28, ph - 2, (glassAlpha << 24) | menuEdge);
        Ui.roundedRect(ctx, px + 18, py + 18, pw - 36, 56, 14, tint(0x080D15, Math.max(0, Math.min(100, RpmOpsHudClient.config.opacity)) * 220 / 100));
        ctx.fill(px + 28, py + 2, px + pw - 28, py + 4, tint(a, 210));
        // Dynamic Island reflects the current workspace and live queue state.
        int islandW = 156;
        int islandX = px + (pw - islandW) / 2;
        Ui.roundedRect(ctx, islandX, py + 3, islandW, 22, 11, 0xFF030509);
        int islandDot = RpmOpsHudClient.config.dnd ? 0xFF8A9AAA :
                ("Вызовы".equals(page) ? 0xFF6FE0B6 : "Руководство".equals(page) ? 0xFF8FB7FF : 0xFFB8C8D8);
        Ui.roundedRect(ctx, islandX + 10, py + 11, 6, 6, 3, islandDot);
        String islandState = "Персонализация".equals(page) ? "APPEARANCE" :
                "Профили".equals(page) ? "WORKSPACE" :
                "Руководство".equals(page) ? "USER GUIDE" :
                "Вызовы".equals(page) ? "DISPATCH" : RpmOpsHudClient.config.dnd ? "FOCUS MODE" : "LIVE STATUS";
        islandState = textRenderer.trimToWidth(islandState, 116);
        ctx.drawText(textRenderer, islandState, islandX + 22, py + 10, 0xFFB8C8D8, true);
        ctx.drawText(textRenderer, "RPM  /  OPS", px + 34, py + 31, 0xFFF3F7FC, true);
        ctx.drawText(textRenderer, "DISPATCH TABLET     •     FABRIC 1.20.4",
                px + 34, py + 49, 0xFF8297AE, false);
        ctx.drawText(textRenderer, "●", px + pw - 83, py + 31, 0xFF6FE0B6, false);
        ctx.drawText(textRenderer, "ONLINE", px + pw - 69, py + 31, 0xFFB4C4D5, false);

        int tx = px + 28;
        int ty = py + 91;
        for (String tab : tabs()) {
            int tw = Math.max(76, textRenderer.getWidth(tab) + 22);
            boolean hover = uiMx >= tx - tw * 0.04 && uiMx <= tx + tw * 1.04 &&
                    uiMy >= ty - 1.4 && uiMy <= ty + 35.4;
            float target = hover ? 1f : 0f;
            float progress = tabHover.getOrDefault(tab, 0f);
            progress += (target - progress) * (1f - (float)Math.pow(0.78f, Math.max(0.01f, delta)));
            tabHover.put(tab, progress);
            float eased = progress * progress * (3f - 2f * progress);
            float scale = 1f + 0.08f * eased;
            boolean selected = page.equals(tab);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(tx + tw / 2f, ty + 17f, 0);
            ctx.getMatrices().scale(scale, scale, 1f);
            ctx.getMatrices().translate(-(tx + tw / 2f), -(ty + 17f), 0);
            Ui.roundedRect(ctx, tx, ty, tw, 34, 9, selected ? tint(a, 65) : hover ? 0xFF2A384A : 0xFF182433);
            if (selected) Ui.roundedRect(ctx, tx + 10, ty + 30, tw - 20, 3, 2, tint(a, 230));
            ctx.drawText(textRenderer, tab, tx + 11, ty + 12, selected ? 0xFFFFFFFF : 0xFF9EADBF, false);
            ctx.getMatrices().pop();
            tx += tw + 7;
        }

        ctx.fill(px + 28, py + 135, px + pw - 28, py + 136, 0x224E647D);
        ctx.drawText(textRenderer, page.toUpperCase(Locale.ROOT), px + 34, py + 151, tint(a, 255), true);
        if (page.equals("Персонализация")) renderPersonalization(ctx, uiMx, uiMy);
        else if (page.equals("Объявления")) {
            ctx.drawText(textRenderer, "Кэш обновляется при ручном открытии /ad edit.", px + 34, py + 171, 0xFF8FA1B5, false);
        }
        else if (page.equals("Профили")) renderProfiles(ctx, uiMx, uiMy);
        else if (page.equals("Руководство")) renderGuide(ctx);
        else if (page.equals("Профили")) {
            ctx.drawText(textRenderer, "Настройки каждого рабочего режима сохраняются отдельно.",
                    px + 34, py + 171, 0xFF8FA1B5, false);
        } else if (page.equals("Обзор")) {
            ctx.drawText(textRenderer, "Единый центр управления рабочими процессами.",
                    px + 34, py + 171, 0xFF8FA1B5, false);
        } else if (page.equals("Вызовы")) {
            ctx.drawText(textRenderer, "Обрабатывай обращения прямо отсюда. Скрытие карточки не отменяет вызов на сервере.",
                    px + 34, py + 171, 0xFF8FA1B5, false);
        }
        for (Ui.Btn b : buttons) Ui.drawBtn(ctx, textRenderer, b, uiMx, uiMy, delta);
        ctx.drawText(textRenderer, "RPM OPS TABLET   /   " + RpmOpsHudClient.config.activeProfile.toUpperCase(Locale.ROOT),
                px + 30, py + ph - 14, 0xFF64788E, false);
        ctx.drawText(textRenderer, "DRAG TOP BAR TO MOVE", px + pw - 180, py + ph - 14, 0xFF64788E, false);
        ctx.getMatrices().pop();
        super.render(ctx, mx, my, delta);
    }


    private int profileIndex(String name) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        for (int i = 0; i < profiles.size(); i++)
            if (profiles.get(i) != null && profiles.get(i).name.equals(name)) return i;
        return 0;
    }

    private void renderProfiles(DrawContext ctx, int mx, int my) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        if (profiles.isEmpty()) return;
        long now = System.currentTimeMillis();
        double t = Math.min(1.0, (now - profileAnimAt) / 780.0);
        double eased = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
        profilePosition = profileFrom + (profileTo - profileFrom) * eased;
        int center = px + pw / 2, cy = py + 286;
        ctx.drawText(textRenderer, "ВЫБЕРИ РАБОЧИЙ ПРОФИЛЬ", px + 34, py + 180, 0xFF9EB4C8, false);
        ctx.drawText(textRenderer, "Переключение применяет отдельные настройки выбранного режима",
                px + 34, py + 196, 0xFF738BA2, false);
        int count = Math.min(3, profiles.size());
        for (int i = 0; i < count; i++) {
            double offset = i - profilePosition;
            while (offset > count / 2.0) offset -= count;
            while (offset < -count / 2.0) offset += count;
            if (Math.abs(offset) > 1.05) continue;
            double distance = Math.min(1.0, Math.abs(offset));
            double scale = 1.0 - 0.22 * distance;
            int cw = (int)(190 * scale), ch = (int)(136 * scale);
            int x = center + (int)(offset * 184) - cw / 2;
            int y = cy - ch / 2 + (int)(distance * 10);
            boolean active = Math.abs(offset) < 0.08 && t >= 1.0;
            boolean hover = mx >= x && mx <= x + cw && my >= y && my <= y + ch;
            int bg = active ? 0xFF173B4B : hover ? 0xFF263B50 : 0xFF172535;
            ctx.fill(x - 3, y - 3, x + cw + 3, y + ch + 3, active ? 0x553FBBE7 : 0x33000000);
            ctx.fill(x, y, x + cw, y + ch, bg);
            ctx.fill(x, y, x + cw, y + 3, active ? accent() : 0xFF35536A);
            ctx.drawBorder(x, y, cw, ch, active ? accent() : 0x885B7894);
            String icon = profileIcon(profiles.get(i).name);
            ctx.drawText(textRenderer, icon, x + (cw - textRenderer.getWidth(icon)) / 2, y + 20,
                    active ? accent() : 0xFF9BB4C8, true);
            String name = textRenderer.trimToWidth(profiles.get(i).name, cw - 14);
            ctx.drawText(textRenderer, name, x + (cw - textRenderer.getWidth(name)) / 2, y + 58, 0xFFF0F6FC, true);
            String sub = profileSubtitle(profiles.get(i).name);
            ctx.drawText(textRenderer, sub, x + (cw - textRenderer.getWidth(sub)) / 2, y + 78, 0xFF91A9BD, false);
            if (active) {
                String tag = "УСТАНОВЛЕН";
                ctx.drawText(textRenderer, tag, x + (cw - textRenderer.getWidth(tag)) / 2, y + 108, 0xFF69DAB5, true);
            }
        }
        if (now - profileNoticeAt < 2400 && !profileNotice.isEmpty()) {
            float fade = Math.min(1f, (2400 - (now - profileNoticeAt)) / 350f);
            int color = (Math.max(0, Math.min(255, (int)(255 * fade))) << 24) | 0x006FE0B2;
            String notice = "✦  " + profileNotice;
            String shown = textRenderer.trimToWidth(notice, pw - 68);
            ctx.drawText(textRenderer, shown, center - textRenderer.getWidth(shown) / 2, py + 385, color, true);
        }
    }

    private String profileIcon(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("больниц")) return "쮧";
        if (n.contains("цпд") || n.contains("полиц")) return "쯇";
        if (n.contains("сми") || n.contains("радио")) return "쮶";
        return "•";
    }

    private String profileSubtitle(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("больниц")) return "МЕДИЦИНА";
        if (n.contains("цпд") || n.contains("полиц")) return "ПРАВОПОРЯДОК";
        if (n.contains("сми") || n.contains("радио")) return "МЕДИАЦЕНТР";
        return "РАБОЧИЙ РЕЖИМ";
    }

    private boolean clickProfile(double mx, double my) {
        List<HudConfig.Profile> profiles = RpmOpsHudClient.config.profiles;
        int count = Math.min(3, profiles.size());
        if (count == 0) return false;
        int center = px + pw / 2, cy = py + 286;
        for (int i = 0; i < count; i++) {
            double offset = i - profilePosition;
            while (offset > count / 2.0) offset -= count;
            while (offset < -count / 2.0) offset += count;
            if (Math.abs(offset) > 1.05) continue;
            double distance = Math.min(1.0, Math.abs(offset));
            double scale = 1.0 - 0.22 * distance;
            int cw = (int)(190 * scale), ch = (int)(136 * scale);
            int x = center + (int)(offset * 184) - cw / 2;
            int y = cy - ch / 2 + (int)(distance * 10);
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
            if (page.equals("Вызовы") || page.equals("Объявления")) {
                page = isMediaProfile() ? "Объявления" : "Вызовы";
                pageChangedAt = System.currentTimeMillis();
                rebuildButtons();
            }
            profileNotice = "Профиль «" + profiles.get(i).name + "» установлен";
            profileNoticeAt = profileAnimAt;
            return true;
        }
        return false;
    }

    private void renderPersonalization(DrawContext ctx, int mx, int my) {
        HudConfig c = RpmOpsHudClient.config;
        int left = px + 34;
        leftColumnW = Math.min(250, Math.max(150, (pw - 90) / 2));
        rightColumnX = rightColumnX();
        rightColumnW = rightColumnW();
        ctx.drawText(textRenderer, "ЦВЕТОВАЯ ПАЛИТРА", left, py + 174, 0xFFDCE7F4, true);
        ctx.drawText(textRenderer, "Выбери оттенок по горизонтали и мягкость по вертикали",
                left, py + 188, 0xFF879BB0, false);
        paletteX = left; paletteY = py + 210; paletteW = leftColumnW; paletteH = 112;
        String selectedColor = "background".equals(paletteTarget) ? c.menuBackgroundColor
                : "border".equals(paletteTarget) ? c.menuBorderColor : c.accentColor;
        float[] selectedHsb = Color.RGBtoHSB((HudConfig.rgb(selectedColor, 0x79A8FF) >> 16) & 255,
                (HudConfig.rgb(selectedColor, 0x79A8FF) >> 8) & 255,
                HudConfig.rgb(selectedColor, 0x79A8FF) & 255, null);
        int cols = 50, rows = 22;
        for (int ix = 0; ix < cols; ix++) {
            for (int iy = 0; iy < rows; iy++) {
                float hue = ix / (float)(cols - 1);
                float sat = 1f - iy / (float)(rows - 1);
                int rgb = Color.HSBtoRGB(hue, sat, selectedHsb[2]) & 0xFFFFFF;
                int cw = paletteW / cols + 1, ch = paletteH / rows + 1;
                ctx.fill(paletteX + ix * paletteW / cols, paletteY + iy * paletteH / rows,
                        paletteX + ix * paletteW / cols + cw, paletteY + iy * paletteH / rows + ch,
                        0xFF000000 | rgb);
            }
        }
        ctx.drawBorder(paletteX, paletteY, paletteW, paletteH, 0xFFB7C7D8);
        int markerX = paletteX + (int)(selectedHsb[0] * (paletteW - 1));
        int markerY = paletteY + (int)((1f - selectedHsb[1]) * (paletteH - 1));
        ctx.drawBorder(markerX - 4, markerY - 4, 9, 9, 0xFFFFFFFF);
        ctx.drawText(textRenderer, "ЯРКОСТЬ / СВЕТЛОТА", left, py + 337, 0xFFDCE7F4, true);
        brightnessX = left; brightnessY = py + 355; brightnessW = leftColumnW;
        drawSlider(ctx, brightnessX, brightnessY, brightnessW, c.accentBrightness, 0xFFFFFFFF);
        ctx.drawText(textRenderer, "ПРОЗРАЧНОСТЬ ПЛАНШЕТА  " + c.opacity + "%",
                rightColumnX, py + 174, 0xFFDCE7F4, true);
        opacityX = rightColumnX; opacityY = py + 199; opacityW = rightColumnW;
        drawSlider(ctx, opacityX, opacityY, opacityW, c.opacity / 100f, accent());
        ctx.drawText(textRenderer, "ШИРИНА КАРТОЧЕК  " + c.cardWidth + " PX",
                rightColumnX, py + 239, 0xFFDCE7F4, true);
        widthX = rightColumnX; widthY = py + 264; widthW = rightColumnW;
        drawSlider(ctx, widthX, widthY, widthW, (c.cardWidth - 150) / 170f, accent());
        ctx.drawText(textRenderer, "ГРОМКОСТЬ УВЕДОМЛЕНИЙ  " + Math.round(c.soundVolume * 100) + "%",
                rightColumnX, py + 283, 0xFFDCE7F4, true);
        soundVolumeX = rightColumnX; soundVolumeY = py + 303; soundVolumeW = rightColumnW;
        drawSlider(ctx, soundVolumeX, soundVolumeY, soundVolumeW, c.soundVolume, accent());
        ctx.drawText(textRenderer, "МАСШТАБ ПЛАНШЕТА  " + Math.round(c.deviceScale * 100) + "%",
                left, py + 368, 0xFFDCE7F4, true);
        deviceScaleX = left; deviceScaleY = py + 389; deviceScaleW = leftColumnW;
        drawSlider(ctx, deviceScaleX, deviceScaleY, deviceScaleW, (c.deviceScale - 0.70f) / 0.70f, accent());
    }

    private void drawSlider(DrawContext ctx, int x, int y, int w, float value, int color) {
        ctx.fill(x, y, x + w, y + 5, 0xFF344357);
        ctx.fill(x, y, x + (int)(w * Math.max(0, Math.min(1, value))), y + 5, color);
        int knob = x + (int)(w * Math.max(0, Math.min(1, value)));
        ctx.fill(knob - 4, y - 4, knob + 5, y + 10, 0xFFF1F6FC);
        ctx.drawBorder(knob - 4, y - 4, 9, 14, 0xFF101722);
    }

    private void renderGuide(DrawContext ctx) {
        int x = px + 34, y = py + 174, w = pw - 68;
        int h = ph - 224;
        ctx.fill(x, y, x + w, y + h, 0xAA0A111C);
        ctx.drawBorder(x, y, w, h, 0x554F6C8A);
        String[] lines = {
            "RPM OPS HUD — клиентский рабочий планшет для RP-сервера Minecraft.",
            "",
            "ВЫЗОВЫ",
            "Мод распознаёт сообщения о вызовах в игровом чате и превращает их в",
            "карточки с именем вызывающего, фракцией, причиной и локальным таймером.",
            "Принять можно из раздела «Вызовы» или назначенной клавишей. Принятие",
            "использует штатный интерфейс сервера. Скрытие карточки не отклоняет вызов.",
            "",
            "СМИ И ОБЪЯВЛЕНИЯ",
            "Очередь объявлений считывается из открытого серверного меню /ad edit.",
            "Можно открыть редактор объявления, изменить текст, восстановить исходный",
            "вариант или отменить локальные правки. Доступные действия зависят от сервера.",
            "",
            "ПЛАНШЕТ И НАСТРОЙКИ",
            "F8 открывает центр управления. В чате только шестерёнка открывает меню.",
            "Остальная поверхность планшета не открывает настройки; верхняя грань",
            "служит ручкой для перемещения устройства мышью.",
            "В персонализации настраиваются цветовой акцент, яркость, прозрачность,",
            "ширина карточек, звук и отображение повторов. Профили хранят свои параметры.",
            "",
            "ОГРАНИЧЕНИЯ ДАННЫХ",
            "Расстояние до вызывающего и точное серверное время не показываются, если",
            "сервер не передаёт эти данные клиенту. Таймер карточки локальный."
        };
        List<String> wrappedLines = new ArrayList<>();
        for (String line : lines) {
            if (line.isEmpty()) { wrappedLines.add(""); continue; }
            String remaining = line;
            while (!remaining.isEmpty()) {
                String part = textRenderer.trimToWidth(remaining, w - 42);
                if (part.isEmpty()) break;
                wrappedLines.add(part);
                remaining = remaining.substring(part.length()).stripLeading();
            }
        }
        int contentHeight = wrappedLines.size() * 13;
        int maxScroll = Math.max(0, contentHeight - (h - 28));
        guideScrollTarget = Math.max(0, Math.min(maxScroll, guideScrollTarget));
        guideScroll += (guideScrollTarget - guideScroll) * (1.0 - Math.pow(0.80, 1.0));
        if (Math.abs(guideScrollTarget - guideScroll) < 0.2) guideScroll = guideScrollTarget;
        int scrollOffset = (int)Math.round(guideScroll);
        ctx.enableScissor(x + 2, y + 2, x + w - 2, y + h - 2);
        int lineY = y + 16 - scrollOffset;
        for (String line : wrappedLines) {
            if (lineY >= y + 8 && lineY <= y + h - 4) {
                int color = line.isEmpty() ? 0xFF879BB0 :
                        (line.equals(line.toUpperCase(Locale.ROOT)) && line.length() > 2 ? accent() : 0xFFD1DCE8);
                ctx.drawText(textRenderer, line, x + 16, lineY, color, false);
            }
            lineY += 13;
        }
        ctx.disableScissor();
        if (maxScroll > 0) {
            int trackX = x + w - 9, trackY = y + 9, trackH = h - 18;
            int thumbH = Math.max(24, trackH * (h - 28) / contentHeight);
            int thumbY = trackY + (int)((trackH - thumbH) * guideScroll / Math.max(1, maxScroll));
            ctx.fill(trackX, trackY, trackX + 2, trackY + trackH, 0x443F5269);
            Ui.roundedRect(ctx, trackX - 1, thumbY, 4, thumbH, 2, 0xAA8FA8C2);
        }
        ctx.drawText(textRenderer, "ПРОКРУТКА  /  КОЛЁСИКО МЫШИ", x + 16, y + h - 14, 0xFF70859A, false);
    }

    private void setPalette(double mx, double my) {
        HudConfig c = RpmOpsHudClient.config;
        c.accentHue = (float)Math.max(0, Math.min(1, (mx - paletteX) / paletteW));
        c.accentSaturation = 1f - (float)Math.max(0, Math.min(1, (my - paletteY) / paletteH));
        updatePaletteColor(); c.save();
    }

    private void updatePaletteColor() {
        HudConfig c = RpmOpsHudClient.config;
        String hex = String.format(Locale.ROOT, "#%06X",
                Color.HSBtoRGB(c.accentHue, c.accentSaturation, c.accentBrightness) & 0xFFFFFF);
        if ("background".equals(paletteTarget)) c.menuBackgroundColor = hex;
        else if ("border".equals(paletteTarget)) c.menuBorderColor = hex;
        else c.accentColor = hex;
    }
    private void updateAccent() { updatePaletteColor(); }
    private void setOpacity(double mx) {
        HudConfig c = RpmOpsHudClient.config;
        c.opacity = Math.max(0, Math.min(100, (int)(100 * (mx - opacityX) / Math.max(1, opacityW))));
        c.save();
    }
    private void setBrightness(double mx) {
        HudConfig c = RpmOpsHudClient.config;
        c.accentBrightness = (float)Math.max(.15, Math.min(1, (mx - brightnessX) / brightnessW));
        updateAccent(); c.save();
    }
    private void setWidth(double mx) {
        HudConfig c = RpmOpsHudClient.config;
        c.cardWidth = Math.max(150, Math.min(320, 150 + (int)(170 * (mx - widthX) / widthW)));
        c.storeActiveProfileSettings(); c.save();
    }

    private void setSoundVolume(double mx) {
        HudConfig c = RpmOpsHudClient.config;
        c.soundVolume = (float)Math.max(0, Math.min(1, (mx - soundVolumeX) / Math.max(1, soundVolumeW)));
        c.storeActiveProfileSettings();
        c.save();
    }

    private void setDeviceScale(double mx) {
        HudConfig c = RpmOpsHudClient.config;
        c.deviceScale = (float)Math.max(0.70, Math.min(1.40,
                0.70 + 0.70 * (mx - deviceScaleX) / Math.max(1, deviceScaleW)));
        c.save();
    }

    @Override public boolean mouseScrolled(double mx, double my, double horizontalAmount, double verticalAmount) {
        mx = toUiX(mx);
        my = toUiY(my);
        if ("Руководство".equals(page)) {
            int gx = px + 34, gy = py + 174, gw = pw - 68, gh = ph - 224;
            if (mx >= gx && mx <= gx + gw && my >= gy && my <= gy + gh) {
                guideScrollTarget = Math.max(0, Math.min(260, guideScrollTarget - verticalAmount * 34));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, horizontalAmount, verticalAmount);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        mx = toUiX(mx);
        my = toUiY(my);
        if (button != 0) return super.mouseClicked(mx, my, button);
        int tx = px + 28, ty = py + 91;
        for (String tab : tabs()) {
            int tw = Math.max(76, textRenderer.getWidth(tab) + 22);
            if (mx >= tx - tw * 0.10 && mx <= tx + tw * 1.10 && my >= ty - 3.4 && my <= ty + 37.4) { Sounds.playUiClick(); setPage(tab); return true; }
            tx += tw + 7;
        }
        if (page.equals("Профили") && clickProfile(mx, my)) { Sounds.playUiClick(); return true; }
        if (page.equals("Персонализация")) {
            if (mx >= paletteX && mx <= paletteX + paletteW && my >= paletteY && my <= paletteY + paletteH) {
                setPalette(mx, my); return true;
            }
            if (mx >= opacityX - 5 && mx <= opacityX + opacityW + 5 && Math.abs(my - opacityY) < 12) {
                draggingOpacity = true; setOpacity(mx); return true;
            }
            if (mx >= brightnessX - 5 && mx <= brightnessX + brightnessW + 5 && Math.abs(my - brightnessY) < 12) {
                draggingBrightness = true; setBrightness(mx); return true;
            }
            if (mx >= widthX - 5 && mx <= widthX + widthW + 5 && Math.abs(my - widthY) < 12) {
                draggingWidth = true; setWidth(mx); return true;
            }
            if (mx >= soundVolumeX - 5 && mx <= soundVolumeX + soundVolumeW + 5 && Math.abs(my - soundVolumeY) < 12) {
                draggingSoundVolume = true; setSoundVolume(mx); return true;
            }
            if (mx >= deviceScaleX - 5 && mx <= deviceScaleX + deviceScaleW + 5 && Math.abs(my - deviceScaleY) < 12) {
                draggingDeviceScale = true; setDeviceScale(mx); return true;
            }
        }
        for (Ui.Btn b : buttons) if (b.contains(mx, my)) {
            Sounds.playUiClick();
            b.action.run();
            if (page.equals("Обзор")) rebuildButtons();
            return true;
        }
        if (mx >= px && mx <= px + pw && my >= py && my <= py + 76) {
            draggingPanel = true; dragX = mx - px; dragY = my - py; return true;
        }
        return true;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        mx = toUiX(mx);
        my = toUiY(my);
        if (draggingPanel && button == 0) {
            px = Math.max(0, Math.min(width - pw, (int)(mx - dragX)));
            py = Math.max(0, Math.min(height - ph, (int)(my - dragY)));
            rebuildButtons(); return true;
        }
        if (draggingOpacity) { setOpacity(mx); return true; }
        if (draggingBrightness) { setBrightness(mx); return true; }
        if (draggingWidth) { setWidth(mx); return true; }
        if (draggingSoundVolume) { setSoundVolume(mx); return true; }
        if (draggingDeviceScale) { setDeviceScale(mx); return true; }
        if (page.equals("Персонализация") && mx >= paletteX - 2 && mx <= paletteX + paletteW + 2 &&
                my >= paletteY - 2 && my <= paletteY + paletteH + 2) { setPalette(mx, my); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            draggingPanel = draggingOpacity = draggingBrightness = draggingWidth = false;
            draggingSoundVolume = draggingDeviceScale = false;
            RpmOpsHudClient.config.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }
}
