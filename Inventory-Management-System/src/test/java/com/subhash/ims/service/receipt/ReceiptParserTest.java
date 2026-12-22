package com.subhash.ims.service.receipt;

import com.subhash.ims.entity.Units;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptParserTest {

    /** The OCR output of public/facture-format/Lidl - Format.jpeg. */
    private static final String LIDL = """
            161 av du 11 Novembre
            FR-33290 BLANQUEFORT
            Ticket de vente
            Article P.U.EUR Qté EUR
            Tomate ronde grappe 1,93 AT
            0,710 kg x 2,72 EUR/kg
            Réduction Lidl Plus -0,66
            Avocat 0,99 2 1,98 AT
            Réduction Lidl Plus -0,60
            Liquide vaisselle 1,49 1 1,49 B
            Gros sel de l'île 1,69 1 1,69 A T
            Short H Vert 0493428 5,99 1 5,99 B
            Riz basmati 1,90 l 1,90 AT
            Levure chimique 0,26 1 0,26 AT
            4 burgers briochés 1,23 1 1,23 AT
            Nombre de lignes: 8
            """;

    /** The text of the Grand Frais PDF ticket in public/facture-format. */
    private static final String GRAND_FRAIS = """
            GRAND FRAIS BLANQUEFORT
            18 RUE JEAN DUVERT
            33290 BLANQUEFORT
            Prix
            ----------------------------------------
            Nr Carte: 0000000000
            BLANQUEFORTDIS
            HARICOT ROUGE GRAIN DE 3.99€
            FL BLANQUEFORT
            CHOU POINTU IMPORT PIE 1.99€
            POMME GALA 0.86€
            0.430 kg x 1.99 €/kg
            Tare 0.005 kg x 1.99 €/kg -0.01€
            GOMBO 2.52€
            0.360 kg x 6.99 €/kg
            Tare 0.005 kg x 6.99 €/kg -0.04€
            BANANE 1.19€
            0.600 kg x 1.99 €/kg
            CORIANDRE BOUQUET COLI 0.90€
            POIVRON VERT ESPAGNE V 1.12€
            0.225 kg x 4.99 €/kg
            16 TOTAL
            17.41€
            Total alimentaire 17.41 €
            CN Sodexo @ 16.40€
            Carte Bancaire 1.01€
            """;

    @Test
    void readsAGrandFraisTicket() {
        ReceiptParser.Result r = new ReceiptParser().parse(GRAND_FRAIS, List.of("Grand Frais", "Lidl"));
        assertEquals("Grand Frais", r.supermarket());
        assertEquals(List.of("Haricot Rouge Grain", "Chou Pointu", "Pomme Gala", "Gombo", "Banane",
                        "Coriandre Bouquet", "Poivron Vert"),
                r.lines().stream().map(ReceiptParser.Line::name).toList());

        ReceiptParser.Line gombo = r.lines().get(3);                  // 5 g of packaging taken off the weight
        assertEquals(0, gombo.quantity().compareTo(new java.math.BigDecimal("0.355")));
        assertEquals(0, gombo.unitPrice().compareTo(new java.math.BigDecimal("6.99")));
        assertEquals("On receipt: Poivron Vert Espagne V", r.lines().get(6).description());
    }

    private final ReceiptParser.Result result = new ReceiptParser().parse(LIDL, List.of("Lidl"));

    private void assertLine(int index, String name, String quantity, Units unit, String unitPrice) {
        ReceiptParser.Line line = result.lines().get(index);
        assertEquals(name, line.name());
        assertEquals(0, line.quantity().compareTo(new java.math.BigDecimal(quantity)), name + " quantity " + line.quantity());
        assertEquals(unit, line.unit());
        assertEquals(0, line.unitPrice().compareTo(new java.math.BigDecimal(unitPrice)), name + " price " + line.unitPrice());
    }

    @Test
    void readsEveryLineOfALidlTicket() {
        assertEquals("Lidl", result.supermarket());
        assertTrue(result.warnings().isEmpty());
        assertEquals(8, result.lines().size());
        assertLine(0, "Tomate ronde grappe", "0.710", Units.KILOGRAMS, "1.790");   // after the discount
        assertLine(1, "Avocat", "2", Units.UNITS, "0.690");
        assertLine(2, "Liquide vaisselle", "1", Units.UNITS, "1.49");
        assertLine(3, "Gros sel de l'île", "1", Units.UNITS, "1.69");
        assertLine(4, "Short H Vert", "1", Units.UNITS, "5.99");
        assertLine(5, "Riz basmati", "1", Units.UNITS, "1.90");
        assertLine(6, "Levure chimique", "1", Units.UNITS, "0.26");
        assertLine(7, "4 burgers briochés", "1", Units.UNITS, "1.23");
        assertEquals("Ref. 0493428", result.lines().get(4).description());
    }

    /** OCR of public/facture-format/Action - format.jpeg (enhanced pass). */
    private static final String ACTION = """
            TICKET-VENTE
            ARTICLES
            Article Prix TTC No TVA EUR
            unités
            3006035 1,57 1 il 1,57
            lab31 support tél. voiture
            universe]
            3220977 3,68 1 1 3,68
            lenor adouc. 55lav. brise
            estiv.
            25200065 0,79 | Î 0,793
            lodik javel épaisse 750ml
            eucalyptus
            | 3219344 0,99 1 1 0.99
            père noël suspension 18cm |
            div.var
            TOTAL TTC 7,03
            Carte 7,03
            NOMBRE LIGNES: 4
            NOMBRE D'ARTICLES: 4
            TOTAL 1,17 5,86 7,03
            """;

    @Test
    void readsAnActionTicket() {
        ReceiptParser.Result action = new ReceiptParser().parse(ACTION, List.of("Action", "Lidl"));
        CategoryGuesser guesser = new CategoryGuesser();

        assertEquals("Action", action.supermarket());
        assertTrue(action.complete());
        assertEquals(List.of("Car Accessories", "Household", "Household", "Christmas Decorations"),
                action.lines().stream().map(l -> guesser.guess(l.name()).category()).toList());
        assertEquals(List.of("1.57", "3.68", "0.79", "0.99"),
                action.lines().stream().map(l -> l.unitPrice().toPlainString()).toList());
        assertEquals("Lenor adouc. 55lav. brise estiv.", action.lines().get(1).name());
        assertEquals("Ref. 3006035", action.lines().get(0).description());
    }

    @Test
    void suggestsSubCategories() {
        CategoryGuesser guesser = new CategoryGuesser();
        assertEquals(new CategoryGuesser.Guess("Men's Clothing", "Clothing"), guesser.guess("Short H Vert"));
        assertEquals(new CategoryGuesser.Guess("Baking", "Grains & Pulses"), guesser.guess("Levure chimique"));
    }
}
