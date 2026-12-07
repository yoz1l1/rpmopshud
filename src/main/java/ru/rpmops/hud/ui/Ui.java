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
        public boolean enabled = true;\n        public float hoverProgress = 0f;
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
        boolean hover = b.enabled && b.contains(mx, my);
        int bg = !b.enabled ? 0xFF22272E : (hover ? lighten(b.bg, 30) : b.bg);
        ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, bg);
        ctx.drawBorder(b.x, b.y, b.w, b.h, 0x33FFFFFF);
        int tw = tr.getWidth(b.label);
        ctx.drawText(tr, b.label, b.x + (b.w - tw) / 2, b.y + (b.h - 8) / 2 + 1,
                b.enabled ? 0xFFFFFFFF : 0xFF7D8590, false);
    }

    public static String mmss(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }
}
