package com.subhash.ims.service.receipt.shop;

import java.util.List;

/** Any shop without a layout of its own: the common line-by-line reading. Keep it last in the list. */
public final class OtherShopReceipt extends LineByLineReceipt {

    @Override
    public boolean matches(String text, List<String> knownSupermarkets) {
        return true;
    }
}
