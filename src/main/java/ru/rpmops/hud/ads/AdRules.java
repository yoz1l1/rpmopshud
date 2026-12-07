package ru.rpmops.hud.ads;

import ru.rpmops.hud.config.HudConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Проверка текста объявления. Правила настраиваются в конфиге (ads.*), подгони под ПРО. */
public final class AdRules {
    private AdRules() {}

    public static final class Issue {
        public final boolean error;
        public final String message;

        public Issue(boolean error, String message) {
            this.error = error;
            this.message = message;
        }
    }

    private static final Pattern COLOR_CODE = Pattern.compile("(?i)&[0-9a-fk-or]");
    private static final Pattern DOUBLE_SPACE = Pattern.compile("\\s{2,}");
    private static final Pattern BIG_NUMBER = Pattern.compile("(?<![\\d.])\\d{4,}(?![\\d.])");

    public static String stripColors(String t) {
        return COLOR_CODE.matcher(t).replaceAll("");
    }

    public static List<Issue> check(String text, HudConfig.AdSettings s) {
        List<Issue> out = new ArrayList<>();
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            out.add(new Issue(true, "Текст пустой"));
            return out;
        }
        String plain = stripColors(t);
        String low = plain.toLowerCase(Locale.ROOT);

        if (t.length() > s.maxLength) out.add(new Issue(true, "Слишком длинно: " + t.length() + " из " + s.maxLength));
        if (plain.isEmpty()) {
            out.add(new Issue(true, "После удаления цветовых кодов текст пустой"));
            return out;
        }
        if (plain.length() < s.minLength) out.add(new Issue(false, "Слишком коротко"));

        char first = firstLetter(plain);
        if (first != 0 && Character.isLowerCase(first)) out.add(new Issue(false, "Начни с заглавной буквы"));
        if (DOUBLE_SPACE.matcher(plain).find()) out.add(new Issue(false, "Двойные пробелы"));

        int letters = 0;
        int upper = 0;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) upper++;
            }
        }
        if (letters >= 10 && upper * 100 / letters > 60) out.add(new Issue(false, "Слишком много КАПСА"));

        char last = plain.charAt(plain.length() - 1);
        if (".!?".indexOf(last) < 0) out.add(new Issue(false, "Нет точки в конце"));

        if (s.requirePrice && !low.contains("цена")) out.add(new Issue(false, "Не указана цена"));
        if (s.requireContact && !(low.contains("sms") || low.contains("смс") || low.contains("звонить")
                || low.contains("писать") || low.contains("номер"))) {
            out.add(new Issue(false, "Нет способа связи"));
        }
        if (BIG_NUMBER.matcher(plain).find()) out.add(new Issue(false, "Большие числа лучше писать так: 500.000$"));

        for (String w : s.forbiddenWords) {
            if (w != null && !w.isBlank() && low.contains(w.toLowerCase(Locale.ROOT))) {
                out.add(new Issue(true, "Запрещённое слово: " + w));
            }
        }
        if (!s.allowColors && COLOR_CODE.matcher(t).find()) out.add(new Issue(true, "Цветовые коды запрещены"));
        return out;
    }

    public static boolean hasError(List<Issue> issues) {
        for (Issue i : issues) if (i.error) return true;
        return false;
    }

    private static char firstLetter(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isLetter(s.charAt(i))) return s.charAt(i);
        }
        return 0;
    }

    /** Простая автоправка: пробелы, заглавная буква, точка в конце. */
    public static String autofix(String text) {
        String t = text == null ? "" : DOUBLE_SPACE.matcher(text.trim()).replaceAll(" ");
        if (t.isEmpty()) return t;
        StringBuilder sb = new StringBuilder(t);
        int i = 0;
        while (i + 1 < sb.length() && sb.charAt(i) == '&' && COLOR_CODE.matcher(sb.substring(i, i + 2)).matches()) i += 2;
        if (i < sb.length() && Character.isLowerCase(sb.charAt(i))) sb.setCharAt(i, Character.toUpperCase(sb.charAt(i)));
        t = sb.toString();
        char last = t.charAt(t.length() - 1);
        if (".!?".indexOf(last) < 0) t += ".";
        return t;
    }
}
