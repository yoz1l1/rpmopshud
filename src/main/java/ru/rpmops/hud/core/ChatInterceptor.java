package ru.rpmops.hud.core;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.text.Text;
import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Receives announcements from both server/system and player-chat channels. */
public final class ChatInterceptor {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final Pattern INVISIBLE = Pattern.compile("[\\u200B-\\u200F\\uFEFF]");

    private ChatInterceptor() {}

    public static void register() {
        // Servers and chat-formatting plugins do not all deliver announcements through
        // the same Minecraft channel. Listen to both; CardManager deduplicates repeats.
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> handle(message));
        ClientReceiveMessageEvents.ALLOW_CHAT.register(
                (message, signedMessage, sender, params, receptionTimestamp) -> handle(message));
    }

    private static boolean handle(Text message) {
        HudConfig cfg = RpmOpsHudClient.config;
        if (cfg == null || message == null) return true;

        // getString() removes formatting components. Matcher.find() deliberately allows
        // server timestamps/prefixes before the actual [ВЫЗОВЫ ...] announcement.
        String raw = message.getString();
        // Formatting codes may be embedded between ordinary words by the server, e.g.
        // "от§a Харви§f по причине §aупал§f". Strip only for parsing; keep chat untouched.
        String normalized = INVISIBLE.matcher(FORMATTING.matcher(raw).replaceAll("")).replaceAll("");
        Matcher call = cfg.callRe().matcher(normalized);
        if (call.find()) {
            RpmOpsHudClient.CARDS.add(
                    call.group(1).trim(),
                    call.group(2).trim(),
                    call.group(3).trim());
            return true; // Call announcements must remain visible in the vanilla chat.
        }

        Matcher accepted = cfg.acceptedRe().matcher(raw);
        if (accepted.find()) {
            RpmOpsHudClient.CARDS.onAccepted(
                    accepted.group(1).trim(),
                    accepted.group(2).trim());
            return !cfg.hideAcceptedMessages;
        }
        return true;
    }
}
