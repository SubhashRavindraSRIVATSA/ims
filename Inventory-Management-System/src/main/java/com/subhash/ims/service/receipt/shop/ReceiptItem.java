package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Line;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A product while its weight and discount lines are still being collected. */
final class ReceiptItem {

    // A long article number printed after the name: "Short H Vert 0493428"
    private static final Pattern TRAILING_REF = Pattern.compile("\\s+(\\d{6,})$");

    final String name;
    final String reference;
    BigDecimal quantity;
    Units unit;
    BigDecimal shelfPrice;
    BigDecimal discount = BigDecimal.ZERO;

    ReceiptItem(String name, String reference, BigDecimal quantity, Units unit, BigDecimal shelfPrice) {
        this.name = name;
        this.reference = reference;
        this.quantity = quantity;
        this.unit = unit;
        this.shelfPrice = shelfPrice;
    }

    /** Cleans the name and splits off the article number; null when what is left is not a product name. */
    static ReceiptItem of(String rawName, BigDecimal quantity, Units unit, BigDecimal shelfPrice) {
        String name = ReceiptText.clean(rawName);
        String reference = null;
        Matcher ref = TRAILING_REF.matcher(name);
        if (ref.find()) {
            reference = ref.group(1);
            name = name.substring(0, ref.start());
        }
        return ReceiptText.letterCount(name) < 3 ? null : new ReceiptItem(name, reference, quantity, unit, shelfPrice);
    }

    Line toLine() {
        BigDecimal paid = shelfPrice;
        List<String> notes = new ArrayList<>();
        if (discount.signum() > 0) {
            BigDecimal total = shelfPrice.multiply(quantity).subtract(discount).max(BigDecimal.ZERO);
            paid = total.divide(quantity, 3, RoundingMode.HALF_UP);
            notes.add("Shelf price " + ReceiptText.euros(shelfPrice) + (unit == Units.KILOGRAMS ? "/kg" : "")
                    + ", discount " + ReceiptText.euros(discount));
        }
        if (reference != null) notes.add("Ref. " + reference);
        return new Line(name, quantity, unit, paid, notes.isEmpty() ? null : String.join(". ", notes));
    }

    /** What these items cost after discounts, to compare with the total printed on the receipt. */
    static BigDecimal sum(List<ReceiptItem> items) {
        return items.stream()
                .map(i -> i.shelfPrice.multiply(i.quantity).setScale(2, RoundingMode.HALF_UP).subtract(i.discount))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
