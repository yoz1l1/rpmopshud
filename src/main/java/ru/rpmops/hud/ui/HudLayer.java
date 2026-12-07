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
    private static final int W = 270, H = 104, MARGIN = 12;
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
        // Only the dedicated gear hitbox opens the tablet. All other panel clicks
        // are inert; the narrow top bezel remains a drag handle.
        boolean gear = mx >= x + W - 43 && mx <= x + W - 9 && my >= y + 8 && my <= y + 42;
        if (gear) {
            mc.setScreen(new MainMenuScreen("Персонализация"));
            return true;
        }
        boolean titleBar = my >= y + 15 && my <= y + 51 && mx < x + W - 48;
        if (!titleBar) return false;
        dragging = true; moved = false; gearClick = false;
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
                // Releasing a drag handle never opens the menu. The gear opens it
                // directly in beginDeviceDrag(), and nowhere else.
                gearClick = false;
            }
        }
        HudConfig cfg = RpmOpsHudClient.config;
        int x = deviceX(sw), y = deviceY(sh);
        int calls = RpmOpsHudClient.CARDS.activeCount(), ads = AdBoardPanel.cachedCount();
        TextRenderer tr = mc.textRenderer;
        long time = System.currentTimeMillis();
        int accent = HudConfig.rgb(cfg.accentColor, 0x79A8FF);
        int opacity = Math.max(20, Math.min(100, cfg.opacity));
        int bodyAlpha = 105 + opacity * 150 / 100;
        int body = (bodyAlpha << 24) | 0x0B111C;
        int pulse = (int)(Math.sin(time / 430.0) * 10 + 22);
        ctx.fill(x - 5, y - 5, x + W + 5, y + H + 5, 0x44000000);
        ctx.fill(x - 2, y - 2, x + W + 2, y + H + 2, (pulse << 24) | (accent & 0xFFFFFF));
        ctx.fill(x, y, x + W, y + H, body);
        ctx.fill(x + 2, y + 2, x + W - 2, y + H - 2, (bodyAlpha << 24) | 0x111D2B);
        ctx.drawBorder(x, y, W, H, 0xAA75859A);
        ctx.fill(x + 12, y + 17, x + 43, y + 48, 0xFF111F31);
        ctx.fill(x + 12, y + 17, x + 43, y + 19, 0xFF000000 | accent);
        ctx.drawBorder(x + 12, y + 17, 31, 31, 0x885B7894);
        ctx.drawText(tr, "R", x + 24, y + 28, 0xFFFFFFFF, true);
        ctx.drawText(tr, "RPM OPS", x + 54, y + 23, 0xFFF2F6FC, true);
        ctx.drawText(tr, "DISPATCH  /  LIVE MONITOR", x + 54, y + 37, 0xFF91A6BD, false);
        // iPhone-style dynamic island accent at the top edge of the mini tablet.
        ctx.fill(x + W / 2 - 43, y + 1, x + W / 2 + 43, y + 15, 0xFF03060B);
        ctx.drawBorder(x + W / 2 - 43, y + 1, 86, 14, 0x335B7894);
        ctx.fill(x + W - 43, y + 9, x + W - 9, y + 43, 0xFF16263A);
        ctx.drawBorder(x + W - 43, y + 9, 34, 34, 0xAA000000 | accent);
        ctx.drawText(tr, "⚙", x + W - 35, y + 20, 0xFFE5F2FF, true);
        ctx.fill(x + 12, y + 53, x + W - 12, y + 54, 0x554D6C82);
        ctx.drawText(tr, "✚  ВЫЗОВЫ", x + 15, y + 64, 0xFFB4C7D7, false);
        ctx.drawText(tr, String.valueOf(calls), x + 100, y + 64, calls > 0 ? 0xFF64E0B4 : 0xFF91A2B1, true);
        ctx.drawText(tr, "▣  СМИ", x + 139, y + 64, 0xFFB4C7D7, false);
        ctx.drawText(tr, ads > 0 ? String.valueOf(ads) : "—", x + 207, y + 64, ads > 0 ? 0xFFFFCB73 : 0xFF91A2B1, true);
        String status = dragging && moved ? "ПЕРЕМЕЩЕНИЕ ПЛАНШЕТА" :
                calls > 0 ? "Есть активные обращения" : ads > 0 ? "Очередь СМИ: последнее сканирование" : "Система готова к работе";
        ctx.fill(x + 14, y + 88, x + 21, y + 95, 0xFF1F705B);
        ctx.fill(x + 16, y + 90, x + 19, y + 93, 0xFF75E6B9);
        ctx.drawText(tr, tr.trimToWidth(status, W - 48), x + 27, y + 88, 0xFF9DB3C5, false);
        if (dragging) ctx.drawBorder(x - 2, y - 2, W + 4, H + 4, 0xFF68DFFF);
    }}
