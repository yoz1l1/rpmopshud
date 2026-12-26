package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;
import net.minecraft.util.math.RotationAxis;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.ads.AdBoardPanel;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.core.Sounds;
import ru.rpmops.hud.model.CallCard;

import java.util.List;
import java.util.ArrayList;

public final class HudLayer {
    private HudLayer() {}
    private static final int W = 300, H = 116, MARGIN = 12;
    private static boolean dragging;
    private static boolean moved;
    private static double grabX, grabY;
    private static int dragStartX, dragStartY;
    private static float gearHoverProgress;
    private static final List<Ui.Btn> chatCallButtons = new ArrayList<>();
    private static final List<CallCard> hudCallCards = new ArrayList<>(6);
    private static final List<CallCard> chatCallCards = new ArrayList<>(6);

    public static void register() {
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> render(ctx));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> renderChatDevice(client, ctx, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((s, mx, my, button) -> {
                if (handleChatCallClick(mx, my, button)) return false;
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
        RpmOpsHudClient.CARDS.visibleInto(hudCallCards);
        if (hudCallCards.isEmpty()) return;
        int x = cfg.hudX, y = cfg.hudY;
        for (CallCard c : hudCallCards) {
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
        int scaledWidth = Math.round(W * RpmOpsHudClient.config.deviceScale);
        return Math.max(4, Math.min(width - scaledWidth - 4, value < 0 ? width - scaledWidth - MARGIN : value));
    }
    private static int deviceY(int height) {
        int value = RpmOpsHudClient.config.deviceY;
        int scaledHeight = Math.round(H * RpmOpsHudClient.config.deviceScale);
        return Math.max(4, Math.min(height - scaledHeight - 4, value < 0 ? height - scaledHeight - MARGIN : value));
    }

    private static boolean beginDeviceDrag(MinecraftClient mc, double mx, double my, int button, int width, int height) {
        if (button != 0 || mc.player == null) return false;
        float scale = RpmOpsHudClient.config.deviceScale;
        int x = deviceX(width), y = deviceY(height);
        if (mx < x || mx > x + W * scale || my < y || my > y + H * scale) return false;
        double ux = x + (mx - x) / scale;
        double uy = y + (my - y) / scale;
        // Only the dedicated gear hitbox opens the tablet. All other panel clicks
        // are inert; the narrow top bezel remains a drag handle.
        boolean gear = ux >= x + W - 43 && ux <= x + W - 11 && uy >= y + 19 && uy <= y + 49;
        if (gear) {
            Sounds.playUiClick();
            mc.setScreen(new MainMenuScreen("Персонализация"));
            return true;
        }
        // Use the full upper header as a generous drag handle. The settings
        // button remains excluded; the rest of the tablet stays click-through.
        boolean titleBar = uy >= y + 3 && uy <= y + 62 &&
                !(ux >= x + W - 47 && ux <= x + W - 9 && uy >= y + 17 && uy <= y + 51);
        if (!titleBar) return false;
        dragging = true; moved = false;
        grabX = ux - x; grabY = uy - y;
        dragStartX = x; dragStartY = y;
        return true;
    }

    private static boolean handleChatCallClick(double mx, double my, int button) {
        if (button != 0) return false;
        for (Ui.Btn btn : chatCallButtons) {
            if (btn.enabled && btn.contains(mx, my)) {
                Sounds.playUiClick();
                if (btn.action != null) btn.action.run();
                return true;
            }
        }
        return false;
    }

    private static void renderChatCalls(MinecraftClient mc, DrawContext ctx, double mx, double my) {
        chatCallButtons.clear();
        if (RpmOpsHudClient.config.dnd) return;
        RpmOpsHudClient.CARDS.visibleInto(chatCallCards);
        if (chatCallCards.isEmpty()) return;
        TextRenderer tr = mc.textRenderer;
        int x = 8;
        int y = 8;
        // Give caller names more room in the chat notification while keeping
        // the card inside the visible screen bounds.
        int screenWidth = mc.getWindow().getScaledWidth();
        int width = Math.min(380, Math.max(300, Math.min(screenWidth - 16,
                Math.max(340, RpmOpsHudClient.config.cardWidth))));
        long now = System.currentTimeMillis();
        for (CallCard card : chatCallCards) {
            int cardHeight = CardRenderer.height(tr, card, width, now);
            CardRenderer.draw(ctx, tr, card, x, y, width, true,
                    (int) mx, (int) my, chatCallButtons, now);
            y += cardHeight + CardRenderer.GAP;
        }
    }

    private static void renderAdNotification(MinecraftClient mc, DrawContext ctx, double mx, double my) {
        String profile = RpmOpsHudClient.config.activeProfile == null ? ""
                : RpmOpsHudClient.config.activeProfile.toLowerCase(java.util.Locale.ROOT);
        if (!(profile.contains("сми") || profile.contains("радио")) || !AdBoardPanel.hasNewAds()) return;
        int x = 8;
        int y = 8 + chatCallCards.size() * (CardRenderer.H + CardRenderer.GAP) + 8;
        int w = 248;
        Ui.roundedRect(ctx, x, y, w, 52, 9, 0xE5101926);
        Ui.roundedRect(ctx, x, y, 3, 52, 2, 0xFFFFC56D);
        ctx.drawText(mc.textRenderer, "НОВЫЕ ОБЪЯВЛЕНИЯ  ·  " + AdBoardPanel.newAdsCount(),
                x + 10, y + 7, 0xFFFFD58A, true);
        ctx.drawText(mc.textRenderer, "Очередь СМИ обновлена", x + 10, y + 19, 0xFFB7C7D8, false);
        Ui.Btn check = new Ui.Btn(x + 10, y + 32, w - 20, 15, "Проверить", 0xFF245D91,
                () -> AdBoardPanel.openFromChat(mc));
        Ui.drawBtn(ctx, mc.textRenderer, check, (int) mx, (int) my);
        chatCallButtons.add(check);
    }

    private static void renderChatDevice(MinecraftClient mc, DrawContext ctx, double mx, double my) {
        if (mc.player == null || mc.options.hudHidden) return;
        renderChatCalls(mc, ctx, mx, my);
        renderAdNotification(mc, ctx, mx, my);
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        HudConfig cfg = RpmOpsHudClient.config;
        int x = deviceX(sw), y = deviceY(sh);
        float deviceScale = cfg.deviceScale;
        if (dragging) {
            boolean down = GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            if (down) {
                int scaledWidth = Math.round(W * deviceScale), scaledHeight = Math.round(H * deviceScale);
                int nx = Math.max(4, Math.min(sw - scaledWidth - 4, (int)(mx - grabX * deviceScale)));
                int ny = Math.max(4, Math.min(sh - scaledHeight - 4, (int)(my - grabY * deviceScale)));
                if (Math.abs(nx - dragStartX) + Math.abs(ny - dragStartY) > 3) moved = true;
                RpmOpsHudClient.config.deviceX = nx;
                RpmOpsHudClient.config.deviceY = ny;
            } else {
                dragging = false;
                RpmOpsHudClient.config.save();
                // Releasing a drag handle never opens the menu. The gear opens it
                // directly in beginDeviceDrag(), and nowhere else.
            }
        }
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
        int opacity = Math.max(0, Math.min(100, cfg.opacity));
        int bodyAlpha = opacity * 255 / 100;
        int panelBg = HudConfig.rgb(cfg.menuBackgroundColor, 0x0B111C);
        int panelEdge = HudConfig.rgb(cfg.menuBorderColor, 0x75859A);
        int body = (bodyAlpha << 24) | panelBg;
        ctx.getMatrices().push();
        if (dragging && moved) {
            float wobbleDegrees = (float) Math.sin(time * 0.045) * 0.35f;
            double centerX = x + W * deviceScale / 2.0;
            double centerY = y + H * deviceScale / 2.0;
            ctx.getMatrices().translate(centerX, centerY, 0);
            ctx.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wobbleDegrees));
            ctx.getMatrices().translate(-centerX, -centerY, 0);
        }
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(deviceScale, deviceScale, 1f);
        ctx.getMatrices().translate(-x, -y, 0);
        Ui.roundedRect(ctx, x - 3, y - 3, W + 6, H + 6, 21, 0x22000000);
        Ui.roundedRect(ctx, x, y, W, H, 20, body);
        Ui.roundedRect(ctx, x + 2, y + 2, W - 4, H - 4, 18, (bodyAlpha << 24) | panelBg);
        // The chat mini-tablet intentionally has no outer contour.
        // Chat tablet shares the main menu background, border and opacity settings.
        // Render the actual skin supplied by the server's player-list entry.
        // The face and hat layers are cropped from the 64x64 skin texture (not a name-based avatar).
        int avatarX = x + 16, avatarY = y + 25, avatarSize = 30;
        Ui.roundedRect(ctx, avatarX - 2, avatarY - 2, avatarSize + 4, avatarSize + 4, 9, 0xFF111F31);
        Ui.roundedRect(ctx, avatarX - 2, avatarY - 2, avatarSize + 4, 2, 1, 0xFF000000 | accent);
        ctx.drawBorder(avatarX - 2, avatarY - 2, avatarSize + 4, avatarSize + 4, 0x885B7894);
        if (mc.getNetworkHandler() != null) {
            var playerEntry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (playerEntry != null) {
                var skinTexture = playerEntry.getSkinTextures().texture();
                // Crop only the 8x8 face tile and the matching hat overlay.
                ctx.drawTexture(skinTexture, avatarX, avatarY, avatarSize, avatarSize,
                        8.0f, 8.0f, 8, 8, 64, 64);
                ctx.drawTexture(skinTexture, avatarX, avatarY, avatarSize, avatarSize,
                        40.0f, 8.0f, 8, 8, 64, 64);
            }
        }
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
        double uiMx = x + (mx - x) / deviceScale;
        double uiMy = y + (my - y) / deviceScale;
        boolean gearHover = uiMx >= x + W - 43 && uiMx <= x + W - 11 && uiMy >= y + 19 && uiMy <= y + 49;
        gearHoverProgress += ((gearHover ? 1f : 0f) - gearHoverProgress) * 0.22f;
        int gearX = x + W - 43, gearY = y + 19;
        // Compact settings control: soft rounded halo and a restrained gear glyph.
        Ui.roundedRect(ctx, gearX - 1, gearY - 1, 34, 32, 11,
                blend(0x001A2B40, 0x665B8FE0, gearHoverProgress));
        Ui.roundedRect(ctx, gearX, gearY, 32, 30, 10,
                blend(0xFF16263A, 0xFF304966, gearHoverProgress));
        ctx.getMatrices().push();
        ctx.getMatrices().translate(gearX + 15.75, gearY + 14.75, 0);
        ctx.getMatrices().scale(2.8f, 2.8f, 1f);
        ctx.drawText(tr, "⚙", -tr.getWidth("⚙") / 2, -4,
                blend(0xFFDCE8F5, 0xFFFFFFFF, gearHoverProgress), false);
        ctx.getMatrices().pop();
        ctx.fill(x + 14, y + 65, x + W - 14, y + 66, 0x554D6C82);
        if (mediaProfile) {
            ctx.drawText(tr, "쮶  MEDIA  /  ОБЪЯВЛЕНИЯ", x + 18, y + 76, 0xFFB4C7D7, false);
            ctx.drawText(tr, ads > 0 ? String.valueOf(ads) : "—", x + W - 34, y + 76,
                    ads > 0 ? 0xFFFFCB73 : 0xFF91A2B1, true);
        } else {
            String callsLabel = cpdProfile ? "CPD  /  ВЫЗОВЫ" : "HOSPITAL  /  ВЫЗОВЫ";
            String factionGlyph = hospitalProfile ? "쮧  " : cpdProfile ? "쯇  " : "•  ";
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
        ctx.getMatrices().pop();
    }}
