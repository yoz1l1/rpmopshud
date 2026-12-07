package ru.rpmops.hud.core;

import java.util.HashMap;
import java.util.Map;

/** Клиентские кулдауны кнопок дока (чисто визуальные, сервер их не знает). */
public final class Cooldowns {
    private final Map<String, Long> until = new HashMap<>();

    public void start(String key, int seconds) {
        until.put(key, System.currentTimeMillis() + seconds * 1000L);
    }

    public int remainingSec(String key) {
        Long u = until.get(key);
        if (u == null) return 0;
        long left = u - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }
}
