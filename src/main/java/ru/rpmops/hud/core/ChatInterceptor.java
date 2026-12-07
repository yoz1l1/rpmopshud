package ru.rpmops.hud.core;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;

import java.util.regex.Matcher;

/** Ловит системные сообщения сервера про вызовы и превращает их в карточки. */
public final class ChatInterceptor {
    private ChatInterceptor() {}

    public static void register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            // Some RP servers deliver system notifications through the action-bar channel.
            // Parse both chat and overlay messages; CardManager deduplicates repeats.
            HudConfig cfg = RpmOpsHudClient.config;
            String s = message.getString();

            Matcher call = cfg.callRe().matcher(s);
            if (call.find()) {
                RpmOpsHudClient.CARDS.add(call.group(1).trim(), call.group(2).trim(), call.group(3).trim());
                return !cfg.hideChatDuplicates;
            }

            Matcher acc = cfg.acceptedRe().matcher(s);
            if (acc.find()) {
                RpmOpsHudClient.CARDS.onAccepted(acc.group(1).trim(), acc.group(2).trim());
                return !cfg.hideAcceptedMessages;
            }
            return true;
        });
    }
}
