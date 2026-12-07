package ru.rpmops.hud.ads;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import ru.rpmops.hud.RpmOpsHudClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** История отправленных объявлений (последние 20). Файл: config/rpmopshud-templates.json */
public final class TemplateHistory {
    private static final int MAX = 20;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static List<String> items;

    private TemplateHistory() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("rpmopshud-templates.json");
    }

    private static void load() {
        if (items != null) return;
        items = new ArrayList<>();
        try {
            Path p = path();
            if (Files.exists(p)) {
                List<String> l = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8),
                        new TypeToken<List<String>>() {}.getType());
                if (l != null) {
                    for (String item : l) if (item != null && !item.isBlank()) items.add(item);
                    while (items.size() > MAX) items.remove(items.size() - 1);
                }
            }
        } catch (Exception e) {
            RpmOpsHudClient.LOG.error("Не удалось прочитать историю шаблонов", e);
        }
    }

    public static synchronized List<String> all() {
        load();
        return Collections.unmodifiableList(items);
    }

    public static synchronized void add(String text) {
        load();
        String t = text.trim();
        if (t.isEmpty()) return;
        items.remove(t);
        items.add(0, t);
        while (items.size() > MAX) items.remove(items.size() - 1);
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(items), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RpmOpsHudClient.LOG.error("Не удалось сохранить историю шаблонов", e);
        }
    }
}
