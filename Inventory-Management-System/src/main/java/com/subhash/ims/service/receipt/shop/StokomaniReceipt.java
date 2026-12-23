package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reader for Stokomani tickets:
 * <pre>
 * DESCRIPTION / EAN                    PRIX EUR  G
 * X PLATEAU EN BOIS CE 8721305038933       3,99  7
 *   50% DE REMISE                          2,00-
 * GANT PRINTE 18X32C 3666989459771         3,99  7
 * TOTAL                                    9,97
 * </pre>
 * A discount belongs to the article above it. The article number marks a product line even when OCR loses the
 * price, so a price missing from one reading can be taken from another.
 */
public final class StokomaniReceipt implements ReceiptLayout {

    private static final Pattern SIGNATURE = Pattern.compile("\\bstokoman|\\bdescription\\W{0,3}ean\\b");
    // name, 13-digit article number (OCR may split it or add a digit), then whatever is left of the price columns
    private static final Pattern ITEM = Pattern.compile("^(.*\\p{L}.*?)\\s+(\\d{4} ?\\d{8,10})(?!\\d)(.*)$");
    private static final Pattern PRICE = Pattern.compile("(\\d{1,4}[.,]\\d{2})(?!\\d)");
    private static final Pattern DISCOUNT = Pattern.compile("\\bremise\\b.*?(\\d{1,4}[.,]\\d{2})\\s*-");
    private static final Pattern TOTAL = Pattern.compile("^\\W*total\\s+(\\d{1,4}[.,]\\d{2})\\b");
    // A flag printed in front of discounted articles, read as X, K or À
    private static final Pattern LEADING_FLAG = Pattern.compile("^[XxKÀ*]\\s+");

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return SIGNATURE.matcher(ReceiptText.norm(text)).find();
    }

    private static final class Entry {
        String name;
        String ean;
        BigDecimal price;                       // null when OCR lost it
        BigDecimal discount = BigDecimal.ZERO;
    }

    private record Reading(List<Entry> entries, BigDecimal total) {}

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        return read(List.of(text), knownSupermarkets);
    }

    @Override
    public Result combine(String firstText, String secondText, List<String> knownSupermarkets) {
        return read(List.of(firstText, secondText), knownSupermarkets);
    }

    /** {@code texts}: one or more OCR readings of the same ticket, the most legible first. */
    private static Result read(List<String> texts, List<String> knownSupermarkets) {
        List<Reading> readings = texts.stream().map(StokomaniReceipt::read).toList();
        // The reading with the most articles leads (the first one on a tie); the others fill its gaps.
        Reading base = readings.stream()
                .reduce((a, b) -> b.entries().size() > a.entries().size() ? b : a).orElseThrow();
        BigDecimal total = base.total();
        for (Reading other : readings) {
            if (other == base) continue;
            if (total == null) total = other.total();
            fill(base.entries(), other.entries());
        }

        List<ReceiptItem> items = new ArrayList<>();
        List<String> unpriced = new ArrayList<>();
        for (Entry e : base.entries()) {
            ReceiptItem item = e.price == null ? null
                    : ReceiptItem.of(e.name, BigDecimal.ONE, Units.UNITS, e.price);
            if (item == null) {
                unpriced.add(e.name);
            } else {
                item.discount = e.discount;
                items.add(item);
            }
        }

        List<String> warnings = new ArrayList<>();
        BigDecimal sum = items.stream().map(i -> i.shelfPrice.subtract(i.discount))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean complete = !items.isEmpty() && unpriced.isEmpty() && total != null && sum.compareTo(total) == 0;
        if (items.isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        }
        if (!unpriced.isEmpty()) {
            warnings.add("No price could be read for: " + String.join(", ", unpriced) + ". Please add by hand.");
        }
        if (total == null) {
            warnings.add("The receipt total could not be read, so the prices are not checked.");
        } else if (!items.isEmpty() && sum.compareTo(total) != 0) {
            warnings.add("The lines add up to " + ReceiptText.euros(sum) + " but the receipt says " + ReceiptText.euros(total)
                    + ". Please check the prices and discounts.");
        }
        String shop = ReceiptText.shopName(texts.get(0).split("\n"), knownSupermarkets);
        if (shop == null) {
            shop = "Stokomani";
        }
        return new Result(shop, items.stream().map(ReceiptItem::toLine).toList(),
                warnings, complete);
    }

    private static Reading read(String text) {
        List<Entry> entries = new ArrayList<>();
        BigDecimal total = null;
        for (String raw : text.replace('\r', '\n').split("\n")) {
            String line = raw.strip();
            String n = ReceiptText.norm(line);
            // Articles start under the column heading; above it, the shop's SIRET number looks like one.
            if (n.contains("siret") || n.matches(".*\\bdescription\\W{0,3}ean\\b.*")) {
                entries.clear();
                continue;
            }
            Matcher t = TOTAL.matcher(n);
            if (t.find()) {
                total = ReceiptText.number(t.group(1));
                break;
            }
            Matcher d = DISCOUNT.matcher(n);
            if (d.find()) {
                if (!entries.isEmpty()) {
                    Entry previous = entries.get(entries.size() - 1);
                    previous.discount = previous.discount.add(ReceiptText.number(d.group(1)));
                }
                continue;
            }
            Matcher m = ITEM.matcher(line);
            if (!m.matches()) continue;
            Entry e = new Entry();
            e.name = LEADING_FLAG.matcher(m.group(1)).replaceFirst("");
            e.ean = m.group(2).replace(" ", "");
            Matcher price = PRICE.matcher(m.group(3));
            if (price.find()) e.price = ReceiptText.number(price.group(1));
            entries.add(e);
        }
        return new Reading(entries, total);
    }

    /** Takes prices and discounts the base reading lacks from the same article in another reading. */
    private static void fill(List<Entry> base, List<Entry> others) {
        for (int i = 0; i < base.size(); i++) {
            Entry entry = base.get(i);
            Entry twin = others.size() == base.size() ? others.get(i) : others.stream()
                    .filter(o -> o.ean.equals(entry.ean) || firstWord(o.name).equals(firstWord(entry.name)))
                    .findFirst().orElse(null);
            if (twin == null) continue;
            if (entry.price == null) entry.price = twin.price;
            if (entry.discount.signum() == 0) entry.discount = twin.discount;
        }
    }

    private static String firstWord(String name) {
        return ReceiptText.norm(name).split("\\s+")[0];
    }

}
