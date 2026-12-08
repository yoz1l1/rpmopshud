package ru.rpmops.hud.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import ru.rpmops.hud.RpmOpsHudClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Настройки мода. Файл: config/rpmopshud.json (правится руками, перечитывается при запуске игры). */
public final class HudConfig {
    public static final String DEFAULT_CALL_PATTERN =
            "\\[ВЫЗОВЫ\\s+([^\\]]+)\\]\\s*.*?поступил\\s+вызов\\s+от\\s+(.+?)\\s+по\\s+причине\\s+(.+?)\\s*[.!]?\\s*$";
    private static final String LEGACY_CALL_PATTERN =
            "\\[ВЫЗОВЫ\\s+([^\\]]+)\\]\\s*В вашу фракцию поступил вызов от\\s+(.+?)\\s+по причине\\s+(.+?)\\.?\\s*$";
    public static final String DEFAULT_ACCEPTED_PATTERN =
            "\\[ВЫЗОВЫ\\s+([^\\]]+)\\]\\s*Сотрудник\\s+(.+?)\\s+принял вызов";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

    // --- карточки ---
    public int maxCards = 3;
    public int callLifetimeSec = 300;
    public boolean hideChatDuplicates = true;
    public boolean hideAcceptedMessages = false;
    public boolean dnd = false;

    // --- внешний вид ---
    public int hudX = 8;
    public int hudY = 50;
    public int cardWidth = 210;
    public int opacity = 85;
    public String accentColor = "#79A8FF";
    public String menuBackgroundColor = "#0A101B";
    public String menuBorderColor = "#75859A";
    public float accentHue = 0.61f;
    public float accentSaturation = 0.52f;
    public float accentBrightness = 1.0f;
    // Положение компактного устройства в чате; -1 означает автоматическое размещение.
    public int deviceX = -1;
    public int deviceY = -1;
    public float deviceScale = 1.0f;
    public String colorOk = "#3FB950";
    public String colorWarn = "#E3B341";
    public String colorDanger = "#F85149";

    // --- звук ---
    public boolean soundEnabled = true;
    public String callSound = "minecraft:entity.experience_orb.pickup";
    public String menuClickSound = "minecraft:block.note_block.pling";
    public boolean menuClickSoundEnabled = true;
    public float soundVolume = 0.8f;

    // --- сервер ---
    public String myRpName = "";
    public String activeProfile = "Больница";
    public String callPattern = DEFAULT_CALL_PATTERN;
    public String acceptedPattern = DEFAULT_ACCEPTED_PATTERN;
    public String callsCommand = "calls";
    public String callsMenuTitle = "Вызовы";
    public String adMenuTitle = "Доска объявлений";
    public int adEditChatDelayTicks = 10;

    public List<Profile> profiles = defaultProfiles();
    public List<FactionStyle> factionStyles = defaultStyles();
    public AdSettings ads = new AdSettings();

    private transient Pattern callRe;
    private transient Pattern acceptedRe;

    // ---------------------------------------------------------------- модели

    public static final class DockCommand {
        public String label = "";
        public String command = "";
        public int cooldownSec = 0;

        public DockCommand() {}

        public DockCommand(String label, String command, int cooldownSec) {
            this.label = label;
            this.command = command;
            this.cooldownSec = cooldownSec;
        }
    }

    public static final class Profile {
        public String name = "";
        public List<DockCommand> commands = new ArrayList<>();
        public int maxCards = -1;
        public int callLifetimeSec = -1;
        public int cardWidth = -1;
        public int opacity = -1;
        public Boolean soundEnabled;
        public Boolean hideChatDuplicates;
        public String callSound;
        public Float soundVolume;

        public Profile() {}

        public Profile(String name, DockCommand... cmds) {
            this.name = name;
            this.commands = new ArrayList<>(Arrays.asList(cmds));
            applyPresetDefaults();
        }

