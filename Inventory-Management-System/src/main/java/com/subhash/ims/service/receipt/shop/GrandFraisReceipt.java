package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Line;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Grand Frais: weighed goods have a "Tare" line, and names end in origin or packaging words. */
public final class GrandFraisReceipt extends LineByLineReceipt {

    private static final String NAME = "Grand Frais";

    // Grand Frais weighs with the packaging, then takes it off: "Tare 0.005 kg x 1.99 €/kg -0.01€"
    private static final Pattern TARE = Pattern.compile("^tare\\s+(\\d+[.,]\\d+)\\s*kg\\b");
    // Origin or packaging words, often cut off: "Poivron Vert Espagne V"
    private static final Pattern ORIGIN_OR_PACKING = Pattern.compile(
            "\\s+(?:import|impo|imp|espagne|esp|france|maroc|italie|colis|coli)\\b.*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DANGLING_WORD = Pattern.compile("\\s+(?:de|d['’])$", Pattern.CASE_INSENSITIVE);

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        String[] lines = ReceiptText.lines(text);
        return NAME.equalsIgnoreCase(ReceiptText.shopName(lines, knownSupermarkets))
                // the header may be unreadable, but the tare lines give it away
                || Arrays.stream(lines).anyMatch(l -> TARE.matcher(ReceiptText.norm(l)).find());
    }

    /** The weight is what was paid for, so the packaging comes off the quantity and the price per kg stays. */
    @Override
    boolean handleShopLine(List<ReceiptItem> items, String normalisedLine) {
        Matcher m = TARE.matcher(normalisedLine);
        if (!m.find()) return false;
        BigDecimal tare = ReceiptText.number(m.group(1));
        if (!items.isEmpty() && tare != null) {
            ReceiptItem item = items.get(items.size() - 1);
            if (item.unit == Units.KILOGRAMS && item.quantity.compareTo(tare) > 0) {
                item.quantity = item.quantity.subtract(tare);
            }
        }
        return true;
    }

    /** Drops origin and packaging words from the name; the receipt's wording is kept in the description. */
    @Override
    Line finish(Line line, String shop) {
        if (!NAME.equalsIgnoreCase(shop)) return line;
        String name = DANGLING_WORD.matcher(ORIGIN_OR_PACKING.matcher(line.name()).replaceFirst("")).replaceFirst("");
        if (name.equals(line.name()) || ReceiptText.letterCount(name) < 3) return line;
        String note = "On receipt: " + line.name();
        return new Line(name, line.quantity(), line.unit(), line.unitPrice(),
                line.description() == null ? note : note + ". " + line.description());
    }
}
