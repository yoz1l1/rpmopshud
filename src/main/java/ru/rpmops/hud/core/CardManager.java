package ru.rpmops.hud.core;

import ru.rpmops.hud.RpmOpsHudClient;
import ru.rpmops.hud.config.HudConfig;
import ru.rpmops.hud.model.CallCard;
import ru.rpmops.hud.model.CallCard.State;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class CardManager {
    private final List<CallCard> cards = new ArrayList<>();
    private long nextId = 1;

    public void add(String faction, String caller, String reason) {
        long now = System.currentTimeMillis();
        for (CallCard c : cards) {
            if (c.faction.equalsIgnoreCase(faction)
                    && c.caller.equalsIgnoreCase(caller)
                    && c.reason.equalsIgnoreCase(reason)
                    && now - c.createdMs < 5000) return;
        }
        HudConfig cfg = RpmOpsHudClient.config;
        long lifetimeMs = profileLifetimeSeconds(cfg, faction) * 1000L;
        cards.add(new CallCard(nextId++, faction, caller, reason, now, lifetimeMs));
        if (!cfg.dnd && isForActiveProfile(faction)) {
            // The animated HUD card is the notification; avoid stacking Minecraft's generic overlay toast.
            Sounds.playCall();
        }
    }

    public void tick() {
        long now = System.currentTimeMillis();
        Iterator<CallCard> it = cards.iterator();
        while (it.hasNext()) {
            CallCard c = it.next();
            switch (c.state) {
                case ACTIVE:
                    // Explicitly hidden calls stay in the internal queue until the
                    // server confirms acceptance; ordinary visible cards still expire.
                    if (!c.hidden && now >= c.expiresMs) it.remove();
                    break;
                case ACCEPTING:
                    if (c.clickedAtMs > 0 && now - c.clickedAtMs > 6000) {
                        c.clickedAtMs = 0;
                        c.setState(State.ACTIVE, now);
                        c.setNote("Нет подтверждения, проверь /calls", 4000);
                    }
                    break;
                case ACCEPTED_BY_ME:
                    if (now - c.stateSinceMs > 2500) it.remove();
                    break;
                case TAKEN:
                    if (now - c.stateSinceMs > 4000) it.remove();
                    break;
                case FAILED:
                    if (now - c.stateSinceMs > 3500) it.remove();
                    break;
            }
        }
    }

    /**
     * Server acceptance messages identify the caller, e.g.
     * "Вы приняли вызов игрока Беркут Ланди-Де-Зак".
     * The caller is the stable key available to the client (there is no server call ID).
     */
    public void onAcceptedCaller(String caller) {
        String key = normalizeName(caller);
        if (key.isEmpty()) return;
        List<CallCard> matches = new ArrayList<>();
        for (CallCard card : cards) {
            if (normalizeName(card.caller).equals(key)) {
                matches.add(card);
            }
        }
        // Caller names are the only server-provided identifier. If duplicated across
        // profiles, prefer the active profile; never guess between several same-profile calls.
        if (matches.size() == 1) {
            removeAccepted(matches.get(0), caller);
        } else if (matches.size() > 1) {
            List<CallCard> activeProfileMatches = new ArrayList<>();
            for (CallCard card : matches) if (isForActiveProfile(card.faction)) activeProfileMatches.add(card);
            if (activeProfileMatches.size() == 1) removeAccepted(activeProfileMatches.get(0), caller);
        }
    }

    /**
     * Faction acceptance announcements often identify the employee, not the caller.
     * Match the faction from the server message and retire its oldest active call (FIFO).
     */
    public void onAcceptedFactionCall(String acceptedFaction) {
        String factionKey = normalizeFaction(acceptedFaction);
        if (factionKey.isEmpty()) return;
        CallCard oldest = null;
        for (CallCard card : cards) {
            if (card.state != State.ACTIVE && card.state != State.ACCEPTING) continue;
            String cardFaction = normalizeFaction(card.faction);
            if (!sameFaction(factionKey, cardFaction)) continue;
            if (oldest == null || card.createdMs < oldest.createdMs) oldest = card;
        }
        if (oldest != null) removeAccepted(oldest, oldest.caller);
    }

    /** Fallback when the server omits the faction tag but announces a staff acceptance. */
    public void onAcceptedActiveProfileCall() {
        CallCard oldest = null;
        for (CallCard card : cards) {
            if ((card.state != State.ACTIVE && card.state != State.ACCEPTING)
                    || !isForActiveProfile(card.faction)) continue;
            if (oldest == null || card.createdMs < oldest.createdMs) oldest = card;
        }
        if (oldest != null) removeAccepted(oldest, oldest.caller);
    }

    private static String normalizeFaction(String value) {
        if (value == null) return "";
        return value.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static boolean sameFaction(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b) || a.contains(b) || b.contains(a)) return true;
        boolean aHospital = a.contains("больниц") || a.contains("мед");
        boolean bHospital = b.contains("больниц") || b.contains("мед");
        if (aHospital || bHospital) return aHospital && bHospital;
        boolean aPolice = a.contains("цпд") || a.contains("полиц");
        boolean bPolice = b.contains("цпд") || b.contains("полиц");
        return aPolice && bPolice;
    }

    private void removeAccepted(CallCard card, String caller) {
        RpmOpsHudClient.ACCEPTOR.cancelForCaller(caller);
        cards.remove(card);
    }

    private static int profileLifetimeSeconds(HudConfig cfg, String faction) {
        String f = faction == null ? "" : faction.toLowerCase(java.util.Locale.ROOT);
        if (cfg.profiles != null) {
            for (HudConfig.Profile profile : cfg.profiles) {
                if (profile == null || profile.name == null) continue;
                String p = profile.name.toLowerCase(java.util.Locale.ROOT);
                boolean match = (p.contains("больниц") || p.contains("мед"))
                        ? f.contains("больниц") || f.contains("мед")
                        : (p.contains("цпд") || p.contains("полиц"))
                        ? f.contains("цпд") || f.contains("полиц")
                        : false;
                if (match) {
                    profile.applyPresetDefaults();
                    return profile.callLifetimeSec;
                }
            }
        }
        return cfg.callLifetimeSec;
    }

    private static String normalizeName(String value) {
        if (value == null) return "";
        return value.trim().replaceAll("[.!?,;:]+$", "").replaceAll("\\s+", " ")
                .toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean isForActiveProfile(String faction) {
        HudConfig cfg = RpmOpsHudClient.config;
        String profile = cfg == null || cfg.activeProfile == null ? "" : cfg.activeProfile.toLowerCase(java.util.Locale.ROOT);
        String value = faction == null ? "" : faction.toLowerCase(java.util.Locale.ROOT);
        if (profile.contains("сми") || profile.contains("радио")) return false;
        if (profile.contains("больниц") || profile.contains("мед")) {
            return value.contains("больниц") || value.contains("мед");
        }
        if (profile.contains("цпд") || profile.contains("полиц")) {
            return value.contains("цпд") || value.contains("полиц");
        }
        return true;
    }

    public List<CallCard> visible() {
        List<CallCard> out = new ArrayList<>();
        visibleInto(out);
        return out;
    }

    /** Fills a caller-owned list to avoid allocating a new snapshot on every HUD frame. */
    public void visibleInto(List<CallCard> out) {
        out.clear();
        int max = Math.max(1, RpmOpsHudClient.config.maxCards);
        for (CallCard c : cards) {
            if (!c.hidden && isForActiveProfile(c.faction) && out.size() < max) out.add(c);
        }
    }

    /** Active calls for the database view; local HUD hiding never removes a call here. */
    public List<CallCard> activeForMenu() {
        List<CallCard> out = new ArrayList<>();
        for (CallCard c : cards) {
            if (isForActiveProfile(c.faction)
                    && (c.state == State.ACTIVE || c.state == State.ACCEPTING)) out.add(c);
        }
        return out;
    }

    public int overflow() {
        int total = 0;
        for (CallCard c : cards) if (!c.hidden && isForActiveProfile(c.faction)) total++;
        int max = Math.max(1, RpmOpsHudClient.config.maxCards);
        return Math.max(0, total - max);
    }

    /**
     * Reconcile locally tracked calls against the live /calls inventory.
     * Only active calls in the selected profile are considered.
     */
    public void reconcileWithServerMenu(java.util.Set<String> visibleCallers) {
        if (visibleCallers == null) return;
        Iterator<CallCard> it = cards.iterator();
        while (it.hasNext()) {
            CallCard card = it.next();
            if (!isForActiveProfile(card.faction)
                    || (card.state != State.ACTIVE && card.state != State.ACCEPTING)) continue;
            String caller = normalizeName(card.caller);
            if (caller.isEmpty()) continue;
            boolean found = false;
            for (String entry : visibleCallers) {
                if (entry.contains(caller)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                RpmOpsHudClient.ACCEPTOR.cancelForCaller(card.caller);
                it.remove();
            }
        }
    }

    /** Drop server-specific cards when the client disconnects. */
    public void clear() {
        cards.clear();
    }

    public int activeCount() {
        int n = 0;
        for (CallCard c : cards) {
            if (isForActiveProfile(c.faction) && (c.state == State.ACTIVE || c.state == State.ACCEPTING)) n++;
        }
        return n;
    }

    /** Counts every active card in the selected faction, including cards beyond the HUD display limit. */
    public int activeCountForFaction(String firstToken, String secondToken) {
        String first = firstToken == null ? "" : firstToken.toLowerCase(java.util.Locale.ROOT);
        String second = secondToken == null ? "" : secondToken.toLowerCase(java.util.Locale.ROOT);
        int count = 0;
        for (CallCard card : cards) {
            if (card.state != State.ACTIVE && card.state != State.ACCEPTING) continue;
            String faction = card.faction == null ? "" : card.faction.toLowerCase(java.util.Locale.ROOT);
            if ((!first.isEmpty() && faction.contains(first)) || (!second.isEmpty() && faction.contains(second))) count++;
        }
        return count;
    }

    public CallCard firstActive() {
        for (CallCard c : cards) if (!c.hidden && c.state == State.ACTIVE && isForActiveProfile(c.faction)) return c;
        return null;
    }
}
