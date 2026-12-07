package ru.rpmops.hud.ads;

import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Объявление из меню «Доска объявлений» (/ad edit). */
public final class AdEntry {
    private static final Pattern AUTHOR = Pattern.compile("объявление игрока\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public final int slotId;
    public final String author;
    public final String text;

    public AdEntry(int slotId, String author, String text) {
        this.slotId = slotId;
        this.author = author;
        this.text = text;
    }

    /** Разбирает подсказку предмета. Возвращает null, если это не объявление. */
    public static AdEntry parse(int slotId, List<Text> tooltip) {
        if (tooltip == null || tooltip.size() < 2) return null;
        String title = tooltip.get(0).getString().trim();
        if (!title.toLowerCase(Locale.ROOT).contains("объявление игрока")) return null;
        Matcher m = AUTHOR.matcher(title);
        String author = m.find() ? m.group(1).trim() : "?";

        StringBuilder text = new StringBuilder();
        boolean inText = false;
        for (int i = 1; i < tooltip.size(); i++) {
            String s = tooltip.get(i).getString().trim();
            if (s.isEmpty()) continue;
            String low = s.toLowerCase(Locale.ROOT);
            if (low.startsWith("текст:")) {
                inText = true;
                text.append(s.substring(6).trim());
            } else if (low.startsWith("пкм") || low.startsWith("лкм") || low.startsWith("шифт")) {
                inText = false;
            } else if (inText) {
                text.append(' ').append(s);
            }
        }
        if (text.length() == 0) return null;
        return new AdEntry(slotId, author, text.toString().trim());
    }
}
