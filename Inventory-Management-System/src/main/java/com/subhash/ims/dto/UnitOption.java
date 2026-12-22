package com.subhash.ims.dto;

import com.subhash.ims.entity.Units;

/** One entry of the unit drop-down: code is what gets stored/sent, label is what users see. */
public record UnitOption(String code, String label, String symbol) {
    public static UnitOption of(Units u) {
        return new UnitOption(u.name(), u.getLabel(), u.getSymbol());
    }
}
