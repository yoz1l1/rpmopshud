package ru.rpmops.hud.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;
import ru.rpmops.hud.model.CallCard.State;

import java.util.ArrayList;
import java.util.List;

/** Рисует карточку вызова. Один и тот же код для HUD и для режима с курсором. */
public final class CardRenderer {
    private CardRenderer() {}

    public static final int H = 60;
    public static final int GAP = 4;

    public static int stripeColor(CallCard c, long rem, HudConfig cfg) {
        switch (c.state) {
            case ACCEPTED_BY_ME: return cfg.okColor();
            case TAKEN: return 0x8B949E;
            case FAILED: return cfg.dangerColor();
            case ACCEPTING: return cfg.warnColor();
            default:
                if (rem > 180_000) return cfg.okColor();
                if (rem > 60_000) return cfg.warnColor();
                return cfg.dangerColor();
        }
    }

    private static String statusLine(CallCard c, long now) {
        switch (c.state) {
            case ACCEPTING: {
                String n = c.activeNote(now);
                return n.isEmpty() ? "Принимаю..." : n;
            }
            case ACCEPTED_BY_ME: return "Принято вами";
            case TAKEN: return "Уже принял: " + c.by;
            case FAILED: return c.note.isEmpty() ? "Не удалось" : c.note;
            default: {
                String n = c.activeNote(now);
                return n.isEmpty() ? null : n;
            }
        }
    }

    private static List<OrderedText> wrap(TextRenderer tr, String value, int width) {
        return tr.wrapLines(Text.literal(value == null ? "" : value), Math.max(40, width));
    }

    /** Height is content-driven only for the chat notification; the regular HUD stays compact. */
    public static int height(TextRenderer tr, CallCard c, int width, long now) {
        String status = statusLine(c, now);
        int nameLines = Math.max(1, wrap(tr, c.caller, width - 42).size());
        int contentLines = status != null
                ? Math.max(1, wrap(tr, status, width - 42).size())
                : Math.max(1, wrap(tr, c.reason, width - 42).size());
        nameLines = Math.min(3, nameLines);
        contentLines = Math.min(8, contentLines);
        return Math.max(82, 15 + nameLines * 10 + contentLines * 10 + 27);
    }

