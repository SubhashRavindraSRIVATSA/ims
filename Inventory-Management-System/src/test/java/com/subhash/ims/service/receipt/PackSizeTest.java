package com.subhash.ims.service.receipt;

import com.subhash.ims.entity.Units;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PackSizeTest {

    private static void assertSize(String name, String amount, Units unit) {
        PackSize size = PackSize.of(name).orElseThrow(() -> new AssertionError("No size in " + name));
        assertEquals(0, size.amount().compareTo(new BigDecimal(amount)), name + " gave " + size.amount());
        assertEquals(unit, size.unit(), name);
    }

    @Test
    void readsWeightsAndVolumes() {
        assertSize("Beurre Doux President 250g", "0.250", Units.KILOGRAMS);
        assertSize("Toasts Apero Camp Pasquier 100G", "0.100", Units.KILOGRAMS);
        assertSize("Riz Long Romul/carolux Kg 1er", "1", Units.KILOGRAMS);
        assertSize("Farine 1,5 kg", "1.5", Units.KILOGRAMS);
        assertSize("Lait demi écrémé 1L", "1", Units.LITRES);
        assertSize("Eau 6x1,5L", "9", Units.LITRES);
        assertSize("Bière 33cl", "0.33", Units.LITRES);
        assertSize("Javel épaisse 750ml", "0.75", Units.LITRES);
        assertSize("Javel épaisse 750m eucalyptus", "0.75", Units.LITRES);   // as OCR read it
    }

    @Test
    void ignoresNumbersThatAreNotAPackSize() {
        for (String name : new String[]{"Lenor adouc. 55lav.", "Suspension 18cm", "4 burgers briochés", "Short H Vert",
                "Chargeur 5G", "Aluminium 30m", "Sac poubelle 30L", "BV Farine Ble T65"}) {
            assertTrue(PackSize.of(name).isEmpty(), name);
        }
    }

    @Test
    void restatesALineWithoutChangingWhatWasPaid() {
        ReceiptParser.Line line = new ReceiptParser.Line("Beurre 250g", new BigDecimal("2"), Units.UNITS,
                new BigDecimal("2.75"), null);
        ReceiptParser.Line converted = PackSize.of(line.name()).orElseThrow().apply(line);
        assertEquals(0, converted.quantity().compareTo(new BigDecimal("0.5")));
        assertEquals(new BigDecimal("11.000"), converted.unitPrice());
        assertEquals("Pack of 0,25 kg at 2,75 €", converted.description());
    }
}
