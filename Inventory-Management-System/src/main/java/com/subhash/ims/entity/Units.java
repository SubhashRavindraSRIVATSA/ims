package com.subhash.ims.entity;

/**
 * Unit of measure a product is sold/stocked in.
 * Stored in the DB by name (e.g. KILOGRAMS) so reordering constants is safe.
 */
public enum Units {
    GRAMS("Grams", "g"),
    KILOGRAMS("KGs", "kg"),
    LITRES("Litres", "L"),
    MILLILITRES("Millilitres", "mL"),
    UNITS("Units", "pcs");

    private final String label;
    private final String symbol;

    Units(String label, String symbol) {
        this.label = label;
        this.symbol = symbol;
    }

    public String getLabel() {
        return label;
    }

    public String getSymbol() {
        return symbol;
    }
}
