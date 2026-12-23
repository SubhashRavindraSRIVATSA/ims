package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reader for Aldi tickets:
 * <pre>
 * MINI PAPILLOTES 180G          5,99 € 1
 *        1 x    5,99 €
 * remise immédiate             -1,20 €
 * Nombre de lignes d'articles 1
 * A PAYER                       4,79 €
 * </pre>
 * A discount belongs to the article above it, and the lines must add up to "A PAYER".
 */
public final class AldiReceipt implements ReceiptLayout {

    private static final Pattern SIGNATURE = Pattern.compile("\\blignes d\\W{0,2}articles\\b");
    private static final Pattern DECLARED_LINES = Pattern.compile("\\blignes d\\W{0,2}articles\\D{0,3}(\\d{1,3})\\b");
    private static final Pattern TO_PAY = Pattern.compile("\\ba payer\\D{0,8}(\\d{1,4}[.,]\\d{2})");
    // OCR may lose the last decimal here ("5,9 €1"); the "1 x 5,99" line below then gives the price.
    private static final Pattern ITEM = Pattern.compile(
            "^(.*\\p{L}.*?)\\s+(\\d{1,4}[.,]\\d{1,2})\\s*€?\\s*[\\d\\]Il|]?\\W*$");
    private static final Pattern DISCOUNT = Pattern.compile("\\bremise\\b");
    private static final Pattern DISCOUNT_AMOUNT = Pattern.compile("-\\s*(\\d{1,3}[.,]\\d{2})");
    // "180G" at the end of a name is often read as "1806": pack weights are round tens of grams.
    private static final Pattern GRAMS_READ_AS_SIX = Pattern.compile("(?<=\\s)([1-9]\\d?0)6$");
    private static final Pattern LEADING_NOISE = Pattern.compile("^[^\\p{L}\\p{N}]+\\d?\\s+");

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return SIGNATURE.matcher(ReceiptText.norm(text)).find();
    }

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        String[] lines = text.replace('\r', '\n').split("\n");
        List<ReceiptItem> items = new ArrayList<>();
        // Discount lines whose amount could not be read, by the article they belong to.
        List<ReceiptItem> unreadDiscounts = new ArrayList<>();
        int header = 0;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            String n = ReceiptText.norm(line);
            if (SIGNATURE.matcher(n).find() || TO_PAY.matcher(n).find()) break;

            if (DISCOUNT.matcher(n).find()) {
                if (items.isEmpty()) continue;
                ReceiptItem previous = items.get(items.size() - 1);
                Matcher amount = DISCOUNT_AMOUNT.matcher(line);
                if (amount.find()) {
                    previous.discount = previous.discount.add(ReceiptText.number(amount.group(1)));
                } else {
                    unreadDiscounts.add(previous);
                }
                continue;
            }
            Matcher q = QuantityDetail.PATTERN.matcher(line);
            if (q.find() && !items.isEmpty() && ReceiptText.letterCount(line.substring(0, q.start())) < 3) {
                QuantityDetail.apply(items, q, null);
                continue;
            }
            Matcher m = ITEM.matcher(line);
            if (!m.matches()) continue;
            String name = LEADING_NOISE.matcher(m.group(1)).replaceFirst("");
            ReceiptItem item = ReceiptItem.of(GRAMS_READ_AS_SIX.matcher(name).replaceFirst("$1G"),
                    BigDecimal.ONE, Units.UNITS, ReceiptText.number(m.group(2)));
            if (item != null) {
                if (items.isEmpty()) header = i;
                items.add(item);
            }
        }

        String all = ReceiptText.norm(text);
        Matcher d = DECLARED_LINES.matcher(all);
        Integer declared = d.find() ? Integer.valueOf(d.group(1)) : null;
        Matcher p = TO_PAY.matcher(all);
        BigDecimal toPay = p.find() ? ReceiptText.number(p.group(1)) : null;

        List<String> warnings = new ArrayList<>();
        // One discount could not be read: it is what separates the lines from the amount paid.
        if (toPay != null && unreadDiscounts.size() == 1) {
            BigDecimal missing = ReceiptItem.sum(items).subtract(toPay);
            if (missing.signum() > 0) {
                ReceiptItem item = unreadDiscounts.get(0);
                item.discount = item.discount.add(missing);
                unreadDiscounts.clear();
                warnings.add("A discount could not be read and was worked out from the amount paid.");
            }
        }

        String shop = ReceiptText.shopName(Arrays.copyOf(lines, header), knownSupermarkets);
        if (shop == null) {
            shop = "Aldi";      // the logo is rarely readable, but only Aldi counts "lignes d'articles"
        }
        boolean complete = false;
        if (items.isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        } else {
            boolean countOk = declared != null && declared == items.size();
            boolean totalOk = toPay != null && ReceiptItem.sum(items).compareTo(toPay) == 0;
            complete = countOk && totalOk;
            if (declared != null && !countOk) {
                warnings.add("The receipt says it has " + declared + " lines but " + items.size()
                        + " were read. Please compare with the receipt.");
            }
            if (toPay == null) {
                warnings.add("The amount paid could not be read, so the prices are not checked.");
            } else if (!totalOk) {
                warnings.add("The lines add up to " + ReceiptText.euros(ReceiptItem.sum(items)) + " but the receipt says "
                        + ReceiptText.euros(toPay) + ". Please check the prices and discounts.");
            }
        }
        return new Result(shop, items.stream().map(ReceiptItem::toLine).toList(),
                warnings, complete);
    }

}
