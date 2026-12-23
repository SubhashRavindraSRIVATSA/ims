package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reader for E.Leclerc tickets: one "NAME  1.50 1" line per article (price, then VAT code), closed by
 * "Total 8 articles 13.01". That total is what makes this reader different: every reading is checked against it,
 * and when two OCR passes disagree on a price, the combination that adds up to it is kept.
 */
public final class LeclercReceipt implements ReceiptLayout {

    private static final Pattern TOTAL = Pattern.compile("\\btotal\\s+(\\d{1,3})\\s+articles?\\b\\D{0,5}(\\d{1,4}[.,]\\d{2})");
    // The name is greedy so that the last amount on the line is the price. OCR often glues the VAT code to the
    // price ("1.501") and adds noise from the background after it.
    private static final Pattern ITEM = Pattern.compile(
            "^(.*\\p{L}.*?)[\\s.]+(-?\\d{1,3}[.,]\\d{2})\\s*€?(?:\\s?\\d)?(?!\\d)(?:\\s+\\D{0,8}\\d{0,2}\\D{0,3})?$");
    private static final Pattern QUANTITY = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kg|g)?\\s*[xX*]\\s*(\\d+[.,]\\d{2,3})\\s*€?(?:\\s*/\\s*kg)?", Pattern.CASE_INSENSITIVE);
    // A discount on the whole ticket, printed after the total.
    private static final Pattern VOUCHER = Pattern.compile("\\bbon imm\\s?edi\\s?at\\b\\D{0,5}(\\d{1,3}[.,]\\d{2})");
    // Names are cut off at the column edge, leaving the first character of the weight: "... BIO 1", "... T65 K"
    private static final Pattern CUT_OFF_END = Pattern.compile("\\s+(?:\\d|[Kk]{1,2})$");
    private static final int MAX_DOUBTFUL_LINES = 12;

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return TOTAL.matcher(ReceiptText.norm(text)).find();
    }

    /** What one OCR pass gave. {@code total} is null when the total line was unreadable. */
    private record Reading(String shop, List<ReceiptItem> items, Integer articles, BigDecimal total,
                           BigDecimal voucher) {}

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        return result(read(text, knownSupermarkets), 0);
    }

    @Override
    public Result combine(String firstText, String secondText, List<String> knownSupermarkets) {
        Reading first = read(firstText, knownSupermarkets);
        Reading second = read(secondText, knownSupermarkets);
        Reading base = second.items().size() > first.items().size() ? second : first;
        Reading other = base == first ? second : first;
        Reading merged = new Reading(
                base.shop() != null ? base.shop() : other.shop(),
                base.items(),
                base.articles() != null ? base.articles() : other.articles(),
                base.total() != null ? base.total() : other.total(),
                base.voucher() != null ? base.voucher() : other.voucher());
        return result(merged, correctPrices(merged, other.items()));
    }

    private static Reading read(String text, List<String> knownSupermarkets) {
        String[] lines = text.replace('\r', '\n').split("\n");
        int end = lines.length;
        Integer articles = null;
        BigDecimal total = null;
        for (int i = 0; i < lines.length; i++) {
            Matcher m = TOTAL.matcher(ReceiptText.norm(lines[i]));
            if (m.find()) {
                end = i;
                articles = Integer.valueOf(m.group(1));
                total = ReceiptText.number(m.group(2));
                break;
            }
        }
        // Articles start under the "TTC TVA" column heading.
        int start = 0;
        for (int i = 0; i < end; i++) {
            if (ReceiptText.norm(lines[i]).matches(".*\\btva\\b.*")) start = i + 1;
        }

        List<ReceiptItem> items = new ArrayList<>();
        String pendingName = null;   // a name without a price, above its "2 x 1.25" line
        for (int i = start; i < end; i++) {
            String line = lines[i].strip();
            if (line.isEmpty()) continue;

            Matcher q = QUANTITY.matcher(line);
            if (q.find() && (pendingName != null || !items.isEmpty())
                    && ReceiptText.letterCount(line.substring(0, q.start())) < 3) {
                QuantityDetail.apply(items, q, pendingName);
                pendingName = null;
                continue;
            }
            Matcher m = ITEM.matcher(line);
            if (!m.matches()) {
                pendingName = ReceiptText.letterCount(line) >= 3 ? line : null;
                continue;
            }
            pendingName = null;
            BigDecimal price = ReceiptText.number(m.group(2));
            String name = m.group(1).strip();
            if (price.signum() < 0 || name.endsWith("-")) {          // discount on the article above
                if (!items.isEmpty()) {
                    ReceiptItem previous = items.get(items.size() - 1);
                    previous.discount = previous.discount.add(price.abs());
                }
                continue;
            }
            ReceiptItem item = ReceiptItem.of(
                    CUT_OFF_END.matcher(name).replaceFirst(""), BigDecimal.ONE, Units.UNITS, price);
            if (item != null) items.add(item);
        }

        BigDecimal voucher = null;
        for (int i = end; i < lines.length && voucher == null; i++) {
            Matcher m = VOUCHER.matcher(ReceiptText.norm(lines[i]));
            if (m.find()) voucher = ReceiptText.number(m.group(1));
        }
        return new Reading(shopAbove(lines, start, knownSupermarkets), items, articles, total, voucher);
    }

    /** The shop name is only looked for above the articles, so a product name is never mistaken for it. */
    private static String shopAbove(String[] lines, int start, List<String> knownSupermarkets) {
        return ReceiptText.shopName(Arrays.copyOf(lines, start), knownSupermarkets);
    }

    /**
     * Swaps in prices from the other reading when exactly one combination adds up to the printed total.
     * Returns how many prices were changed.
     */
    private static int correctPrices(Reading reading, List<ReceiptItem> others) {
        if (reading.total() == null || ReceiptItem.sum(reading.items()).compareTo(reading.total()) == 0) return 0;

        List<ReceiptItem> doubtful = new ArrayList<>();
        List<BigDecimal> alternatives = new ArrayList<>();
        for (ReceiptItem item : reading.items()) {
            ReceiptItem twin = twin(item, others);
            if (twin != null && twin.shelfPrice.compareTo(item.shelfPrice) != 0) {
                doubtful.add(item);
                alternatives.add(twin.shelfPrice);
            }
        }
        if (doubtful.isEmpty() || doubtful.size() > MAX_DOUBTFUL_LINES) return 0;

        List<BigDecimal> original = doubtful.stream().map(i -> i.shelfPrice).toList();
        int found = 0, solutions = 0;
        for (int mask = 1; mask < 1 << doubtful.size(); mask++) {
            apply(doubtful, original, alternatives, mask);
            if (ReceiptItem.sum(reading.items()).compareTo(reading.total()) == 0) {
                found = mask;
                solutions++;
            }
        }
        apply(doubtful, original, alternatives, solutions == 1 ? found : 0);
        return solutions == 1 ? Integer.bitCount(found) : 0;
    }

    private static void apply(List<ReceiptItem> items, List<BigDecimal> original, List<BigDecimal> alternatives,
                              int mask) {
        for (int i = 0; i < items.size(); i++) {
            items.get(i).shelfPrice = (mask & 1 << i) != 0 ? alternatives.get(i) : original.get(i);
        }
    }

    /** The same article in the other reading: the line sharing the most words, at least half of them. */
    private static ReceiptItem twin(ReceiptItem item, List<ReceiptItem> others) {
        Set<String> words = words(item.name);
        ReceiptItem best = null;
        int bestShared = (words.size() + 1) / 2 - 1;
        for (ReceiptItem other : others) {
            Set<String> shared = words(other.name);
            shared.retainAll(words);
            if (shared.size() > bestShared) {
                best = other;
                bestShared = shared.size();
            }
        }
        return best;
    }

    private static Set<String> words(String name) {
        return new HashSet<>(Arrays.asList(ReceiptText.norm(name).split("[^a-z0-9]+")));
    }

    /** A weighed article counts as one, whatever its weight. */
    private static int articleCount(List<ReceiptItem> items) {
        return items.stream().mapToInt(i -> i.unit == Units.UNITS ? i.quantity.intValue() : 1).sum();
    }

    private static Result result(Reading r, int corrected) {
        List<String> warnings = new ArrayList<>();
        String shop = r.shop();
        if (shop == null) {
            // The logo is often cut off the photo; the layout is the clue that is left.
            shop = "Leclerc";
            warnings.add("The shop name could not be read. Leclerc was chosen from the layout; please check it.");
        }
        boolean complete = false;
        if (r.items().isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        } else if (r.total() == null) {
            warnings.add("The receipt total could not be read, so the prices are not checked.");
        } else {
            boolean countOk = articleCount(r.items()) == r.articles();
            boolean totalOk = ReceiptItem.sum(r.items()).compareTo(r.total()) == 0;
            complete = countOk && totalOk;
            if (!countOk) {
                warnings.add("The receipt says it has " + r.articles() + " articles but " + articleCount(r.items())
                        + " were read. Please compare with the receipt.");
            }
            if (!totalOk) {
                warnings.add("The lines add up to " + ReceiptText.euros(ReceiptItem.sum(r.items())) + " but the receipt says "
                        + ReceiptText.euros(r.total()) + ". Please check the prices.");
            }
        }
        if (corrected > 0) {
            warnings.add(corrected + " price(s) were taken from a second reading so that the lines match the total.");
        }
        if (r.voucher() != null) {
            warnings.add("A discount of " + ReceiptText.euros(r.voucher()) + " was taken off the whole receipt. "
                    + "It is not applied to any product price.");
        }
        return new Result(shop, r.items().stream().map(ReceiptItem::toLine).toList(),
                warnings, complete);
    }

}
