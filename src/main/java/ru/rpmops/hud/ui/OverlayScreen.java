package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;

import java.util.ArrayList;
import java.util.List;

/** Экран «с курсором»: открывается, пока удерживается клавиша (по умолчанию Alt). */
public final class OverlayScreen extends Screen {
    private final List<Ui.Btn> buttons = new ArrayList<>();
    private boolean dragging;
    private int dragDX, dragDY;
    private int handleX, handleY, handleW;

    public OverlayScreen() {
        super(Text.literal("RPM Ops HUD"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public static boolean isKeyDown(MinecraftClient mc, KeyBinding kb) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(kb);
        long handle = mc.getWindow().getHandle();
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(handle, key.getCode()) == GLFW.GLFW_PRESS;
        }
        if (key.getCategory() == InputUtil.Type.KEYSYM) {
            return InputUtil.isKeyPressed(handle, key.getCode());
        }
        return false;
    }

    @Override
    public void tick() {
        if (client == null || !isKeyDown(client, RpmOpsHudClient.KEY_OVERLAY)) {
            if (client != null) client.setScreen(null);
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        HudConfig cfg = RpmOpsHudClient.config;
        TextRenderer tr = textRenderer;
        long now = System.currentTimeMillis();
        buttons.clear();

        drawDock(ctx, tr, cfg, mx, my);

        // ручка для перетаскивания
        handleX = cfg.hudX;
        handleY = cfg.hudY - 12;
        handleW = cfg.cardWidth;
        ctx.fill(handleX, handleY, handleX + handleW, handleY + 10, 0xB0161B22);
        ctx.drawBorder(handleX, handleY, handleW, 10, 0x33FFFFFF);
        ctx.drawText(tr, "RPM Ops  (потяни, чтобы переместить)", handleX + 4, handleY + 1, 0xFF8B949E, false);

        List<CallCard> list = RpmOpsHudClient.CARDS.visible();
        int y = cfg.hudY;
        if (list.isEmpty()) {
            ctx.drawText(tr, "Нет активных вызовов", cfg.hudX + 2, y + 2, 0xFF6E7681, false);
        }
        for (CallCard c : list) {
            CardRenderer.draw(ctx, tr, c, cfg.hudX, y, cfg.cardWidth, true, mx, my, buttons, now);
            y += CardRenderer.H + CardRenderer.GAP;
        }
        int over = RpmOpsHudClient.CARDS.overflow();
        if (over > 0) CardRenderer.drawOverflow(ctx, tr, cfg.hudX, y, over);
    }

    private void drawDock(DrawContext ctx, TextRenderer tr, HudConfig cfg, int mx, int my) {
        List<Ui.Btn> row1 = new ArrayList<>();
        for (HudConfig.Profile p : cfg.profiles) {
            boolean active = p.name.equals(cfg.activeProfile);
            String name = p.name;
            row1.add(new Ui.Btn(0, 0, tr.getWidth(p.name) + 14, 14, p.name,
                    active ? 0xFF1F6FEB : 0xFF30363D, () -> RpmOpsHudClient.setProfile(name)));
        }
        String dndLabel = cfg.dnd ? "Не беспокоить: ВКЛ" : "Не беспокоить: ВЫКЛ";
        row1.add(new Ui.Btn(0, 0, tr.getWidth(dndLabel) + 14, 14, dndLabel,
                cfg.dnd ? 0xFFB62324 : 0xFF30363D, RpmOpsHudClient::toggleDnd));

        List<Ui.Btn> row2 = new ArrayList<>();
        for (HudConfig.DockCommand c : cfg.profile().commands) {
            int cd = RpmOpsHudClient.COOLDOWNS.remainingSec(c.command);
            String label = cd > 0 ? c.label + " (" + cd + " с)" : c.label;
            Ui.Btn b = new Ui.Btn(0, 0, tr.getWidth(label) + 14, 14, label, 0xFF21262D, () -> runCommand(c));
            b.enabled = cd <= 0;
            row2.add(b);
        }

        int y1 = 6;
        int y2 = 24;
        int minX = Integer.MAX_VALUE;
        int maxX = 0;
        for (int[] pair : new int[][] {{0, y1}, {1, y2}}) {
            List<Ui.Btn> row = pair[0] == 0 ? row1 : row2;
            if (row.isEmpty()) continue;
            int total = 4 * (row.size() - 1);
            for (Ui.Btn b : row) total += b.w;
            int x = (width - total) / 2;
            for (Ui.Btn b : row) {
                b.x = x;
                b.y = pair[1];
                x += b.w + 4;
            }
            minX = Math.min(minX, (width - total) / 2);
            maxX = Math.max(maxX, (width - total) / 2 + total);
        }
        if (minX == Integer.MAX_VALUE) return;
        int bottom = row2.isEmpty() ? y1 + 14 : y2 + 14;
        ctx.fill(minX - 5, y1 - 4, maxX + 5, bottom + 4, 0xC00D1117);
        ctx.drawBorder(minX - 5, y1 - 4, maxX - minX + 10, bottom - y1 + 8, 0x33FFFFFF);
        for (Ui.Btn b : row1) {
            Ui.drawBtn(ctx, tr, b, mx, my);
            buttons.add(b);
        }
        for (Ui.Btn b : row2) {
            Ui.drawBtn(ctx, tr, b, mx, my);
            buttons.add(b);
        }
    }

    private void runCommand(HudConfig.DockCommand c) {
        if (client == null || client.getNetworkHandler() == null) return;
        if (RpmOpsHudClient.COOLDOWNS.remainingSec(c.command) > 0) return;
        String cmd = c.command.startsWith("/") ? c.command.substring(1) : c.command;
        client.getNetworkHandler().sendChatCommand(cmd);
        if (c.cooldownSec > 0) RpmOpsHudClient.COOLDOWNS.start(c.command, c.cooldownSec);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Ui.Btn b : new ArrayList<>(buttons)) {
                if (b.enabled && b.contains(mx, my)) {
                    b.action.run();
                    return true;
                }
            }
            if (mx >= handleX && mx < handleX + handleW && my >= handleY && my < handleY + 10) {
                dragging = true;
                dragDX = (int) mx - RpmOpsHudClient.config.hudX;
                dragDY = (int) my - RpmOpsHudClient.config.hudY;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            HudConfig cfg = RpmOpsHudClient.config;
            cfg.hudX = Math.max(0, Math.min(width - cfg.cardWidth, (int) mx - dragDX));
            cfg.hudY = Math.max(14, Math.min(height - CardRenderer.H, (int) my - dragDY));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging) {
            dragging = false;
            RpmOpsHudClient.config.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }
}
