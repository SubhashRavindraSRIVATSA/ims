package com.subhash.ims.service.receipt.shop;

import java.util.Arrays;
import java.util.List;

/**
 * Lidl: "name  unit price  quantity  total" columns, weight lines and "Réduction Lidl Plus" discounts, all of
 * which the common line-by-line reading covers.
 */
public final class LidlReceipt extends LineByLineReceipt {

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return "Lidl".equalsIgnoreCase(ReceiptText.shopName(ReceiptText.lines(text), knownSupermarkets))
                || hasLidlPlus(text);
    }

    @Override
    String fallbackShop(String text, List<String> knownSupermarkets) {
        return hasLidlPlus(text) ? ReceiptText.knownShop("Lidl", knownSupermarkets) : null;
    }

    private static boolean hasLidlPlus(String text) {
        return Arrays.stream(ReceiptText.lines(text)).anyMatch(l -> ReceiptText.norm(l).contains("lidl plus"));
    }
}
