package ru.rpmops.hud.ads;

import ru.rpmops.hud.config.HudConfig;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Сборка и разбор текста объявления. Формат: «Продам набор "Название". Цена: 500.000$. Писать SMS по номеру ниже.» */
public final class AdText {
    private AdText() {}

    private static final Pattern PRICE = Pattern.compile(
            "(?iu)(?:цена|за)\\s*[:\\-]?\\s*((?:\\d[\\d.,\\s]*\\d|\\d)\\s*\\$?|договорн\\p{L}*)");
    private static final Pattern CONTACT = Pattern.compile("(?iu)(звонить|писать)[^.]*номер[^.]*\\.?");

    public static final class Parsed {
        public int typeIdx = -1;
        public int catIdx = 0;
        public String name = "";
        public String price = "";
    }

    public static String build(String type, String category, String name, String price, String contact, boolean quote) {
        StringBuilder sb = new StringBuilder();
        if (!type.isBlank()) sb.append(type.trim()).append(' ');
        if (!category.isBlank()) sb.append(category.trim()).append(' ');
        String n = name.trim();
        if (!n.isEmpty()) sb.append(quote ? "\"" + n + "\"" : n);
        String s = sb.toString().trim();
        if (!s.isEmpty() && ".!?".indexOf(s.charAt(s.length() - 1)) < 0) s += ".";
        String p = normalizePrice(price);
        if (!p.isEmpty()) s += " Цена: " + (p.endsWith(".") ? p : p + ".");
        if (!contact.isBlank()) s += " " + contact.trim();
        s = s.trim();
        if (!s.isEmpty() && Character.isLowerCase(s.charAt(0))) s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        return s;
    }

    public static String normalizePrice(String price) {
        String p = price == null ? "" : price.trim();
        if (p.isEmpty()) return "";
        if (p.toLowerCase(Locale.ROOT).startsWith("дог")) return "Договорная";
        boolean hasLetters = Pattern.compile("\\p{L}").matcher(p).find();
        String digits = p.replaceAll("[^0-9]", "");
        if (!hasLetters && !digits.isEmpty()) return group(digits) + "$";
        return p;
    }

    private static String group(String digits) {
        StringBuilder sb = new StringBuilder();
        int n = digits.length();
        for (int i = 0; i < n; i++) {
            sb.append(digits.charAt(i));
            int left = n - 1 - i;
            if (left > 0 && left % 3 == 0) sb.append('.');
        }
        return sb.toString();
    }

    /** Пытается разложить исходный текст игрока на тип, категорию, название и цену. */
    public static Parsed parse(String original, HudConfig.AdSettings s) {
        Parsed p = new Parsed();
        String t = original == null ? "" : original.trim();
        String low = t.toLowerCase(Locale.ROOT);

        for (int i = 0; i < s.types.size(); i++) {
            String ty = s.types.get(i).toLowerCase(Locale.ROOT);
            if (!ty.isEmpty() && (low.startsWith(ty + " ") || low.equals(ty))) {
                p.typeIdx = i;
                t = t.substring(ty.length()).trim();
                low = t.toLowerCase(Locale.ROOT);
                break;
            }
        }

        int bestLen = 0;
        for (int i = 0; i < s.categories.size(); i++) {
            String c = s.categories.get(i).toLowerCase(Locale.ROOT);
            if (!c.isEmpty() && low.startsWith(c) && c.length() > bestLen) {
                p.catIdx = i;
                bestLen = c.length();
            }
        }
        if (bestLen > 0) t = t.substring(bestLen).trim();

        Matcher m = PRICE.matcher(t);
        if (m.find()) {
            p.price = m.group(1).trim();
            t = (t.substring(0, m.start()) + " " + t.substring(m.end())).trim();
        }
        t = CONTACT.matcher(t).replaceAll("").trim();
        t = t.replaceAll("^[\\s\"«»“”]+", "").replaceAll("[\\s\"«»“”.,;:]+$", "");
        p.name = t;
        return p;
    }
}
