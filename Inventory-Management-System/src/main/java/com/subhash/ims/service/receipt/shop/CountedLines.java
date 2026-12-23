package com.subhash.ims.service.receipt.shop;

import com.subhash.ims.service.receipt.ReceiptParser.Line;
import com.subhash.ims.service.receipt.ReceiptParser.Result;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** For receipts that may state "Nombre de lignes: 8": a reading with that many lines is complete. */
final class CountedLines {

    private CountedLines() {}

    private static final Pattern DECLARED = Pattern.compile("^nombre (?:de )?lignes\\s*:?\\s*(\\d+)");

    static Result result(String shop, List<Line> lines, String[] rawLines) {
        Integer declared = Arrays.stream(rawLines).map(l -> DECLARED.matcher(ReceiptText.norm(l)))
                .filter(Matcher::find).map(m -> Integer.valueOf(m.group(1))).findFirst().orElse(null);
        List<String> warnings = new ArrayList<>();
        if (lines.isEmpty()) {
            warnings.add("No product lines were recognised. Try a sharper, well-lit photo or the PDF version.");
        } else if (declared != null && declared != lines.size()) {
            warnings.add("The receipt says it has " + declared + " lines but " + lines.size()
                    + " were read. Please compare with the receipt.");
        }
        return new Result(shop, lines, warnings, declared != null && declared == lines.size());
    }
}
