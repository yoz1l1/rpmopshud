package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ChatScreen;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.ads.AdBoardPanel;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;

import java.util.List;

public final class HudLayer {
    private HudLayer() {}
    private static final int W = 220;
    private static final int H = 82;
    private static final int MARGIN = 10;

    public static void register() {
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> render(ctx));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> renderChatDevice(client, ctx));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> !handleDeviceClick(client, mx, my, button, width, height));
        });
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.currentScreen != null) return;
        HudConfig cfg = RpmOpsHudClient.config;
        TextRenderer tr = mc.textRenderer;
        if (cfg.dnd) {
            CardRenderer.drawCompact(ctx, tr, cfg.hudX, cfg.hudY,
                    RpmOpsHudClient.CARDS.activeCount());
            return;
        }
        long now = System.currentTimeMillis();
        List<CallCard> list = RpmOpsHudClient.CARDS.visible();
        if (list.isEmpty()) return;
        int x = cfg.hudX;
        int y = cfg.hudY;
        for (CallCard c : list) {
            CardRenderer.draw(ctx, tr, c, x, y, cfg.cardWidth, false, 0, 0, null, now);
            y += CardRenderer.H + CardRenderer.GAP;
        }
        int over = RpmOpsHudClient.CARDS.overflow();
        if (over > 0) CardRenderer.drawOverflow(ctx, tr, x, y, over);
    }

    private static int x(int width) { return width - W - MARGIN; }
    private static int y(int height) { return height - H - MARGIN; }

    private static void renderChatDevice(MinecraftClient mc, DrawContext ctx) {
        if (mc.player == null || mc.options.hudHidden) return;
        int x = x(mc.getWindow().getScaledWidth());
        int y = y(mc.getWindow().getScaledHeight());
        int calls = RpmOpsHudClient.CARDS.activeCount();
        int ads = AdBoardPanel.cachedCount();
        TextRenderer tr = mc.textRenderer;

        ctx.fill(x, y, x + W, y + H, 0xE8101722);
        ctx.fill(x, y, x + W, y + 3, 0xFF36A3D9);
        ctx.drawBorder(x, y, W, H, 0xAA6B849B);
        ctx.fill(x + 8, y + 8, x + 24, y + 24, 0xFF173B52);
        ctx.drawText(tr, "R", x + 13, y + 12, 0xFF7DD3FC, true);
        ctx.drawText(tr, "RPM OPS  /  DISPATCH", x + 30, y + 9, 0xFFE6EDF3, false);
        ctx.drawText(tr, "LIVE MONITOR", x + 30, y + 20, 0xFF7D91A5, false);
        ctx.fill(x + 8, y + 34, x + W - 8, y + 35, 0x334F6478);
        ctx.drawText(tr, "ВЫЗОВЫ", x + 10, y + 42, 0xFF9AAFC2, false);
        ctx.drawText(tr, String.valueOf(calls), x + 70, y + 42, calls > 0 ? 0xFF55D6A7 : 0xFF8B949E, true);
        ctx.drawText(tr, "СМИ*", x + 112, y + 42, 0xFF9AAFC2, false);
        ctx.drawText(tr, ads > 0 ? String.valueOf(ads) : "—", x + 145, y + 42, ads > 0 ? 0xFFFFC66D : 0xFF8B949E, true);
        String status = calls > 0 ? "Есть активные обращения" : (ads > 0 ? "Очередь СМИ: последнее сканирование" : "Нет сохранённой очереди СМИ");
        ctx.drawText(tr, tr.trimToWidth(status, W - 20), x + 10, y + 58, 0xFFB7C7D6, false);
        ctx.fill(x + W - 25, y + 8, x + W - 10, y + 23, 0xFF1F6FEB);
        ctx.drawText(tr, "⚙", x + W - 22, y + 11, 0xFFFFFFFF, false);
    }

    private static boolean handleDeviceClick(MinecraftClient mc, double mx, double my, int button, int width, int height) {
        if (button != 0) return false;
        int x = x(width);
        int y = y(height);
        if (mx >= x && mx <= x + W && my >= y && my <= y + H) {
            mc.setScreen(new MainMenuScreen());
            return true;
        }
        return false;
    }
}
