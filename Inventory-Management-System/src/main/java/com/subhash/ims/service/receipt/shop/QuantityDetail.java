package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The "0,532 kg x 3,99 €/kg" or "3 x 1,15" line that several layouts print next to a product. */
final class QuantityDetail {

    private QuantityDetail() {}

    static final Pattern PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(kg|g)?\\s*[xX*]\\s*(\\d+[.,]\\d{2,3})\\s*(?:€|eur)?\\s*(?:/\\s*kg)?",
            Pattern.CASE_INSENSITIVE);

    /** Gives the quantity, unit and price of a match to the product it belongs to. */
    static void apply(List<ReceiptItem> items, Matcher detail, String pendingName) {
        BigDecimal amount = ReceiptText.number(detail.group(1));
        BigDecimal price = ReceiptText.number(detail.group(3));
        if (amount == null || price == null || amount.signum() == 0) return;
        Units unit = Units.UNITS;
        String symbol = detail.group(2) == null ? "" : detail.group(2).toLowerCase(Locale.ROOT);
        if (symbol.equals("kg")) {
            unit = Units.KILOGRAMS;
        } else if (symbol.equals("g")) {
            unit = Units.KILOGRAMS;
            amount = amount.movePointLeft(3);
        }
        // The name sits on its own line above ("BANANES"), otherwise the detail belongs to the previous product.
        if (pendingName != null) {
            ReceiptItem item = ReceiptItem.of(pendingName, amount, unit, price);
            if (item != null) items.add(item);
        } else {
            ReceiptItem previous = items.get(items.size() - 1);
            previous.quantity = amount;
            previous.unit = unit;
            previous.shelfPrice = price;
        }
    }
}