    public static void draw(DrawContext ctx, TextRenderer tr, CallCard c, int x, int y, int w,
                            boolean interactive, int mx, int my, List<Ui.Btn> out, long now) {
        HudConfig cfg = RpmOpsHudClient.config;
        int cardHeight = interactive ? height(tr, c, w, now) : H;
        float enter = Math.max(0f, Math.min(1f, (now - c.createdMs) / 260f));
        float inverseEnter = 1f - enter;
        float easedEnter = 1f - inverseEnter * inverseEnter * inverseEnter;
        x -= Math.round((1f - easedEnter) * 18f);
        long rem = c.remainingMs(now);
        int stripe = stripeColor(c, rem, cfg);

        Ui.roundedRect(ctx, x + 1, y + 3, w, cardHeight, 9, 0x44000000);
        Ui.roundedRect(ctx, x, y, w, cardHeight, 9, 0xCC26374A);
        Ui.roundedRect(ctx, x + 1, y + 1, w - 2, cardHeight - 2, 8, Ui.argb(0x0D1117, cfg.opacity));
        Ui.roundedRect(ctx, x + 1, y + 7, 3, cardHeight - 14, 2, Ui.solid(stripe));

        HudConfig.FactionStyle st = cfg.styleFor(c.faction);
        int ic = HudConfig.rgb(st.color, 0x8B949E);
        Ui.roundedRect(ctx, x + 8, y + 18, 18, 18, 6, Ui.argb(ic, 28));
        String icon = (st.icon == null || st.icon.isEmpty()) ? "!" : st.icon;
        ctx.drawText(tr, icon, x + 8 + (18 - tr.getWidth(icon)) / 2, y + 23, 0xFFFFFFFF, false);

        boolean live = c.state == State.ACTIVE || c.state == State.ACCEPTING;
        String timer = live ? Ui.mmss(rem) : "";
        int tw = tr.getWidth(timer);
        if (live) {
            Ui.roundedRect(ctx, x + w - tw - 18, y + 4, tw + 12, 13, 5, 0x332D4055);
            ctx.drawText(tr, timer, x + w - 8 - tw, y + 6, Ui.solid(stripe), true);
        }

        int tx = x + 32;
        int textWidth = w - 42;
        int lineY = y + 18;
        List<OrderedText> names = wrap(tr, c.caller, textWidth);
        int maxNameLines = interactive ? 3 : 1;
        for (int i = 0; i < Math.min(maxNameLines, names.size()); i++) {
            ctx.drawText(tr, names.get(i), tx, lineY + i * 10, 0xFFFFFFFF, i == 0);
        }

        String status = statusLine(c, now);
        String content = status != null ? status : c.reason;
        int contentY = lineY + (interactive ? Math.min(maxNameLines, names.size()) * 10 + 1 : 12);
        List<OrderedText> lines = wrap(tr, content, textWidth);
        int maxContentLines = interactive ? 8 : 2;
        for (int i = 0; i < Math.min(maxContentLines, lines.size()); i++) {
            int color = status != null
                    ? (c.state == State.ACCEPTED_BY_ME ? Ui.solid(cfg.okColor())
                    : c.state == State.FAILED ? Ui.solid(cfg.dangerColor())
                    : c.state == State.TAKEN ? 0xFF8B949E : Ui.solid(cfg.warnColor()))
                    : 0xFFAEB7C2;
            ctx.drawText(tr, lines.get(i), tx, contentY + i * 10, color, false);
        }

        if (live) {
            float f = Math.min(1f, rem / (float) c.lifetimeMs());
            int progressY = interactive ? y + cardHeight - 22 : y + H - 4;
            Ui.roundedRect(ctx, x + 7, progressY, w - 14, 2, 1, 0x40FFFFFF);
            Ui.roundedRect(ctx, x + 7, progressY, Math.max(0, (int) ((w - 14) * f)), 2, 1, Ui.solid(stripe));
        }

        if (interactive && c.state == State.ACTIVE && out != null) {
            int by = y + cardHeight - 18;
            Ui.Btn acc = new Ui.Btn(x + 32, by, 70, 14, "Принять", 0xFF237A50,
                    () -> RpmOpsHudClient.ACCEPTOR.start(c));
            Ui.Btn reject = new Ui.Btn(x + 108, by, 78, 14, "Отклонить", 0xFF805044,
                    () -> RpmOpsHudClient.ACCEPTOR.startReject(c));
            Ui.Btn hid = new Ui.Btn(x + 192, by, 62, 14, "Скрыть", 0xFF303D4C, () -> c.hidden = true);
            Ui.drawBtn(ctx, tr, acc, mx, my);
            Ui.drawBtn(ctx, tr, reject, mx, my);
            Ui.drawBtn(ctx, tr, hid, mx, my);
            out.add(acc);
            out.add(reject);
            out.add(hid);
        }
    }

    /** Свёрнутая иконка режима «Не беспокоить» со счётчиком. */
    public static void drawCompact(DrawContext ctx, TextRenderer tr, int x, int y, int count) {
        HudConfig cfg = RpmOpsHudClient.config;
        ctx.fill(x, y, x + 26, y + 20, Ui.argb(0x0D1117, cfg.opacity));
        ctx.drawBorder(x, y, 26, 20, Ui.argb(0xFFFFFF, 18));
        ctx.drawText(tr, "Z", x + 5, y + 6, 0xFF8B949E, false);
        ctx.drawText(tr, "z", x + 13, y + 3, 0xFF6E7681, false);
        if (count > 0) {
            String s = String.valueOf(count);
            int bw = tr.getWidth(s) + 6;
            ctx.fill(x + 26 - bw / 2, y - 5, x + 26 - bw / 2 + bw, y + 6, Ui.solid(cfg.dangerColor()));
            ctx.drawText(tr, s, x + 26 - bw / 2 + 3, y - 3, 0xFFFFFFFF, false);
        }
    }

    public static void drawOverflow(DrawContext ctx, TextRenderer tr, int x, int y, int n) {
        String s = "+" + n + " ещё";
        int w = tr.getWidth(s) + 10;
        ctx.fill(x, y, x + w, y + 13, Ui.argb(0x0D1117, RpmOpsHudClient.config.opacity));
        ctx.drawBorder(x, y, w, 13, Ui.argb(0xFFFFFF, 14));
        ctx.drawText(tr, s, x + 5, y + 3, 0xFFAEB7C2, false);
    }
}