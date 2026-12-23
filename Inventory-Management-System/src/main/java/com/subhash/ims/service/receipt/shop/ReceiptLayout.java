package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.util.List;

/**
 * How one supermarket prints its receipts. To support a new one, implement this interface and add it to the list
 * in {@code ReceiptParser}.
 */
public interface ReceiptLayout {

    /** Whether this OCR or PDF text is a receipt of this layout. */
    boolean matches(String text, List<String> knownSupermarkets);

    Result parse(String text, List<String> knownSupermarkets);

    /**
     * Reads two OCR passes of the same photo, the second made because the first was incomplete.
     * By default the better of the two is kept; a layout with a printed total can do more.
     */
    default Result combine(String firstText, String secondText, List<String> knownSupermarkets) {
        Result first = parse(firstText, knownSupermarkets);
        Result second = parse(secondText, knownSupermarkets);
        return second.complete() || second.lines().size() > first.lines().size() ? second : first;
    }
}
