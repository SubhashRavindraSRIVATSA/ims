package com.subhash.ims.service.receipt;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.shop.ReceiptText;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The weight or volume of a pack, read from the product name ("Beurre 250g", "Eau 6x1,5L").
 * Amounts are given in kilograms or litres, so that the price per unit keeps its precision.
 */
public record PackSize(BigDecimal amount, Units unit) {

    private static final Pattern SIZE = Pattern.compile(
            "(?<![\\p{L}\\d.,])(?:(\\d{1,2})\\s*[x*]\\s*)?(\\d{1,4}(?:[.,]\\d{1,3})?)\\s*(kg|gr?|cl|ml|litres?|l)(?![\\p{L}\\d])",
            Pattern.CASE_INSENSITIVE);
    // OCR often drops the last letter of "750ml"; only usual bottle sizes, as "m" can also mean metres.
    private static final Pattern CUT_ML = Pattern.compile("(?<![\\p{L}\\d])(250|330|500|750)m(?![\\p{L}\\d])");
    // "RIZ LONG ... KG": sold by the one-kilo pack.
    private static final Pattern BARE_KG = Pattern.compile("(?<![\\p{L}\\d])kg(?![\\p{L}\\d])", Pattern.CASE_INSENSITIVE);
    // For these, the litres printed are what they can hold, not what you bought.
    private static final Pattern CONTAINER = Pattern.compile(
            "\\b(?:sacs?|poubelles?|seau|bac|casserole|saladier|valise|cartable)\\b");

    public static Optional<PackSize> of(String name) {
        if (CONTAINER.matcher(ReceiptText.norm(name)).find()) return Optional.empty();
        MatchResult size = SIZE.matcher(name).results().reduce((first, last) -> last).orElse(null);
        if (size == null) {
            var cut = CUT_ML.matcher(name);
            if (cut.find()) return of(new BigDecimal(cut.group(1)).movePointLeft(3), Units.LITRES);
            return BARE_KG.matcher(name).find() ? of(BigDecimal.ONE, Units.KILOGRAMS) : Optional.empty();
        }
        BigDecimal value = new BigDecimal(size.group(2).replace(',', '.'));
        String symbol = size.group(3).toLowerCase();
        // "5G" on a charger is not five grams.
        if (symbol.startsWith("g") && value.compareTo(BigDecimal.TEN) < 0) return Optional.empty();
        if (size.group(1) != null) value = value.multiply(new BigDecimal(size.group(1)));
        return switch (symbol) {
            case "kg" -> of(value, Units.KILOGRAMS);
            case "g", "gr" -> of(value.movePointLeft(3), Units.KILOGRAMS);
            case "cl" -> of(value.movePointLeft(2), Units.LITRES);
            case "ml" -> of(value.movePointLeft(3), Units.LITRES);
            default -> of(value, Units.LITRES);
        };
    }

    private static Optional<PackSize> of(BigDecimal amount, Units unit) {
        return amount.signum() > 0 ? Optional.of(new PackSize(amount, unit)) : Optional.empty();
    }

    /**
     * A line counted in packs, restated in kilograms or litres: 2 packs of 250 g at 2,75 become
     * 0,5 kg at 11,00 per kg. The pack and its price are kept in the description.
     */
    public ReceiptParser.Line apply(ReceiptParser.Line line) {
        String note = "Pack of " + plain(amount) + " " + unit.getSymbol() + " at " + plain(line.unitPrice()) + " €";
        return new ReceiptParser.Line(
                line.name(),
                line.quantity().multiply(amount),
                unit,
                line.unitPrice().divide(amount, 3, RoundingMode.HALF_UP),
                line.description() == null ? note : line.description() + ". " + note);
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
