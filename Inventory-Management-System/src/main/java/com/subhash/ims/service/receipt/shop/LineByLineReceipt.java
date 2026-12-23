package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Line;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The common French layout: one product per line, ending in its price, possibly followed by weight, quantity or
 * discount lines. Lidl, Grand Frais and unrecognised shops build on it.
 */
abstract class LineByLineReceipt implements ReceiptLayout {

    // VAT code after a price: "B", or "A T" (Lidl; OCR often reads it as "AT")
    private static final String TAX_CODE = "(?:[A-D]\\s*T|[A-Za-z0-9])?";
    // "LAIT DEMI ECREME 1L   1,15 B" -> name + total price (+ optional currency / VAT code)
    private static final Pattern PRICE_LINE = Pattern.compile(
            "^(.*?)\\s+(-?\\d{1,4}[.,]\\d{2})\\s*(?:€|EUR|eur)?\\s*" + TAX_CODE + "\\s*$");
    // Columns "name  unit price  quantity  total": "Avocat 0,99 2 1,98 A T" (a quantity of 1 is often misread as l, I or |)
    private static final Pattern COLUMN_LINE = Pattern.compile(
            "^(.+?)\\s+(\\d{1,4}[.,]\\d{2})\\s+(?:[xX*]\\s*)?(\\d{1,3}|[lI|])\\s+(\\d{1,4}[.,]\\d{2})\\s*(?:€|EUR)?\\s*"
                    + TAX_CODE + "\\s*$");
    private static final Pattern LEADING_QTY = Pattern.compile("^(\\d{1,2})\\s*[xX*]\\s+(.*)$");
    private static final Pattern END_OF_ITEMS = Pattern.compile("^(?:\\d+\\s+)?(total|net a payer|a payer|montant|nombre (de )?lignes)\\b.*");
    private static final Pattern SKIP = Pattern.compile(
            "\\b(sous total|tva|t\\.v\\.a|carte|cb|visa|mastercard|espece|especes|rendu|monnaie|merci|ticket|siret|tel|www|"
                    + "caisse|caissier|hotesse|facture|cagnotte|fidelite|points?|articles?|bancaire|euro)\\b"
                    + "|\\d{2}[/.]\\d{2}[/.]\\d{2,4}|\\d{1,2}[:h]\\d{2}");

    /** A line only this shop prints; true when it has been dealt with. */
    boolean handleShopLine(List<ReceiptItem> items, String normalisedLine) {
        return false;
    }

    /** The shop when its name is not at the top of the receipt. */
    String fallbackShop(String text, List<String> knownSupermarkets) {
        return null;
    }

    /** A last change to each product once all its lines have been read. */
    Line finish(Line line, String shop) {
        return line;
    }

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        String[] rawLines = ReceiptText.lines(text);
        String found = ReceiptText.shopName(rawLines, knownSupermarkets);
        String shop = found != null ? found : fallbackShop(text, knownSupermarkets);
        List<Line> lines = readItems(rawLines).stream().map(ReceiptItem::toLine).map(l -> finish(l, shop)).toList();
        return CountedLines.result(shop, lines, rawLines);
    }

    private List<ReceiptItem> readItems(String[] rawLines) {
        List<ReceiptItem> items = new ArrayList<>();
        String pendingName = null;   // a name line without a price, e.g. "BANANES" above its weight line
        for (String raw : rawLines) {
            String line = raw.strip().replaceAll("\\s{2,}", "  ");
            if (line.isEmpty()) continue;
            String n = ReceiptText.norm(line);

            if (END_OF_ITEMS.matcher(n).matches() && !items.isEmpty()) break;
            if (handleShopLine(items, n)) continue;

            // Quantity / weight details belonging to the previous product ("0,710 kg x 2,72 EUR/kg").
            Matcher q = QuantityDetail.PATTERN.matcher(line);
            if (q.find() && (pendingName != null || !items.isEmpty())
                    && ReceiptText.letterCount(line.substring(0, q.start()) + " " + line.substring(q.end())) < 3) {
                QuantityDetail.apply(items, q, pendingName);
                pendingName = null;
                continue;
            }

            ReceiptItem column = columnItem(line);
            if (column != null) {
                items.add(column);
                pendingName = null;
                continue;
            }

            Matcher m = PRICE_LINE.matcher(line);
            if (!m.matches()) {
                String cand = ReceiptText.clean(line);
                pendingName = ReceiptText.letterCount(cand) >= 3 && !SKIP.matcher(n).find() ? cand : null;
                continue;
            }
            pendingName = null;
            BigDecimal total = ReceiptText.number(m.group(2));
            if (total == null) continue;

            // Discount lines ("Réduction Lidl Plus -0,66") reduce the previous product.
            if (total.signum() < 0) {
                if (!items.isEmpty()) {
                    ReceiptItem previous = items.get(items.size() - 1);
                    previous.discount = previous.discount.add(total.negate());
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
            ReceiptItem item = ReceiptItem.of(name, qty, Units.UNITS, total.divide(qty, 3, RoundingMode.HALF_UP));
            if (item != null) items.add(item);
        }
        return items;
    }

    /** Reads a "name, unit price, quantity, total" line, only when the three numbers agree with each other. */
    private static ReceiptItem columnItem(String line) {
        Matcher m = COLUMN_LINE.matcher(line);
        if (!m.matches()) return null;
        BigDecimal price = ReceiptText.number(m.group(2));
        BigDecimal total = ReceiptText.number(m.group(4));
        if (price == null || total == null || price.signum() == 0) return null;
        BigDecimal qty = m.group(3).matches("\\d+")
                ? new BigDecimal(m.group(3))
                : total.divide(price, 0, RoundingMode.HALF_UP);
        boolean consistent = qty.signum() > 0
                && price.multiply(qty).subtract(total).abs().compareTo(new BigDecimal("0.02")) <= 0;
        return consistent ? ReceiptItem.of(m.group(1), qty, Units.UNITS, price) : null;
    }
}
