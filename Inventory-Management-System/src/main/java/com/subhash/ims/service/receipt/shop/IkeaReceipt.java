package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.entity.Units;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reader for IKEA tickets, where each article number comes on its own line above the name and price:
 * <pre>
 * Art/EAN 50640331       21702
 * PICEA GLAUCA CONICA         4,99   2
 * TOTAL                       4,99
 * Total articles:      1
 * </pre>
 * Only the lines between the first article number and TOTAL are products.
 */
public final class IkeaReceipt implements ReceiptLayout {

    private static final Pattern ARTICLE_NUMBER = Pattern.compile("\\bart\\s*/\\s*ean\\s+(\\d{6,13})");
    // name, price, VAT code; a negative price (either side of the minus) is a discount
    private static final Pattern PRICE_LINE = Pattern.compile(
            "^(.*?)\\s*(-?)(\\d{1,4}[.,]\\d{2})(-?)\\s*(?:€|EUR)?(?:\\s+\\d)?$");
    private static final Pattern TOTAL = Pattern.compile("^total\\s+(\\d{1,5}[.,]\\d{2})\\b");
    private static final Pattern TOTAL_ARTICLES = Pattern.compile("^total articles\\s*:?\\s*(\\d+)");

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return ARTICLE_NUMBER.matcher(ReceiptText.norm(text)).find();
    }

    @Override
    public Result parse(String text, List<String> knownSupermarkets) {
        String[] rawLines = ReceiptText.lines(text);
        List<ReceiptItem> items = new ArrayList<>();
        String reference = null;     // the article number waiting for its name and price
        BigDecimal total = null;
        Integer articles = null;

        for (String raw : rawLines) {
            String line = raw.strip().replaceAll("\\s+", " ");
            String n = ReceiptText.norm(line);

            Matcher count = TOTAL_ARTICLES.matcher(n);
            if (count.find()) {
                articles = Integer.valueOf(count.group(1));
                break;                                  // payment details and legal text follow
            }
            Matcher sum = TOTAL.matcher(n);
            if (sum.find()) {
                total = ReceiptText.number(sum.group(1));
                reference = null;
                continue;
            }
            if (total != null) continue;

            Matcher number = ARTICLE_NUMBER.matcher(n);
            if (number.find()) {
                reference = number.group(1);
                continue;
            }
            if (reference == null && items.isEmpty()) continue;          // still in the shop's header

            Matcher quantity = QuantityDetail.PATTERN.matcher(line);
            if (quantity.find() && !items.isEmpty()
                    && ReceiptText.letterCount(line.substring(0, quantity.start())) < 3) {
                QuantityDetail.apply(items, quantity, null);
                continue;
            }
            Matcher price = PRICE_LINE.matcher(line);
            if (!price.matches()) continue;
            BigDecimal amount = ReceiptText.number(price.group(3));
            if (!price.group(2).isEmpty() || !price.group(4).isEmpty()) {
                if (!items.isEmpty()) {
                    ReceiptItem previous = items.get(items.size() - 1);
                    previous.discount = previous.discount.add(amount);
                }
                continue;
            }
            String name = ReceiptText.clean(price.group(1));
            if (ReceiptText.letterCount(name) >= 3) {
                items.add(new ReceiptItem(name, reference, BigDecimal.ONE, Units.UNITS, amount));
                reference = null;
            }
        }
        return result(ReceiptText.shopName(rawLines, knownSupermarkets), items, total, articles, knownSupermarkets);
    }

    private static Result result(String shop, List<ReceiptItem> items, BigDecimal total, Integer articles,
                                 List<String> knownSupermarkets) {
        int read = items.stream().mapToInt(i -> i.unit == Units.UNITS ? i.quantity.intValue() : 1).sum();
        BigDecimal sum = ReceiptItem.sum(items);
        boolean countOk = articles != null && articles == read;
        boolean totalOk = total != null && sum.compareTo(total) == 0;

        List<String> warnings = new ArrayList<>();
        if (items.isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        } else {
            if (articles != null && !countOk) {
                warnings.add("The receipt says it has " + articles + " articles but " + read
                        + " were read. Please compare with the receipt.");
            }
            if (total == null) {
                warnings.add("The receipt total could not be read, so the prices are not checked.");
            } else if (!totalOk) {
                warnings.add("The lines add up to " + ReceiptText.euros(sum) + " but the receipt says "
                        + ReceiptText.euros(total) + ". Please check the prices.");
            }
        }
        return new Result(shop != null ? shop : ReceiptText.knownShop("IKEA", knownSupermarkets),
                items.stream().map(ReceiptItem::toLine).toList(), warnings, countOk && totalOk);
    }
}
