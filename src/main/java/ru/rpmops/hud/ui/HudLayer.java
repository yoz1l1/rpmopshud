package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.ads.AdBoardPanel;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;

import java.util.List;

public final class HudLayer {
    private HudLayer() {}
    private static final int W = 232, H = 88, MARGIN = 12;
    private static boolean dragging;
    private static boolean moved;
    private static boolean gearClick;
    private static double grabX, grabY;
    private static int dragStartX, dragStartY;
    private static long lastSave;

    public static void register() {
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> render(ctx));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> renderChatDevice(client, ctx, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> !beginDeviceDrag(client, mx, my, button, width, height));
        });
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.currentScreen != null) return;
        HudConfig cfg = RpmOpsHudClient.config;
        TextRenderer tr = mc.textRenderer;
        if (cfg.dnd) {
            CardRenderer.drawCompact(ctx, tr, cfg.hudX, cfg.hudY, RpmOpsHudClient.CARDS.activeCount());
            return;
        }
        long now = System.currentTimeMillis();
        List<CallCard> list = RpmOpsHudClient.CARDS.visible();
        if (list.isEmpty()) return;
        int x = cfg.hudX, y = cfg.hudY;
        for (CallCard c : list) {
            CardRenderer.draw(ctx, tr, c, x, y, cfg.cardWidth, false, 0, 0, null, now);
            y += CardRenderer.H + CardRenderer.GAP;
        }
        int over = RpmOpsHudClient.CARDS.overflow();
        if (over > 0) CardRenderer.drawOverflow(ctx, tr, x, y, over);
    }

    private static int deviceX(int width) {
        int value = RpmOpsHudClient.config.deviceX;
        return Math.max(4, Math.min(width - W - 4, value < 0 ? width - W - MARGIN : value));
    }
    private static int deviceY(int height) {
        int value = RpmOpsHudClient.config.deviceY;
        return Math.max(4, Math.min(height - H - 4, value < 0 ? height - H - MARGIN : value));
    }

    private static boolean beginDeviceDrag(MinecraftClient mc, double mx, double my, int button, int width, int height) {
        if (button != 0 || mc.player == null) return false;
        int x = deviceX(width), y = deviceY(height);
        if (mx < x || mx > x + W || my < y || my > y + H) return false;
        dragging = true; moved = false;
        gearClick = mx >= x + W - 34 && mx <= x + W - 8 && my >= y + 7 && my <= y + 33;
        grabX = mx - x; grabY = my - y;
        dragStartX = x; dragStartY = y;
        return true;
    }

    private static void renderChatDevice(MinecraftClient mc, DrawContext ctx, double mx, double my) {
        if (mc.player == null || mc.options.hudHidden) return;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        if (dragging) {
            boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            if (down) {
                int nx = Math.max(4, Math.min(sw - W - 4, (int)(mx - grabX)));
                int ny = Math.max(4, Math.min(sh - H - 4, (int)(my - grabY)));
                if (Math.abs(nx - dragStartX) + Math.abs(ny - dragStartY) > 3) moved = true;
                RpmOpsHudClient.config.deviceX = nx;
                RpmOpsHudClient.config.deviceY = ny;
            } else {
                dragging = false;
                RpmOpsHudClient.config.save();
                if (!moved) mc.setScreen(gearClick ? new MainMenuScreen("Внешний вид") : new MainMenuScreen());
                gearClick = false;
            }
        }
        HudConfig cfg = RpmOpsHudClient.config;
        int x = deviceX(sw), y = deviceY(sh);
        int calls = RpmOpsHudClient.CARDS.activeCount(), ads = AdBoardPanel.cachedCount();
        TextRenderer tr = mc.textRenderer;
        long time = System.currentTimeMillis();
        int glow = 0xFF42C9EE;
        int pulse = (int)(Math.sin(time / 430.0) * 13 + 28);
        ctx.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xAA07101B);
        ctx.fill(x, y, x + W, y + H, 0xF20E1927);
        ctx.fill(x, y, x + W, y + 3, glow);
        ctx.fill(x, y + 3, x + 3, y + H - 3, 0xFF236A88);
        ctx.drawBorder(x, y, W, H, 0xAA47718A);
        ctx.fill(x + 12, y + 11, x + 38, y + 37, 0xFF12394D);
        ctx.fill(x + 12, y + 11, x + 38, y + 13, 0xFF42C9EE);
        ctx.drawText(tr, "R", x + 21, y + 18, 0xFF9BEAFF, true);
        ctx.drawText(tr, "RPM OPS", x + 48, y + 10, 0xFFF0F7FC, true);
        ctx.drawText(tr, "DISPATCH  /  LIVE MONITOR", x + 48, y + 23, 0xFF83A2B9, false);
        ctx.fill(x + W - 34, y + 7, x + W - 8, y + 33, 0xFF142C3D);
        ctx.drawBorder(x + W - 34, y + 7, 26, 26, 0x665CCBEA);
        ctx.drawText(tr, "⚙", x + W - 28, y + 15, gearClick ? 0xFFFFFFFF : 0xFF9BEAFF, true);
        ctx.fill(x + 12, y + 44, x + W - 12, y + 45, 0x554D6C82);
        ctx.drawText(tr, "✚  ВЫЗОВЫ", x + 14, y + 54, 0xFFB4C7D7, false);
        ctx.drawText(tr, String.valueOf(calls), x + 92, y + 54, calls > 0 ? 0xFF64E0B4 : 0xFF91A2B1, true);
        ctx.drawText(tr, "▣  СМИ", x + 125, y + 54, 0xFFB4C7D7, false);
        ctx.drawText(tr, ads > 0 ? String.valueOf(ads) : "—", x + 184, y + 54, ads > 0 ? 0xFFFFCB73 : 0xFF91A2B1, true);
        String status = dragging && moved ? "ПЕРЕМЕЩЕНИЕ ПАНЕЛИ" :
                calls > 0 ? "Есть активные обращения" : ads > 0 ? "Очередь СМИ: последнее сканирование" : "Система готова к работе";
        ctx.fill(x + 12, y + 75, x + 19, y + 82, 0xFF1F705B);
        ctx.fill(x + 14, y + 77, x + 17, y + 80, 0xFF75E6B9);
        ctx.drawText(tr, tr.trimToWidth(status, W - 42), x + 25, y + 75, 0xFF9DB3C5, false);
        if (calls > 0) ctx.fill(x + 88, y + 53, x + 90, y + 63, 0xFF55DDAE);
        if (ads > 0) ctx.fill(x + 180, y + 53, x + 182, y + 63, 0xFFFFC66D);
        if (dragging) ctx.drawBorder(x - 2, y - 2, W + 4, H + 4, 0xFF68DFFF);
        if (time - lastSave > 1000 && !dragging) lastSave = time;
    }
}