        public void applyPresetDefaults() {
            String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
            if (n.contains("больниц")) {
                if (maxCards < 1) maxCards = 3;
                if (callLifetimeSec < 1) callLifetimeSec = 300;
                if (cardWidth < 1) cardWidth = 210;
                if (opacity < 1) opacity = 85;
                if (soundEnabled == null) soundEnabled = true;
                if (hideChatDuplicates == null) hideChatDuplicates = true;
            } else if (n.contains("цпд") || n.contains("полиц")) {
                if (maxCards < 1) maxCards = 4;
                if (callLifetimeSec < 1) callLifetimeSec = 240;
                if (cardWidth < 1) cardWidth = 220;
                if (opacity < 1) opacity = 90;
                if (soundEnabled == null) soundEnabled = true;
                if (hideChatDuplicates == null) hideChatDuplicates = true;
            } else if (n.contains("сми") || n.contains("радио")) {
                if (maxCards < 1) maxCards = 2;
                if (callLifetimeSec < 1) callLifetimeSec = 300;
                if (cardWidth < 1) cardWidth = 240;
                if (opacity < 1) opacity = 80;
                if (soundEnabled == null) soundEnabled = true;
                if (hideChatDuplicates == null) hideChatDuplicates = true;
            } else {
                if (maxCards < 1) maxCards = 3;
                if (callLifetimeSec < 1) callLifetimeSec = 300;
                if (cardWidth < 1) cardWidth = 210;
                if (opacity < 1) opacity = 85;
                if (soundEnabled == null) soundEnabled = true;
                if (hideChatDuplicates == null) hideChatDuplicates = true;
            }
            if (callSound == null || callSound.isBlank()) callSound = "minecraft:block.amethyst_block.chime";
            if (soundVolume == null || Float.isNaN(soundVolume) || Float.isInfinite(soundVolume)) soundVolume = 0.8f;
            soundVolume = Math.max(0f, Math.min(1f, soundVolume));
            // Profile values come from JSON and must be bounded just like global settings.
            maxCards = Math.max(1, Math.min(6, maxCards));
            callLifetimeSec = Math.max(30, Math.min(1800, callLifetimeSec));
            cardWidth = Math.max(150, Math.min(320, cardWidth));
            opacity = Math.max(0, Math.min(100, opacity));
        }
    }

    public static final class FactionStyle {
        public String match = "";
        public String color = "#8B949E";
        public String icon = "!";

        public FactionStyle() {}

        public FactionStyle(String match, String color, String icon) {
            this.match = match;
            this.color = color;
            this.icon = icon;
        }
    }

    /** Параметры конструктора объявлений. Подгони под ПРО сервера. */
    public static final class AdSettings {
        public List<String> types = new ArrayList<>(Arrays.asList(
                "Продам", "Куплю", "Обменяю", "Сдам", "Сниму", "Ищу", "Предлагаю"));
        public List<String> categories = new ArrayList<>(Arrays.asList(
                "", "автомобиль марки", "мотоцикл марки", "недвижимость", "набор", "предмет", "услуги"));
        public List<String> contacts = new ArrayList<>(Arrays.asList(
                "Звонить/Писать SMS по номеру ниже.", "Писать SMS по номеру ниже.", "Звонить по номеру ниже.", ""));
        public List<String> forbiddenWords = new ArrayList<>();
        public int maxLength = 250;
        public int minLength = 12;
        public boolean allowColors = true;
        public boolean quoteNames = true;
        public boolean requirePrice = true;
        public boolean requireContact = true;

        void sanitize() {
            if (types == null) types = new ArrayList<>();
            types.removeIf(v -> v == null);
            if (types.isEmpty()) types.addAll(Arrays.asList("Продам", "Куплю"));
            if (categories == null) categories = new ArrayList<>();
            categories.removeIf(v -> v == null);
            if (categories.isEmpty()) categories.add("");
            if (contacts == null) contacts = new ArrayList<>();
            contacts.removeIf(v -> v == null);
            if (contacts.isEmpty()) contacts.add("");
            if (forbiddenWords == null) forbiddenWords = new ArrayList<>();
            forbiddenWords.removeIf(v -> v == null || v.isBlank());
            maxLength = Math.max(20, Math.min(256, maxLength));
            minLength = Math.max(0, Math.min(maxLength, minLength));
        }
    }

    // ---------------------------------------------------------------- значения по умолчанию

