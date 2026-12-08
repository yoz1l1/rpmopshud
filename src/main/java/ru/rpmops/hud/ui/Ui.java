package ru.rpmops.hud.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

/** Мелкие помощники для рисования. */
public final class Ui {
    private Ui() {}
    private static final Map<String, Float> HOVER_PROGRESS = new HashMap<>();

    public static final class Btn {
        public int x, y, w, h;
        public String label;
        public int bg;
        public boolean enabled = true;
        public float hoverProgress = 0f;
        public Runnable action;

        public Btn(int x, int y, int w, int h, String label, int bg, Runnable action) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.label = label;
            this.bg = bg;
            this.action = action;
        }

        public boolean contains(double mx, double my) {
            float grow = 0.04f * Math.max(0f, Math.min(1f, hoverProgress));
            double gx = w * grow, gy = h * grow;
            return mx >= x - gx && mx < x + w + gx && my >= y - gy && my < y + h + gy;
        }
    }

    /** Draw a lightweight rounded rectangle using scanlines (no external rendering state). */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int radius, int color) {
        if (w <= 0 || h <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) { ctx.fill(x, y, x + w, y + h, color); return; }
        for (int row = 0; row < h; row++) {
            double dy = row < r ? r - row - 0.5 : row >= h - r ? row - (h - r) + 0.5 : 0;
            int inset = dy == 0 ? 0 : Math.max(0, r - (int)Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy))));
            ctx.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    public static int argb(int rgb, int alphaPercent) {
        int a = Math.max(0, Math.min(100, alphaPercent)) * 255 / 100;
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int solid(int rgb) {
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }

    public static int lighten(int argb, int amount) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, ((argb >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((argb >> 8) & 0xFF) + amount);
        int b = Math.min(255, (argb & 0xFF) + amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void drawBtn(DrawContext ctx, TextRenderer tr, Btn b, int mx, int my) {
        drawBtn(ctx, tr, b, mx, my, 1f);
    }

    public static void drawBtn(DrawContext ctx, TextRenderer tr, Btn b, int mx, int my, float delta) {
        boolean hover = b.enabled && b.contains(mx, my);
        float target = hover ? 1f : 0f;
        String hoverKey = b.x + ":" + b.y + ":" + b.w + ":" + b.h + ":" + b.label;
        float progress = HOVER_PROGRESS.getOrDefault(hoverKey, b.hoverProgress);
        progress += (target - progress) * (1f - (float)Math.pow(0.78f, Math.max(0.01f, delta)));
        if (HOVER_PROGRESS.size() > 160) HOVER_PROGRESS.clear();
        HOVER_PROGRESS.put(hoverKey, progress);
        b.hoverProgress = progress;
        float eased = progress * progress * (3f - 2f * progress);
        int bg = !b.enabled ? 0xFF202833 : mix(b.bg, lighten(b.bg, 17), eased);
        int lift = Math.round(2f * eased);
        float scale = 1f + 0.02f * eased;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(b.x + b.w / 2f, b.y + b.h / 2f, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.getMatrices().translate(-(b.x + b.w / 2f), -(b.y + b.h / 2f), 0);

        // A thin rounded contour replaces the old rectangular hover stripe.
        roundedRect(ctx, b.x, b.y + 2, b.w, b.h, 12, 0x33000000);
        if (hover || progress > 0.02f) {
            roundedRect(ctx, b.x - 1, b.y - lift - 1, b.w + 2, b.h + 2, 13,
                    mix(0x007DB8F2, 0x887DB8F2, eased));
        }
        roundedRect(ctx, b.x, b.y - lift, b.w, b.h, 12, bg);
        roundedRect(ctx, b.x + 2, b.y - lift + 1, b.w - 4, Math.max(1, b.h / 2), 10,
                mix(0x087F9FC4, 0x147F9FC4, eased));
        roundedRect(ctx, b.x + 10, b.y - lift + 1, Math.max(0, b.w - 20), 1, 1,
                mix(0x087F9FC4, 0x337F9FC4, eased));
        int textColor = b.enabled ? 0xFFF0F5FC : 0xFF778493;
        String label = tr.trimToWidth(b.label, Math.max(0, b.w - 24));
        int tw = tr.getWidth(label);
        ctx.drawText(tr, label, b.x + (b.w - tw) / 2,
                b.y + (b.h - 8) / 2 + 1 - lift, textColor, false);
        ctx.getMatrices().pop();
    }

    private static int mix(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 255) * (1f - t) + ((to >>> 24) & 255) * t);
        int r = Math.round(((from >>> 16) & 255) * (1f - t) + ((to >>> 16) & 255) * t);
        int g = Math.round(((from >>> 8) & 255) * (1f - t) + ((to >>> 8) & 255) * t);
        int b = Math.round((from & 255) * (1f - t) + (to & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static String mmss(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
}
