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
            if (c.caller.equalsIgnoreCase(caller) && c.reason.equalsIgnoreCase(reason) && now - c.createdMs < 5000) return;
        }
        HudConfig cfg = RpmOpsHudClient.config;
        cards.add(new CallCard(nextId++, faction, caller, reason, now, cfg.callLifetimeSec * 1000L));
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

    /** Пришло сообщение «Сотрудник X принял вызов». */
    public void onAccepted(String faction, String who) {
        long now = System.currentTimeMillis();
        HudConfig cfg = RpmOpsHudClient.config;

        CallCard mine = null;
        for (CallCard c : cards) {
            if (c.state == State.ACCEPTING && c.clickedAtMs > 0) {
                mine = c;
                break;
            }
        }
        if (mine != null) {
            if (cfg.myRpName.isBlank()) {
                cfg.myRpName = who;
                cfg.save();
            }
            if (who.equalsIgnoreCase(cfg.myRpName)) {
                mine.setState(State.ACCEPTED_BY_ME, now);
            } else {
                mine.by = who;
                mine.setState(State.TAKEN, now);
            }
            mine.note = "";
            return;
        }

        List<CallCard> same = new ArrayList<>();
        for (CallCard c : cards) {
            if (c.state == State.ACTIVE && c.faction.equalsIgnoreCase(faction)) same.add(c);
        }
        // Из сообщения не видно, чей именно вызов приняли. Закрываем карточку только когда она единственная.
        if (same.size() != 1) return;
        CallCard only = same.get(0);
        if (who.equalsIgnoreCase(cfg.myRpName)) {
            only.setState(State.ACCEPTED_BY_ME, now);
        } else {
            only.by = who;
            only.setState(State.TAKEN, now);
        }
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

    public int activeCount() {
        int n = 0;
        for (CallCard c : cards) {
            if (!c.hidden && (c.state == State.ACTIVE || c.state == State.ACCEPTING)) n++;
        }
        return n;
    }

    public CallCard firstActive() {
        for (CallCard c : cards) if (!c.hidden && c.state == State.ACTIVE) return c;
        return null;
    }
}
