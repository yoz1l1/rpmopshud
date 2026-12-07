package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.ads.AdBoardPanel;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;

import java.util.List;

public final class HudLayer {
    private HudLayer() {}
    private static final int W = 300, H = 116, MARGIN = 12;
    private static boolean dragging;
    private static boolean moved;
    private static boolean gearClick;
    private static double grabX, grabY;
    private static int dragStartX, dragStartY;
    private static long lastSave;
    private static float gearHoverProgress;

    public static void register() {
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> render(ctx));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> renderChatDevice(client, ctx, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> {
                if (handleCallBannerClick(client, mx, my, button, width)) return false;
                return !beginDeviceDrag(client, mx, my, button, width, height);
            });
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

    private static int blend(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(((from >>> 24) & 255) * (1f - t) + ((to >>> 24) & 255) * t);
        int r = Math.round(((from >>> 16) & 255) * (1f - t) + ((to >>> 16) & 255) * t);
        int g = Math.round(((from >>> 8) & 255) * (1f - t) + ((to >>> 8) & 255) * t);
        int b = Math.round((from & 255) * (1f - t) + (to & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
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
        boolean gear = mx >= x + W - 43 && mx <= x + W - 11 && my >= y + 19 && my <= y + 49;
        if (gear) {
            mc.setScreen(new MainMenuScreen("Персонализация"));
            return true;
        }
        // Use the full upper header as a generous drag handle. The settings
        // button remains excluded; the rest of the tablet stays click-through.
        boolean titleBar = my >= y + 3 && my <= y + 62 &&
                !(mx >= x + W - 47 && mx <= x + W - 9 && my >= y + 17 && my <= y + 51);
        if (!titleBar) return false;
        dragging = true; moved = false; gearClick = false;
        grabX = mx - x; grabY = my - y;
        dragStartX = x; dragStartY = y;
        return true;
    }

    private static final int BANNER_W = 390;
    private static final int BANNER_H = 54;

    private static int bannerX(int width) { return Math.max(4, (width - BANNER_W) / 2); }

    private static boolean handleCallBannerClick(MinecraftClient mc, double mx, double my, int button, int width) {
        if (button != 0 || mc.player == null) return false;
        CallCard card = RpmOpsHudClient.CARDS.firstActive();
        if (card == null) return false;
        int x = bannerX(width), y = 8;
        if (mx < x || mx > x + BANNER_W || my < y || my > y + BANNER_H) return false;
        int by = y + 34;
        if (mx >= x + 8 && mx <= x + 92 && my >= by && my <= by + 16) {
            RpmOpsHudClient.ACCEPTOR.start(card);
            return true;
        }
        if (mx >= x + 98 && mx <= x + 188 && my >= by && my <= by + 16) {
            // Local dismissal only: the server's reject command/menu action is not known.
            card.hidden = true;
            return true;
        }
        if (mx >= x + 194 && mx <= x + 278 && my >= by && my <= by + 16) {
            card.hidden = true;
            return true;
        }
        return true;
    }

    private static void renderCallBanner(MinecraftClient mc, DrawContext ctx) {
        if (mc.player == null || mc.options.hudHidden) return;
        CallCard card = RpmOpsHudClient.CARDS.firstActive();
        if (card == null) return;
        int x = bannerX(mc.getWindow().getScaledWidth()), y = 8;
        TextRenderer tr = mc.textRenderer;
        Ui.roundedRect(ctx, x, y, BANNER_W, BANNER_H, 8, 0xEE101923);
        ctx.drawBorder(x, y, BANNER_W, BANNER_H, 0xFF536B82);
        ctx.drawText(tr, "НОВЫЙ ВЫЗОВ · " + card.faction, x + 9, y + 6, 0xFFFFFFFF, true);
        String detail = card.caller + " · " + card.reason;
        ctx.drawText(tr, tr.trimToWidth(detail, BANNER_W - 18), x + 9, y + 19, 0xFFB8C8D8, false);
        drawBannerButton(ctx, tr, x + 8, y + 34, 84, "Принять", 0xFF237A50);
        drawBannerButton(ctx, tr, x + 98, y + 34, 90, "Отклонить", 0xFF8A4B43);
        drawBannerButton(ctx, tr, x + 194, y + 34, 84, "Скрыть", 0xFF35465A);
    }

    private static void drawBannerButton(DrawContext ctx, TextRenderer tr, int x, int y, int w, String label, int color) {
        Ui.roundedRect(ctx, x, y, w, 16, 4, color);
        int tx = x + (w - tr.getWidth(label)) / 2;
        ctx.drawText(tr, label, tx, y + 4, 0xFFFFFFFF, true);
    }

    private static void renderChatDevice(MinecraftClient mc, DrawContext ctx, double mx, double my) {
        if (mc.player == null || mc.options.hudHidden) return;
        renderCallBanner(mc, ctx);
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
        String profile = cfg.activeProfile == null ? "" : cfg.activeProfile.toLowerCase(java.util.Locale.ROOT);
        boolean mediaProfile = profile.contains("сми") || profile.contains("радио");
        boolean cpdProfile = profile.contains("цпд") || profile.contains("полиц");
        boolean hospitalProfile = profile.contains("больниц") || profile.contains("мед");
        boolean callProfile = !mediaProfile;
        int calls = !callProfile ? 0 : cpdProfile
                ? RpmOpsHudClient.CARDS.activeCountForFaction("цпд", "полиц")
                : hospitalProfile
                ? RpmOpsHudClient.CARDS.activeCountForFaction("больниц", "мед")
                : RpmOpsHudClient.CARDS.activeCount();
        int ads = mediaProfile ? AdBoardPanel.cachedCount() : 0;
        TextRenderer tr = mc.textRenderer;
        long time = System.currentTimeMillis();
        int accent = HudConfig.rgb(cfg.accentColor, 0x79A8FF);
        int opacity = Math.max(20, Math.min(100, cfg.opacity));
        int bodyAlpha = 105 + opacity * 150 / 100;
        int body = (bodyAlpha << 24) | 0x0B111C;
        int pulse = (int)(Math.sin(time / 430.0) * 10 + 22);
        Ui.roundedRect(ctx, x - 3, y - 3, W + 6, H + 6, 21, 0x22000000);
        Ui.roundedRect(ctx, x, y, W, H, 20, body);
        Ui.roundedRect(ctx, x + 2, y + 2, W - 4, H - 4, 18, (bodyAlpha << 24) | 0x111D2B);
        // No panel outline: the tablet stays clean while the player drags it.
        Ui.roundedRect(ctx, x + 14, y + 23, 34, 34, 10, 0xFF111F31);
        Ui.roundedRect(ctx, x + 14, y + 23, 34, 3, 2, 0xFF000000 | accent);
        ctx.drawBorder(x + 14, y + 23, 34, 34, 0x885B7894);
        // Universal RP-terminal glyph from the server resource pack.
        Ui.roundedRect(ctx, x + 19, y + 27, 24, 25, 6, 0xFF0B1727);
        ctx.drawText(tr, "◆", x + 23, y + 31, 0xFFE6F7FF, false);
        Ui.roundedRect(ctx, x + 37, y + 26, 6, 6, 3, 0xFF55D8FF);
        ctx.drawText(tr, "RPM OPS", x + 58, y + 29, 0xFFF2F6FC, true);
        ctx.drawText(tr, "DISPATCH  /  LIVE MONITOR", x + 58, y + 43, 0xFF91A6BD, false);
        // Dynamic Island doubles as a compact live-status display.
        int islandW = 142;
        int islandX = x + (W - islandW) / 2;
        Ui.roundedRect(ctx, islandX, y + 1, islandW, 20, 10, 0xFF03060B);
        int dotColor = cfg.dnd ? 0xFF8A9AAA : calls > 0 ? 0xFFFF777F : ads > 0 ? 0xFFFFC56D : 0xFF69DDB4;
        int blink = (int)(Math.sin(time / 260.0) * 22 + 232);
        Ui.roundedRect(ctx, islandX + 9, y + 7, 6, 6, 3, (blink << 24) | (dotColor & 0xFFFFFF));
        String factionLabel = mediaProfile ? "MEDIA" : cpdProfile ? "CPD" : hospitalProfile ? "HOSPITAL" : "RPM OPS";
        String islandText = cfg.dnd ? "FOCUS  /  DND" :
                calls > 0 ? factionLabel + "  /  " + calls + " ACTIVE" :
                ads > 0 ? "MEDIA  /  " + ads + " SCANNED" : factionLabel + "  /  READY";
        String islandLabel = tr.trimToWidth(islandText, 112);
        ctx.drawText(tr, islandLabel, islandX + 20, y + 7, 0xFFB8C8D8, true);
        boolean gearHover = mx >= x + W - 43 && mx <= x + W - 11 && my >= y + 19 && my <= y + 49;
        gearHoverProgress += ((gearHover ? 1f : 0f) - gearHoverProgress) * 0.22f;
        float gearScale = 1f + gearHoverProgress * 0.055f;
        int gearX = x + W - 43, gearY = y + 19;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(gearX + 16, gearY + 15, 0);
        ctx.getMatrices().scale(gearScale, gearScale, 1f);
        ctx.getMatrices().translate(-(gearX + 16), -(gearY + 15), 0);
        Ui.roundedRect(ctx, gearX, gearY, 32, 30, 10,
                blend(0xFF16263A, 0xFF304966, gearHoverProgress));
        // Crisp custom cog: eight evenly spaced teeth and a recessed center.
        int cog = blend(0xFFDCE8F5, 0xFFFFFFFF, gearHoverProgress);
        int cx = gearX + 16, cy = gearY + 15;
        Ui.roundedRect(ctx, cx - 8, cy - 8, 16, 16, 8, cog);
        for (int i = 0; i < 8; i++) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(cx, cy, 0);
            ctx.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * 45.0f));
            Ui.roundedRect(ctx, -2, -14, 4, 7, 2, cog);
            ctx.getMatrices().pop();
        }
        Ui.roundedRect(ctx, cx - 5, cy - 5, 10, 10, 5, 0xFF1A2A3D);
        Ui.roundedRect(ctx, cx - 2, cy - 2, 4, 4, 2, 0xFF8EDBFF);
        ctx.getMatrices().pop();
        ctx.fill(x + 14, y + 65, x + W - 14, y + 66, 0x554D6C82);
        if (mediaProfile) {
            ctx.drawText(tr, "◈  MEDIA  /  ОБЪЯВЛЕНИЯ", x + 18, y + 76, 0xFFB4C7D7, false);
            ctx.drawText(tr, ads > 0 ? String.valueOf(ads) : "—", x + W - 34, y + 76,
                    ads > 0 ? 0xFFFFCB73 : 0xFF91A2B1, true);
        } else {
            String callsLabel = cpdProfile ? "CPD  /  ВЫЗОВЫ" : "HOSPITAL  /  ВЫЗОВЫ";
            String factionGlyph = hospitalProfile ? "+  " : cpdProfile ? "◇  " : "•  ";
            ctx.drawText(tr, factionGlyph + callsLabel, x + 18, y + 76, 0xFFB4C7D7, false);
            ctx.drawText(tr, String.valueOf(calls), x + W - 34, y + 76,
                    calls > 0 ? 0xFF64E0B4 : 0xFF91A2B1, true);
        }
        String status = dragging && moved ? "ПЕРЕМЕЩЕНИЕ ПЛАНШЕТА" :
                calls > 0 ? "Есть активные обращения" : ads > 0 ? "Очередь СМИ: последнее сканирование" : "Система готова к работе";
        ctx.fill(x + 16, y + 100, x + 23, y + 107, 0xFF1F705B);
        ctx.fill(x + 18, y + 102, x + 21, y + 105, 0xFF75E6B9);
        ctx.drawText(tr, tr.trimToWidth(status, W - 52), x + 30, y + 100, 0xFF9DB3C5, false);
        // No selection outline while dragging: keep the tablet visually unchanged.
    }}
