package com.subhash.ims.service.receipt;

import com.subhash.ims.entity.Units;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rule-based reader for the plain text of a (mostly French) supermarket receipt.
 * It is a best effort: OCR text is noisy, so the UI always lets the user review the result.
 */
@Component
public class ReceiptParser {

    /**
     * One purchased product as read from the receipt. {@code unitPrice} is what was actually paid per unit
     * (after discounts); {@code description} keeps the shelf price, discount and article reference, or is null.
     */
    public record Line(String name, BigDecimal quantity, Units unit, BigDecimal unitPrice, String description) {}

    /** {@code complete}: the receipt states its number of lines and exactly that many were read. */
    public record Result(String supermarket, List<Line> lines, List<String> warnings, boolean complete) {}

    // Action prints the numbers on one line, "3006035  1,57  1  1  1,57" (code, price, quantity, VAT, total),
    // and the name on the following line(s). Quantity and VAT are often garbled, so they are not captured.
    private static final Pattern CODE_ROW = Pattern.compile(
            "^\\D{0,4}(\\d{6,9})\\s+(\\d{1,4}[.,]\\d{2})\\s+(?:\\S{1,3}\\s+){0,3}(\\d{1,4}[.,]\\d{2})\\d?\\W*$");

    // VAT code after a price: "B", or "A T" (Lidl; OCR often reads it as "AT")
    private static final String TAX_CODE = "(?:[A-D]\\s*T|[A-Za-z0-9])?";
    // "LAIT DEMI ECREME 1L   1,15 B" -> name + total price (+ optional currency / VAT code)
    private static final Pattern PRICE_LINE = Pattern.compile(
            "^(.*?)\\s+(-?\\d{1,4}[.,]\\d{2})\\s*(?:€|EUR|eur)?\\s*" + TAX_CODE + "\\s*$");
    // Columns "name  unit price  quantity  total": "Avocat 0,99 2 1,98 A T" (a quantity of 1 is often misread as l, I or |)
    private static final Pattern COLUMN_LINE = Pattern.compile(
            "^(.+?)\\s+(\\d{1,4}[.,]\\d{2})\\s+(?:[xX*]\\s*)?(\\d{1,3}|[lI|])\\s+(\\d{1,4}[.,]\\d{2})\\s*(?:€|EUR)?\\s*"
                    + TAX_CODE + "\\s*$");
    private static final Pattern DECLARED_LINES = Pattern.compile("^nombre (?:de )?lignes\\s*:?\\s*(\\d+)");
    // A long article number printed after the name: "Short H Vert 0493428"
    private static final Pattern TRAILING_REF = Pattern.compile("\\s+(\\d{6,})$");
    // "0,532 kg x 3,99 €/kg" or "3 x 1,15"
    private static final Pattern QTY_DETAIL = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kg|g)?\\s*[xX*]\\s*(\\d+[.,]\\d{2,3})\\s*(?:€|eur)?\\s*(?:/\\s*kg)?",
            Pattern.CASE_INSENSITIVE);
    // Grand Frais weighs with the packaging, then takes it off: "Tare 0.005 kg x 1.99 €/kg -0.01€"
    private static final Pattern TARE = Pattern.compile("^tare\\s+(\\d+[.,]\\d+)\\s*kg\\b");
    // Grand Frais names end in origin or packaging words, often cut off: "Poivron Vert Espagne V"
    private static final Pattern ORIGIN_OR_PACKING = Pattern.compile(
            "\\s+(?:import|impo|imp|espagne|esp|france|maroc|italie|colis|coli)\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DANGLING_WORD = Pattern.compile("\\s+(?:de|d['’])$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEADING_QTY = Pattern.compile("^(\\d{1,2})\\s*[xX*]\\s+(.*)$");
    private static final Pattern LEADING_CODE = Pattern.compile("^\\d{4,}\\s+");
    private static final Pattern END_OF_ITEMS = Pattern.compile("^(?:\\d+\\s+)?(total|net a payer|a payer|montant|nombre (de )?lignes)\\b.*");
    private static final Pattern SKIP = Pattern.compile(
            "\\b(sous total|tva|t\\.v\\.a|carte|cb|visa|mastercard|espece|especes|rendu|monnaie|merci|ticket|siret|tel|www|"
                    + "caisse|caissier|hotesse|facture|cagnotte|fidelite|points?|articles?|bancaire|euro)\\b"
                    + "|\\d{2}[/.]\\d{2}[/.]\\d{2,4}|\\d{1,2}[:h]\\d{2}");

    public Result parse(String text, List<String> knownSupermarkets) {
        String[] rawLines = text.replace('\r', '\n').split("\n");
        List<String> warnings = new ArrayList<>();
        String shop = detectShop(rawLines, knownSupermarkets);

        List<Item> items = new ArrayList<>();
        String pendingName = null;   // a name line without a price, e.g. "BANANES" above its weight line
        // "Nombre de lignes: 8", used to spot lines that were missed (Action prints it after the total)
        Integer declared = Arrays.stream(rawLines).map(l -> DECLARED_LINES.matcher(norm(l)))
                .filter(Matcher::find).map(m -> Integer.valueOf(m.group(1))).findFirst().orElse(null);
        boolean codeRows = Arrays.stream(rawLines).anyMatch(l -> CODE_ROW.matcher(l.strip()).matches());
        if (codeRows) {
            items = readCodeRows(rawLines);
            if (shop == null) {
                shop = knownSupermarkets.stream().filter(k -> k.equalsIgnoreCase("Action")).findFirst().orElse(null);
            }
        }
        for (String raw : codeRows ? new String[0] : rawLines) {
            String line = raw.strip().replaceAll("\\s{2,}", "  ");
            if (line.isEmpty()) continue;
            String n = norm(line);

            if (END_OF_ITEMS.matcher(n).matches() && !items.isEmpty()) break;

            Matcher tare = TARE.matcher(n);
            if (tare.find()) {
                if (!items.isEmpty()) removeTare(items.get(items.size() - 1), number(tare.group(1)));
                continue;
            }

            // Quantity / weight details belonging to the previous product ("0,710 kg x 2,72 EUR/kg").
            Matcher q = QTY_DETAIL.matcher(line);
            if (q.find() && (pendingName != null || !items.isEmpty()) && letterCount(strip(line, q)) < 3) {
                applyDetail(items, q, pendingName);
                pendingName = null;
                continue;
            }

            Item column = columnItem(line);
            if (column != null) {
                items.add(column);
                pendingName = null;
                continue;
            }

            Matcher m = PRICE_LINE.matcher(line);
            if (!m.matches()) {
                String cand = clean(line);
                pendingName = letterCount(cand) >= 3 && !SKIP.matcher(n).find() ? cand : null;
                continue;
            }
            pendingName = null;
            BigDecimal total = number(m.group(2));
            if (total == null) continue;

            // Discount lines ("Réduction Lidl Plus -0,66") reduce the previous product.
            if (total.signum() < 0) {
                if (!items.isEmpty()) {
                    Item prev = items.get(items.size() - 1);
                    prev.discount = prev.discount.add(total.negate());
                }
                continue;
            }
            if (SKIP.matcher(n).find()) continue;

            String name = m.group(1).strip();
            BigDecimal qty = BigDecimal.ONE;
            Matcher lq = LEADING_QTY.matcher(name);
            if (lq.matches()) {
                qty = new BigDecimal(lq.group(1));
                name = lq.group(2);
            }
            if (qty.signum() == 0) continue;
            Item item = item(name, qty, Units.UNITS, total.divide(qty, 3, RoundingMode.HALF_UP));
            if (item != null) items.add(item);
        }

        if (items.isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        } else if (declared != null && declared != items.size()) {
            warnings.add("The receipt says it has " + declared + " lines but " + items.size()
                    + " were read. Please compare with the receipt.");
        }
        boolean grandFrais = shop != null && norm(shop).equals("grand frais");
        List<Line> lines = items.stream().map(Item::toLine).map(l -> grandFrais ? shortenName(l) : l).toList();
        return new Result(shop, lines, warnings,
                declared != null && declared == items.size());
    }

    /** The weight is what was paid for, so the packaging comes off the quantity and the price per kg stays. */
    private static void removeTare(Item item, BigDecimal tare) {
        if (tare != null && item.unit == Units.KILOGRAMS && item.quantity.compareTo(tare) > 0) {
            item.quantity = item.quantity.subtract(tare);
        }
    }

    /** Drops origin and packaging words from the name; the receipt's wording is kept in the description. */
    private static Line shortenName(Line line) {
        String name = DANGLING_WORD.matcher(ORIGIN_OR_PACKING.matcher(line.name()).replaceFirst("")).replaceFirst("");
        if (name.equals(line.name()) || letterCount(name) < 3) return line;
        String note = "On receipt: " + line.name();
        return new Line(name, line.quantity(), line.unit(), line.unitPrice(),
                line.description() == null ? note : note + ". " + line.description());
    }

    /**
     * Reads the receipt again from a second source (an enhanced OCR pass) when the first reading is incomplete,
     * and keeps whichever found more.
     */
    public Result parseBest(Supplier<String> first, Supplier<String> second, List<String> knownSupermarkets) {
        Result a = parse(first.get(), knownSupermarkets);
        if (a.complete()) return a;
        Result b = parse(second.get(), knownSupermarkets);
        return b.complete() || b.lines().size() > a.lines().size() ? b : a;
    }

    /** Each numbers row starts an article; up to two lines below it form its name. */
    private static List<Item> readCodeRows(String[] rawLines) {
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < rawLines.length; i++) {
            Matcher row = CODE_ROW.matcher(rawLines[i].strip());
            if (!row.matches()) continue;
            BigDecimal price = number(row.group(2));
            BigDecimal total = number(row.group(3));
            if (price == null || total == null || price.signum() == 0) continue;
            BigDecimal qty = total.divide(price, 0, RoundingMode.HALF_UP).max(BigDecimal.ONE);

            StringBuilder name = new StringBuilder();
            int taken = 0;
            for (int j = i + 1; j < rawLines.length && taken < 2; j++) {
                String next = rawLines[j].strip();
                if (next.isEmpty()) continue;
                if (CODE_ROW.matcher(next).matches() || END_OF_ITEMS.matcher(norm(next)).matches()) break;
                name.append(' ').append(next);
                taken++;
            }
            String text = clean(name.toString().replaceAll("(?i)\\bdiv\\.\\s*var\\b\\.?", " "));
            if (letterCount(text) < 3) continue;
            text = Character.toUpperCase(text.charAt(0)) + text.substring(1);
            items.add(new Item(text, row.group(1), qty, Units.UNITS, price));
        }
        return items;
    }

    /** A product while its weight and discount lines are still being collected. */
    private static final class Item {
        final String name;
        final String reference;
        BigDecimal quantity;
        Units unit;
        BigDecimal shelfPrice;
        BigDecimal discount = BigDecimal.ZERO;

        Item(String name, String reference, BigDecimal quantity, Units unit, BigDecimal shelfPrice) {
            this.name = name;
            this.reference = reference;
            this.quantity = quantity;
            this.unit = unit;
            this.shelfPrice = shelfPrice;
        }

        Line toLine() {
            BigDecimal paid = shelfPrice;
            List<String> notes = new ArrayList<>();
            if (discount.signum() > 0) {
                BigDecimal total = shelfPrice.multiply(quantity).subtract(discount).max(BigDecimal.ZERO);
                paid = total.divide(quantity, 3, RoundingMode.HALF_UP);
                notes.add("Shelf price " + euros(shelfPrice) + (unit == Units.KILOGRAMS ? "/kg" : "")
                        + ", discount " + euros(discount));
            }
            if (reference != null) notes.add("Ref. " + reference);
            return new Line(name, quantity, unit, paid, notes.isEmpty() ? null : String.join(". ", notes));
        }

        private static String euros(BigDecimal v) {
            return v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €";
        }
    }

    /** Cleans the name and splits off the article number; null when what is left is not a product name. */
    private static Item item(String rawName, BigDecimal quantity, Units unit, BigDecimal shelfPrice) {
        String name = clean(rawName);
        String reference = null;
        Matcher ref = TRAILING_REF.matcher(name);
        if (ref.find()) {
            reference = ref.group(1);
            name = name.substring(0, ref.start());
        }
        return letterCount(name) < 3 ? null : new Item(name, reference, quantity, unit, shelfPrice);
    }

    /** Reads a "name, unit price, quantity, total" line, only when the three numbers agree with each other. */
    private static Item columnItem(String line) {
        Matcher m = COLUMN_LINE.matcher(line);
        if (!m.matches()) return null;
        BigDecimal price = number(m.group(2));
        BigDecimal total = number(m.group(4));
        if (price == null || total == null || price.signum() == 0) return null;
        BigDecimal qty = m.group(3).matches("\\d+")
                ? new BigDecimal(m.group(3))
                : total.divide(price, 0, RoundingMode.HALF_UP);
        boolean consistent = qty.signum() > 0
                && price.multiply(qty).subtract(total).abs().compareTo(new BigDecimal("0.02")) <= 0;
        return consistent ? item(m.group(1), qty, Units.UNITS, price) : null;
    }

    private void applyDetail(List<Item> items, Matcher q, String pendingName) {
        BigDecimal amount = number(q.group(1));
        BigDecimal price = number(q.group(3));
        if (amount == null || price == null || amount.signum() == 0) return;
        Units unit = Units.UNITS;
        String symbol = q.group(2) == null ? "" : q.group(2).toLowerCase(Locale.ROOT);
        if (symbol.equals("kg")) {
            unit = Units.KILOGRAMS;
        } else if (symbol.equals("g")) {
            unit = Units.KILOGRAMS;
            amount = amount.movePointLeft(3);
        }
        // The name sits on its own line above ("BANANES"), otherwise the detail belongs to the previous product.
        if (pendingName != null) {
            Item item = item(pendingName, amount, unit, price);
            if (item != null) items.add(item);
        } else {
            Item prev = items.get(items.size() - 1);
            prev.quantity = amount;
            prev.unit = unit;
            prev.shelfPrice = price;
        }
    }

    private String detectShop(String[] lines, List<String> known) {
        int limit = Math.min(lines.length, 15);
        for (int i = 0; i < limit; i++) {
            String n = norm(lines[i]).replaceAll("[^a-z0-9 ]", "");
            for (String shop : known) {
                String s = norm(shop).replaceAll("[^a-z0-9 ]", "");
                if (!s.isEmpty() && n.contains(s)) return shop;
            }
        }
        boolean lidlPlus = Arrays.stream(lines).anyMatch(l -> norm(l).contains("lidl plus"));
        return lidlPlus ? known.stream().filter(k -> k.equalsIgnoreCase("Lidl")).findFirst().orElse(null) : null;
    }

    // ------------------------------------------------------------------ helpers

    private static String strip(String line, Matcher q) {
        return line.substring(0, q.start()) + " " + line.substring(q.end());
    }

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

    private static int letterCount(String s) {
        int c = 0;
        for (char ch : s.toCharArray()) if (Character.isLetter(ch)) c++;
        return c;
    }

    private static BigDecimal number(String s) {
        try {
            return new BigDecimal(s.replace(',', '.').trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }
}
