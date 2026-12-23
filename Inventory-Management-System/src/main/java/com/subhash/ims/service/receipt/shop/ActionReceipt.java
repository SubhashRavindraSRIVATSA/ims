package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Line;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Action prints the numbers on one line, "3006035  1,57  1  1  1,57" (code, price, quantity, VAT, total),
 * and the name on the following line(s). Quantity and VAT are often garbled, so they are not captured.
 */
public final class ActionReceipt implements ReceiptLayout {

    private static final Pattern CODE_ROW = Pattern.compile(
            "^\\D{0,4}(\\d{6,9})\\s+(\\d{1,4}[.,]\\d{2})\\s+(?:\\S{1,3}\\s+){0,3}(\\d{1,4}[.,]\\d{2})\\d?\\W*$");
    private static final Pattern END_OF_ITEMS = Pattern.compile("^(?:\\d+\\s+)?(total|net a payer|a payer|montant|nombre (de )?lignes)\\b.*");

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return Arrays.stream(ReceiptText.lines(text)).anyMatch(l -> CODE_ROW.matcher(l.strip()).matches());
    }

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        String[] rawLines = ReceiptText.lines(text);
        String shop = ReceiptText.shopName(rawLines, knownSupermarkets);
        if (shop == null) {
            shop = ReceiptText.knownShop("Action", knownSupermarkets);
        }
        List<Line> lines = readItems(rawLines).stream().map(ReceiptItem::toLine).toList();
        return CountedLines.result(shop, lines, rawLines);
    }

    /** Each numbers row starts an article; up to two lines below it form its name. */
    private static List<ReceiptItem> readItems(String[] rawLines) {
        List<ReceiptItem> items = new ArrayList<>();
        for (int i = 0; i < rawLines.length; i++) {
            Matcher row = CODE_ROW.matcher(rawLines[i].strip());
            if (!row.matches()) continue;
            BigDecimal price = ReceiptText.number(row.group(2));
            BigDecimal total = ReceiptText.number(row.group(3));
            if (price == null || total == null || price.signum() == 0) continue;
            BigDecimal qty = total.divide(price, 0, RoundingMode.HALF_UP).max(BigDecimal.ONE);

            StringBuilder name = new StringBuilder();
            int taken = 0;
            for (int j = i + 1; j < rawLines.length && taken < 2; j++) {
                String next = rawLines[j].strip();
                if (next.isEmpty()) continue;
                if (CODE_ROW.matcher(next).matches() || END_OF_ITEMS.matcher(ReceiptText.norm(next)).matches()) break;
                name.append(' ').append(next);
                taken++;
            }
            String text = ReceiptText.clean(name.toString().replaceAll("(?i)\\bdiv\\.\\s*var\\b\\.?", " "));
            if (ReceiptText.letterCount(text) < 3) continue;
            text = Character.toUpperCase(text.charAt(0)) + text.substring(1);
            items.add(new ReceiptItem(text, row.group(1), qty, Units.UNITS, price));
        }
        return items;
    }
}
