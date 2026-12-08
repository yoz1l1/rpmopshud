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

    public static void draw(DrawContext ctx, TextRenderer tr, CallCard c, int x, int y, int w,
                            boolean interactive, int mx, int my, List<Ui.Btn> out, long now) {
        HudConfig cfg = RpmOpsHudClient.config;
        long rem = c.remainingMs(now);
        int stripe = stripeColor(c, rem, cfg);

        ctx.fill(x, y, x + w, y + H, Ui.argb(0x0D1117, cfg.opacity));
        ctx.drawBorder(x, y, w, H, Ui.argb(0xFFFFFF, 14));
        ctx.fill(x, y, x + 3, y + H, Ui.solid(stripe));

        HudConfig.FactionStyle st = cfg.styleFor(c.faction);
        int ic = HudConfig.rgb(st.color, 0x8B949E);
        ctx.fill(x + 8, y + 7, x + 26, y + 25, Ui.solid(ic));
        String icon = (st.icon == null || st.icon.isEmpty()) ? "!" : st.icon;
        ctx.drawText(tr, icon, x + 8 + (18 - tr.getWidth(icon)) / 2, y + 12, 0xFFFFFFFF, true);

        boolean live = c.state == State.ACTIVE || c.state == State.ACCEPTING;
        String timer = live ? Ui.mmss(rem) : "";
        int tw = tr.getWidth(timer);
        // Timer occupies its own upper row; long full names never collide with it.
        if (live) {
            Ui.roundedRect(ctx, x + w - tw - 18, y + 4, tw + 12, 13, 5, 0x332D4055);
            ctx.drawText(tr, timer, x + w - 8 - tw, y + 6, Ui.solid(stripe), true);
        }

        String name = tr.trimToWidth(c.caller, Math.max(20, w - 42));
        ctx.drawText(tr, Text.literal(name).formatted(Formatting.BOLD), x + 32, y + 20, 0xFFFFFFFF, false);

        int tx = x + 32;
        int tmax = w - 42;
        int ty = y + 32;
        String status = statusLine(c, now);
        if (status != null) {
            int col = c.state == State.ACCEPTED_BY_ME ? Ui.solid(cfg.okColor())
                    : (c.state == State.FAILED ? Ui.solid(cfg.dangerColor()) : Ui.solid(cfg.warnColor()));
            if (c.state == State.TAKEN) col = 0xFF8B949E;
            ctx.drawText(tr, tr.trimToWidth(status, tmax), tx, ty, col, false);
        } else if (interactive) {
            ctx.drawText(tr, tr.trimToWidth(c.reason, tmax), tx, ty, 0xFFAEB7C2, false);
        } else {
            List<OrderedText> lines = tr.wrapLines(Text.literal(c.reason), tmax);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                ctx.drawText(tr, lines.get(i), tx, ty + i * 10, 0xFFAEB7C2, false);
            }
        }

        if (live) {
            float f = Math.min(1f, rem / (float) c.lifetimeMs());
            ctx.fill(x + 3, y + H - 3, x + w, y + H, 0x40FFFFFF);
            ctx.fill(x + 3, y + H - 3, x + 3 + (int) ((w - 3) * f), y + H, Ui.solid(stripe));
        }

        if (interactive && c.state == State.ACTIVE && out != null) {
            int by = y + 44;
            Ui.Btn acc = new Ui.Btn(x + 32, by, 54, 13, "Принять", 0xFF237A50,
                    () -> RpmOpsHudClient.ACCEPTOR.start(c));
            Ui.Btn reject = new Ui.Btn(x + 90, by, 62, 13, "Отклонить", 0xFF805044,
                    () -> { c.hidden = true; RpmOpsHudClient.toast("Уведомление скрыто локально; серверный вызов не отменён."); });
            Ui.Btn hid = new Ui.Btn(x + 156, by, 48, 13, "Скрыть", 0xFF303D4C, () -> c.hidden = true);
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