    private static List<Profile> defaultProfiles() {
        List<Profile> l = new ArrayList<>();
        l.add(new Profile("Больница", new DockCommand("Вызовы", "calls", 0)));
        l.add(new Profile("ЦПД", new DockCommand("Вызовы", "calls", 0)));
        l.add(new Profile("СМИ", new DockCommand("Доска объявлений", "ad edit", 0)));
        return l;
    }

    private static List<FactionStyle> defaultStyles() {
        List<FactionStyle> l = new ArrayList<>();
        l.add(new FactionStyle("Больница", "#E5484D", "쮧"));
        l.add(new FactionStyle("ЦПД", "#3B82F6", "쯇"));
        l.add(new FactionStyle("Полиц", "#3B82F6", "쯇"));
        return l;
    }

    private static final FactionStyle FALLBACK_STYLE = new FactionStyle("", "#8B949E", "!");

    // ---------------------------------------------------------------- доступ

    public Pattern callRe() { return callRe; }

    public Pattern acceptedRe() { return acceptedRe; }

    public FactionStyle styleFor(String faction) {
        String f = faction == null ? "" : faction.toLowerCase(Locale.ROOT);
        for (FactionStyle s : factionStyles) {
            if (s.match != null && !s.match.isEmpty() && f.contains(s.match.toLowerCase(Locale.ROOT))) return s;
        }
        return FALLBACK_STYLE;
    }

    public Profile profile() {
        for (Profile p : profiles) if (p != null && p.name != null && p.name.equals(activeProfile)) return p;
        return profiles.isEmpty() ? new Profile("Больница") : profiles.get(0);
    }

