package ru.rpmops.hud.model;

/** Один вызов на экране. */
public final class CallCard {
    public enum State { ACTIVE, ACCEPTING, ACCEPTED_BY_ME, TAKEN, FAILED }

    public final long id;
    public final String faction;
    public final String caller;
    public final String reason;
    public final long createdMs;
    public final long expiresMs;

    public State state = State.ACTIVE;
    public long stateSinceMs;
    public long clickedAtMs;
    public boolean hidden;
    public String by = "";
    public String note = "";
    public long noteUntilMs;

    public CallCard(long id, String faction, String caller, String reason, long createdMs, long lifetimeMs) {
        this.id = id;
        this.faction = faction;
        this.caller = caller;
        this.reason = reason;
        this.createdMs = createdMs;
        this.expiresMs = createdMs + lifetimeMs;
        this.stateSinceMs = createdMs;
    }

    public long lifetimeMs() { return Math.max(1, expiresMs - createdMs); }

    public long remainingMs(long now) { return Math.max(0, expiresMs - now); }

    public void setState(State s, long now) {
        this.state = s;
        this.stateSinceMs = now;
    }

    public void setNote(String text, long durationMs) {
        this.note = text;
        this.noteUntilMs = System.currentTimeMillis() + durationMs;
    }

    public String activeNote(long now) {
        return (!note.isEmpty() && now < noteUntilMs) ? note : "";
    }
}
