package ru.rpmops.hud.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Мелкие помощники для рисования. */
public final class Ui {
    private Ui() {}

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
            return mx >= x && mx < x + w && my >= y && my < y + h;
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
        // Frame-rate independent enough for a lightweight UI easing transition.
        b.hoverProgress += (target - b.hoverProgress) * Math.min(1f, 0.18f + delta * 0.35f);
        int bg = !b.enabled ? 0xFF22272E : mix(b.bg, lighten(b.bg, 28), b.hoverProgress);
        int lift = Math.round(2f * b.hoverProgress);
        roundedRect(ctx, b.x, b.y + 1, b.w, b.h, 9, 0x44000000);
        roundedRect(ctx, b.x, b.y - lift, b.w, b.h, 9, bg);
        roundedRect(ctx, b.x + 8, b.y - lift + 1, Math.max(0, b.w - 16), 2, 1,
                mix(0x224F718A, 0x8879B9F5, b.hoverProgress));
        ctx.drawBorder(b.x + 1, b.y - lift, b.w - 2, b.h, mix(0x445B7894, 0xAA8BC5F5, b.hoverProgress));
        int tw = tr.getWidth(b.label);
        ctx.drawText(tr, b.label, b.x + (b.w - tw) / 2, b.y + (b.h - 8) / 2 + 1 - lift,
                b.enabled ? 0xFFF0F5FC : 0xFF7D8590, false);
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
