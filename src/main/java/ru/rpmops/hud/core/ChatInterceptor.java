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
    private static final Pattern INVISIBLE = Pattern.compile("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF]");
    private static final Pattern ACCEPTED_CALLER = Pattern.compile("(?iu)вызов\\s+игрока\\s+(.+?)\\s*[.!?,;:]*\\s*$");
    private static final Pattern ACCEPTED_FACTION = Pattern.compile("(?iu)\\[\\s*ВЫЗОВЫ\\s+([^\\]]+?)\\s*\\].{0,180}?\\bпринял(?:и)?\\s+вызов\\b");
    private static String lastAcceptanceFingerprint = "";
    private static long lastAcceptanceAt;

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
        String normalized = INVISIBLE.matcher(FORMATTING.matcher(raw).replaceAll(""))
                .replaceAll("")
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        Matcher call = cfg.callRe().matcher(normalized);
        if (call.find()) {
            RpmOpsHudClient.CARDS.add(
                    call.group(1).trim(),
                    call.group(2).trim(),
                    call.group(3).trim());
            return true; // Call announcements must remain visible in the vanilla chat.
        }

        // First use the configurable server pattern. It captures the faction and
        // accepting employee, so employee name changes do not affect matching.
        Matcher configuredAccepted = cfg.acceptedRe().matcher(normalized);
        if (configuredAccepted.find() && configuredAccepted.groupCount() >= 1) {
            if (markAcceptanceOnce(normalized)) {
                RpmOpsHudClient.CARDS.onAcceptedFactionCall(configuredAccepted.group(1));
            }
            return true;
        }

        // Fallback for faction announcements with extra prefixes/components or
        // slightly different employee wording. Faction, not employee name, is the key.
        Matcher factionAccepted = ACCEPTED_FACTION.matcher(normalized);
        if (factionAccepted.find()) {
            if (markAcceptanceOnce(normalized)) {
                RpmOpsHudClient.CARDS.onAcceptedFactionCall(factionAccepted.group(1));
            }
            return true;
        }

        // Some server variants identify the caller instead of the accepting faction.
        String lower = normalized.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("принял вызов") || lower.contains("приняли вызов")) {
            Matcher acceptedCaller = ACCEPTED_CALLER.matcher(normalized);
            if (acceptedCaller.find()) {
                if (markAcceptanceOnce(normalized)) {
                    RpmOpsHudClient.CARDS.onAcceptedCaller(acceptedCaller.group(1).trim());
                }
                return true;
            }
            if (lower.contains("сотрудник") && markAcceptanceOnce(normalized)) {
                RpmOpsHudClient.CARDS.onAcceptedActiveProfileCall();
                return true;
            }
        }

        return true;
    }

    /** The same system announcement can arrive through both Fabric receive channels. */
    private static boolean markAcceptanceOnce(String message) {
        long now = System.currentTimeMillis();
        String fingerprint = message == null ? "" : message.trim().toLowerCase(java.util.Locale.ROOT);
        if (fingerprint.equals(lastAcceptanceFingerprint) && now - lastAcceptanceAt < 2000L) {
            return false;
        }
        lastAcceptanceFingerprint = fingerprint;
        lastAcceptanceAt = now;
        return true;
    }
}
