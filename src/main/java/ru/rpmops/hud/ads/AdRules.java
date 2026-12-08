package ru.rpmops.hud.ads;

import ru.rpmops.hud.config.HudConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Локальная подсказка по регламенту СМИ; окончательное решение всегда остаётся за сотрудником. */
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
    private static final Pattern PRICE_RANGE = Pattern.compile("(?iu)\\bот\\s*[\\d.,]+\\s*\\$?\\s+до\\s+[\\d.,]+\\s*\\$?");
    private static final Pattern SHORT_MONEY = Pattern.compile("(?iu)\\b\\d+(?:[.,]\\d+)?\\s*[кk]\\b");
    private static final Pattern UNFORMATTED_MONEY = Pattern.compile("(?<![\\d.])\\d{4,}(?![\\d.])");
    private static final Pattern PERSONAL_CHAT = Pattern.compile("(?iu)\\b(как дела|буду ждать|привет|напиши мне|скучаю)\\b");
    private static final Pattern NON_RP = Pattern.compile("(?iu)\\b(фурри|фембой|нонрп|non.?rp)\\b");
    private static final Pattern DIRECT_PROHIBITED = Pattern.compile("(?iu)\\b(проституц\\p{L}*|наркот\\p{L}*|боеприпас\\p{L}*|продаж[аеи]?\\s+оруж\\p{L}*)\\b");

    public static String stripColors(String t) {
        return COLOR_CODE.matcher(t == null ? "" : t).replaceAll("");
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
        if (t.length() > s.maxLength)
            out.add(new Issue(true, "Превышена длина: " + t.length() + " из " + s.maxLength));
        if (plain.isEmpty()) {
            out.add(new Issue(true, "После удаления цветовых кодов текст пустой"));
            return out;
        }
        if (plain.length() < s.minLength) out.add(new Issue(false, "Слишком короткий текст"));
        char first = firstLetter(plain);
        if (first != 0 && Character.isLowerCase(first)) out.add(new Issue(false, "Начни с заглавной буквы"));
        if (DOUBLE_SPACE.matcher(plain).find()) out.add(new Issue(false, "Убери повторяющиеся пробелы"));
        char last = plain.charAt(plain.length() - 1);
        if (".!?".indexOf(last) < 0) out.add(new Issue(false, "Поставь знак препинания в конце"));

        int letters = 0, upper = 0;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) upper++;
            }
        }
        if (letters >= 10 && upper * 100 / letters > 60)
            out.add(new Issue(false, "Слишком много заглавных букв"));

        if (PERSONAL_CHAT.matcher(plain).find())
            out.add(new Issue(true, "Похоже на личное общение, а не на объявление"));
        if (NON_RP.matcher(plain).find())
            out.add(new Issue(true, "Есть формулировка, которая может нарушать RP-атмосферу"));
        if (DIRECT_PROHIBITED.matcher(plain).find())
            out.add(new Issue(true, "Обнаружена запрещённая тематика. Нужна RP-проверка по регламенту"));

        if (PRICE_RANGE.matcher(plain).find())
            out.add(new Issue(true, "Диапазон цены или бюджета запрещён"));
        if (SHORT_MONEY.matcher(plain).find())
            out.add(new Issue(false, "Укажи полную сумму со знаком $ вместо сокращения"));
        if (UNFORMATTED_MONEY.matcher(plain).find())
            out.add(new Issue(false, "Проверь формат суммы: разделители тысяч и знак $"));
        if (s.requirePrice && !low.contains("цена") && !low.contains("бюджет"))
            out.add(new Issue(false, "Если цена не задана, добавь «Цена: Договорная» или «Бюджет: Свободный»"));

        boolean buySell = low.startsWith("продам") || low.startsWith("куплю")
                || low.startsWith("обменяю") || low.startsWith("сдам") || low.startsWith("сниму");
        if (buySell && !(low.endsWith("звонить по номеру ниже.")
                || low.endsWith("писать sms по номеру ниже.")
                || low.endsWith("звонить/писать sms по номеру ниже.")
                || low.endsWith("писать смс по номеру ниже.")
                || low.endsWith("звонить/писать смс по номеру ниже."))) {
            out.add(new Issue(false, "Для купли/продажи добавь утверждённую фразу связи"));
        }
        if ((low.contains("бизнес") || low.contains("мероприят") || low.contains("событи"))
                && !low.endsWith("за подробностями обращаться по номеру ниже.")) {
            out.add(new Issue(false, "Для рекламы бизнеса или события нужна финальная фраза о подробностях"));
        }
        if (low.contains("адрес") && !plain.contains("\"") && !plain.contains("«"))
            out.add(new Issue(false, "Название адреса или объекта обычно указывается в кавычках"));
        if ((low.contains("автомобиль") || low.contains("кроссов") || low.contains("мебел"))
                && !plain.contains("\"") && !plain.contains("«"))
            out.add(new Issue(false, "Проверь: название предмета должно быть в кавычках"));

        if (s.requireContact && !buySell && !(low.contains("sms") || low.contains("смс")
                || low.contains("звонить") || low.contains("писать") || low.contains("номер"))) {
            out.add(new Issue(false, "Не указан способ связи"));
        }
        for (String word : s.forbiddenWords) {
            if (word != null && !word.isBlank() && low.contains(word.toLowerCase(Locale.ROOT)))
                out.add(new Issue(true, "Запрещённое слово по пользовательскому фильтру: " + word));
        }
        if (!s.allowColors && COLOR_CODE.matcher(t).find())
            out.add(new Issue(true, "Цветовые коды запрещены настройками"));
        return out;
    }

    public static boolean hasError(List<Issue> issues) {
        for (Issue issue : issues) if (issue.error) return true;
        return false;
    }

    private static char firstLetter(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return s.charAt(i);
        return 0;
    }

    /** Безопасная косметическая правка; не меняет содержание объявления. */
    public static String autofix(String text) {
        String t = text == null ? "" : DOUBLE_SPACE.matcher(text.trim()).replaceAll(" ");
        if (t.isEmpty()) return t;
        StringBuilder sb = new StringBuilder(t);
        int i = 0;
        while (i + 1 < sb.length() && sb.charAt(i) == '&'
                && COLOR_CODE.matcher(sb.substring(i, i + 2)).matches()) i += 2;
        if (i < sb.length() && Character.isLowerCase(sb.charAt(i)))
            sb.setCharAt(i, Character.toUpperCase(sb.charAt(i)));
        t = sb.toString();
        char last = t.charAt(t.length() - 1);
        if (".!?".indexOf(last) < 0) t += ".";
        return t;
    }
}
