package com.subhash.ims.service.receipt.shop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Text handling shared by all layouts. */
public final class ReceiptText {

    private ReceiptText() {}

    private static final Pattern LEADING_CODE = Pattern.compile("^\\d{4,}\\s+");

    /** Lower case without accents, for comparisons. */
    public static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    static String[] lines(String text) {
        return text.replace('\r', '\n').split("\n");
    }

    /** Removes OCR debris and article codes from a product name, and re-cases all-capitals names. */
    static String clean(String name) {
        String s = LEADING_CODE.matcher(name).replaceFirst("");
        s = s.replaceAll("[^\\p{L}\\p{N}\\s'’%.,&/-]", " ").replaceAll("\\s+", " ").strip();
        s = s.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}%.]+$", "");
        // Keep the receipt's own casing ("Gros sel de l'île"); only all-capitals names are re-cased.
        if (s.chars().anyMatch(Character::isLowerCase)) return s;
        StringBuilder out = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ROOT).split(" ")) {
            if (w.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.isLetter(w.charAt(0)) ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
        }
        return out.toString().replaceAll("(?<=\\d)l\\b", "L");
    }

    static int letterCount(String s) {
        int c = 0;
        for (char ch : s.toCharArray()) if (Character.isLetter(ch)) c++;
        return c;
    }

    /** "2,75" or "2.75"; null when it is not a number. */
    static BigDecimal number(String s) {
        try {
            return new BigDecimal(s.replace(',', '.').trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String euros(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €";
    }

    /** The known supermarket named in the first 15 lines, or null. */
    static String shopName(String[] lines, List<String> known) {
        int limit = Math.min(lines.length, 15);
        for (int i = 0; i < limit; i++) {
            String n = norm(lines[i]).replaceAll("[^a-z0-9 ]", "");
            for (String shop : known) {
                String s = norm(shop).replaceAll("[^a-z0-9 ]", "");
                if (!s.isEmpty() && n.contains(s)) return shop;
            }
        }
        return null;
    }

    /** The entry of {@code known} with this name, or null when the user has no such supermarket. */
    static String knownShop(String name, List<String> known) {
        return known.stream().filter(k -> k.equalsIgnoreCase(name)).findFirst().orElse(null);
    }
}
