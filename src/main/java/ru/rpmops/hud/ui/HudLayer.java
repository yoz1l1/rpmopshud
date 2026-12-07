package ru.rpmops.hud.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;

import java.util.List;

/** Карточки поверх обычного экрана (без курсора). */
public final class HudLayer {
    private HudLayer() {}

    public static void register() {
        HudRenderCallback.EVENT.register((ctx, tickDelta) -> render(ctx));
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        if (mc.currentScreen instanceof OverlayScreen) return;

        HudConfig cfg = RpmOpsHudClient.config;
        TextRenderer tr = mc.textRenderer;
        long now = System.currentTimeMillis();

        if (cfg.dnd) {
            CardRenderer.drawCompact(ctx, tr, cfg.hudX, cfg.hudY, RpmOpsHudClient.CARDS.activeCount());
            return;
        }

        List<CallCard> list = RpmOpsHudClient.CARDS.visible();
        if (list.isEmpty()) return;

        int y = cfg.hudY;
        for (CallCard c : list) {
            CardRenderer.draw(ctx, tr, c, cfg.hudX, y, cfg.cardWidth, false, 0, 0, null, now);
            y += CardRenderer.H + CardRenderer.GAP;
        }
        int over = RpmOpsHudClient.CARDS.overflow();
        if (over > 0) {
            CardRenderer.drawOverflow(ctx, tr, cfg.hudX, y, over);
            y += 17;
        }
        String hint = "[" + RpmOpsHudClient.KEY_OVERLAY.getBoundKeyLocalizedText().getString() + "] действия";
        ctx.drawText(tr, hint, cfg.hudX, y, 0x99FFFFFF, false);
    }
}
