package com.subhash.ims.service.receipt;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.shop.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;

/**
 * Turns the plain text of a receipt into product lines, using the {@link ReceiptLayout} of its supermarket.
 * It is a best effort: OCR text is noisy, so the UI always lets the user review the result.
 */
@Component
public class ReceiptParser {

    /**
     * One purchased product as read from the receipt. {@code unitPrice} is what was actually paid per unit
     * (after discounts); {@code description} keeps the shelf price, discount and article reference, or is null.
     */
    public record Line(String name, BigDecimal quantity, Units unit, BigDecimal unitPrice, String description) {}

    /** {@code complete}: the reading agrees with what the receipt states about itself (lines, articles, total). */
    public record Result(String supermarket, List<Line> lines, List<String> warnings, boolean complete) {}

    /** Tried in this order: layouts with a distinctive mark first, the catch-all last. */
    private final List<ReceiptLayout> layouts = List.of(
            new LeclercReceipt(),
            new AldiReceipt(),
            new StokomaniReceipt(),
            new IkeaReceipt(),
            new ActionReceipt(),
            new GrandFraisReceipt(),
            new LidlReceipt(),
            new OtherShopReceipt());

    public Result parse(String text, List<String> knownSupermarkets) {
        return layoutFor(knownSupermarkets, text).parse(text, knownSupermarkets);
    }

    /**
     * Reads the receipt again from a second source (an enhanced OCR pass) when the first reading is incomplete,
     * and lets the layout make the best of the two.
     */
    public Result parseBest(Supplier<String> first, Supplier<String> second, List<String> knownSupermarkets) {
        String firstText = first.get();
        Result result = parse(firstText, knownSupermarkets);
        if (result.complete()) return result;
        String secondText = second.get();
        return layoutFor(knownSupermarkets, firstText, secondText).combine(firstText, secondText, knownSupermarkets);
    }

    /** The first layout, in list order, that recognises any of the texts. */
    private ReceiptLayout layoutFor(List<String> knownSupermarkets, String... texts) {
        for (ReceiptLayout layout : layouts) {
            for (String text : texts) {
                if (layout.matches(text, knownSupermarkets)) return layout;
            }
        }
        throw new IllegalStateException("The catch-all layout must be last");
    }
}
