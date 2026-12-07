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
        cards.add(new CallCard(nextId++, faction, caller, reason, now, cfg.callLifetimeSec * 1000L));
        if (!cfg.dnd) {
            RpmOpsHudClient.toast("НОВЫЙ ВЫЗОВ · " + caller + " · " + faction);
        }
        Sounds.playCall();
    }

    public void tick() {
        long now = System.currentTimeMillis();
        Iterator<CallCard> it = cards.iterator();
        while (it.hasNext()) {
            CallCard c = it.next();
            if (c.hidden) {
                it.remove();
                continue;
            }
            switch (c.state) {
                case ACTIVE:
                    if (now >= c.expiresMs) it.remove();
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

    /** Обрабатывает серверное сообщение «Сотрудник X принял вызов». */
    public void onAccepted(String faction, String who) {
        long now = System.currentTimeMillis();

        // Если перед этим мы сами нажали «Принять», подтверждение относится к нашей операции.
        // Серверное сообщение не содержит ID вызова, поэтому сопоставляем только при одном
        // ожидающем действии и не пытаемся угадать по имени сотрудника.
        CallCard pending = null;
        int pendingCount = 0;
        for (CallCard c : cards) {
            if (c.state == State.ACCEPTING && c.clickedAtMs > 0
                    && c.faction.equalsIgnoreCase(faction)) {
                pending = c;
                pendingCount++;
            }
        }
        if (pendingCount > 1) return;
        if (pendingCount == 1) {
            int factionCandidates = 0;
            for (CallCard c : cards) {
                if ((c.state == State.ACTIVE || c.state == State.ACCEPTING)
                        && c.faction.equalsIgnoreCase(faction)) factionCandidates++;
            }
            // Без ID вызова нельзя отличить подтверждение нашей операции от принятия другого вызова той же фракции.
            if (factionCandidates != 1) return;
            pending.by = who;
            pending.setState(State.ACCEPTED_BY_ME, now);
            pending.note = "";
            return;
        }

        // Для чужого принятия сообщение не указывает, какой именно вызов закрыт.
        // Убираем карточку только если в этой фракции остался ровно один кандидат.
        List<CallCard> sameFaction = new ArrayList<>();
        for (CallCard c : cards) {
            if (c.state == State.ACTIVE && c.faction.equalsIgnoreCase(faction)) {
                sameFaction.add(c);
            }
        }
        if (sameFaction.size() != 1) return;

        CallCard only = sameFaction.get(0);
        only.by = who;
        only.setState(State.TAKEN, now);
    }

    public List<CallCard> visible() {
        List<CallCard> out = new ArrayList<>();
        int max = Math.max(1, RpmOpsHudClient.config.maxCards);
        for (CallCard c : cards) {
            if (!c.hidden && out.size() < max) out.add(c);
        }
        return out;
    }

    public int overflow() {
        int total = 0;
        for (CallCard c : cards) if (!c.hidden) total++;
        return Math.max(0, total - visible().size());
    }

    /** Drop server-specific cards when the client disconnects. */
    public void clear() {
        cards.clear();
    }

    public int activeCount() {
        int n = 0;
        for (CallCard c : cards) {
            if (!c.hidden && (c.state == State.ACTIVE || c.state == State.ACCEPTING)) n++;
        }
        return n;
    }

    /** Counts every active card in the selected faction, including cards beyond the HUD display limit. */
    public int activeCountForFaction(String firstToken, String secondToken) {
        String first = firstToken == null ? "" : firstToken.toLowerCase(java.util.Locale.ROOT);
        String second = secondToken == null ? "" : secondToken.toLowerCase(java.util.Locale.ROOT);
        int count = 0;
        for (CallCard card : cards) {
            if (card.hidden || (card.state != State.ACTIVE && card.state != State.ACCEPTING)) continue;
            String faction = card.faction == null ? "" : card.faction.toLowerCase(java.util.Locale.ROOT);
            if ((!first.isEmpty() && faction.contains(first)) || (!second.isEmpty() && faction.contains(second))) count++;
        }
        return count;
    }

    public CallCard firstActive() {
        for (CallCard c : cards) if (!c.hidden && c.state == State.ACTIVE) return c;
        return null;
    }
}