    public static int rgb(String hex, int fallback) {
        if (hex == null) return fallback;
        String h = hex.trim();
        if (h.startsWith("#")) h = h.substring(1);
        try {
            return Integer.parseInt(h, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public int okColor() { return rgb(colorOk, 0x3FB950); }

    public int warnColor() { return rgb(colorWarn, 0xE3B341); }

    public int dangerColor() { return rgb(colorDanger, 0xF85149); }

    public void storeActiveProfileSettings() {
        Profile p = profile();
        p.maxCards = maxCards;
        p.callLifetimeSec = callLifetimeSec;
        p.cardWidth = cardWidth;
        p.opacity = opacity;
        p.soundEnabled = soundEnabled;
        p.hideChatDuplicates = hideChatDuplicates;
        p.callSound = callSound;
        p.soundVolume = soundVolume;
    }

    // ---------------------------------------------------------------- загрузка / сохранение

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("rpmopshud.json");
    }

    public static HudConfig load() {
        HudConfig cfg = null;
        Path p = path();
        if (Files.exists(p)) {
            try {
                cfg = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), HudConfig.class);
            } catch (Exception e) {
                RpmOpsHudClient.LOG.error("Не удалось прочитать rpmopshud.json, использую значения по умолчанию", e);
            }
        }
        if (cfg == null) cfg = new HudConfig();
        cfg.sanitize();
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            RpmOpsHudClient.LOG.error("Не удалось сохранить rpmopshud.json", e);
        }
    }

    private void sanitize() {
        maxCards = Math.max(1, Math.min(6, maxCards));
        callLifetimeSec = Math.max(30, Math.min(1800, callLifetimeSec));
        opacity = Math.max(20, Math.min(100, opacity));
        deviceX = Math.max(-1, Math.min(10000, deviceX));
        deviceY = Math.max(-1, Math.min(10000, deviceY));
        if (Float.isNaN(deviceScale) || Float.isInfinite(deviceScale)) deviceScale = 1.0f;
        deviceScale = Math.max(0.70f, Math.min(1.40f, deviceScale));
        cardWidth = Math.max(150, Math.min(320, cardWidth));
        soundVolume = Math.max(0f, Math.min(1f, soundVolume));
        adEditChatDelayTicks = Math.max(1, Math.min(60, adEditChatDelayTicks));
        if (profiles == null) profiles = new ArrayList<>();
        profiles.removeIf(p -> p == null);
        if (profiles.isEmpty()) profiles = defaultProfiles();
        for (Profile p : profiles) {
            if (p.name == null || p.name.isBlank()) p.name = "Профиль";
            p.applyPresetDefaults();
            if (p.commands == null) p.commands = new ArrayList<>();
            p.commands.removeIf(cmd -> cmd == null || cmd.command == null || cmd.command.isBlank());
        }
        if (factionStyles == null) factionStyles = new ArrayList<>();
        factionStyles.removeIf(s -> s == null);
        if (factionStyles.isEmpty()) factionStyles = defaultStyles();
        // Migrate only the stock text initials; leave user-customized icons untouched.
        for (FactionStyle style : factionStyles) {
            if (style.match == null || style.icon == null) continue;
            String match = style.match.toLowerCase(Locale.ROOT);
            if (match.contains("больниц") && (style.icon.equals("+") || style.icon.equals("✚"))) style.icon = "쮧";
            else if (match.contains("цпд") && (style.icon.equals("Ц") || style.icon.equals("◇") || style.icon.equals("쮇"))) style.icon = "쯇";
            else if (match.contains("полиц") && (style.icon.equals("П") || style.icon.equals("◇") || style.icon.equals("쮇"))) style.icon = "쯇";
        }
        if (activeProfile == null) activeProfile = "Больница";
        if (callPattern == null || callPattern.isBlank() || callPattern.equals(LEGACY_CALL_PATTERN)) callPattern = DEFAULT_CALL_PATTERN;
        if (acceptedPattern == null || acceptedPattern.isBlank()) acceptedPattern = DEFAULT_ACCEPTED_PATTERN;
        if (callsCommand == null || callsCommand.isBlank()) callsCommand = "calls";
        if (callsMenuTitle == null || callsMenuTitle.isBlank()) callsMenuTitle = "Вызовы";
        if (adMenuTitle == null || adMenuTitle.isBlank()) adMenuTitle = "Доска объявлений";
        if (callSound == null || callSound.isBlank()) callSound = "minecraft:entity.experience_orb.pickup";
        if (menuClickSound == null || menuClickSound.isBlank()) menuClickSound = "minecraft:block.note_block.pling";
        accentHue = clamp01(accentHue, 0.61f);
        accentSaturation = clamp01(accentSaturation, 0.52f);
        accentBrightness = clamp01(accentBrightness, 1.0f);
        if (accentColor == null || !accentColor.matches("#[0-9a-fA-F]{6}")) {
            accentColor = String.format("#%06X", java.awt.Color.HSBtoRGB(accentHue, accentSaturation, accentBrightness) & 0xFFFFFF);
        }
        if (menuBackgroundColor == null || !menuBackgroundColor.matches("#[0-9a-fA-F]{6}")) menuBackgroundColor = "#0A101B";
        if (menuBorderColor == null || !menuBorderColor.matches("#[0-9a-fA-F]{6}")) menuBorderColor = "#75859A";
        if (colorOk == null) colorOk = "#3FB950";
        if (colorWarn == null) colorWarn = "#E3B341";
        if (colorDanger == null) colorDanger = "#F85149";
        if (Float.isNaN(soundVolume) || Float.isInfinite(soundVolume)) soundVolume = 0.8f;
        if (ads == null) ads = new AdSettings();
        ads.sanitize();
        boolean found = false;
        for (Profile p : profiles) if (p.name.equals(activeProfile)) found = true;
        if (!found) activeProfile = profiles.get(0).name;
        callRe = compile(callPattern, DEFAULT_CALL_PATTERN);
        acceptedRe = compile(acceptedPattern, DEFAULT_ACCEPTED_PATTERN);
    }

    private static float clamp01(float value, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return fallback;
        return Math.max(0f, Math.min(1f, value));
    }

    private static Pattern compile(String pattern, String fallback) {
        try {
            return Pattern.compile(pattern, FLAGS);
        } catch (PatternSyntaxException | NullPointerException e) {
            RpmOpsHudClient.LOG.error("Неверное регулярное выражение в конфиге, использую стандартное: {}", pattern);
            return Pattern.compile(fallback, FLAGS);
        }
    }
}
