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

    /** First OCR pass of public/facture-format/21-11-2024-ELeclerc.jpeg: two prices are misread. */
    private static final String LECLERC = """
            PAIN SA AT 5
            Caisse 301 3001 21 dé enbre 2026 13:26
            Ticket 21/12/26 8 8LBM 02200
            €
            TTC TVA
            TOASTS APERO CAMP PASQUIER 100G 1,90 1
            RIZ LONG ROMUL/CAROLUX KG 1ER 1.09 1
            BV FARINE BLE BIOLOGIQUE T65 kK 0.99 1
            FARINE BLE SEMI COMPLETE BIO 1 1.49 1
            SPECIAL CANAPES RONDS NATURE 2 1.39 1
            GDESTRANCHES CERE&GRAINES SSA 5 1.85 1
            BEURRE DOUX PRESIDENT 250G 2.194
            MC NOEL 1.95 3
            Total 8 articles 13.01
            Bon immediat 0,45
            Reste à payer 12.56
            T restau CONECS 11.06
            CB 1.50
            """;

    /** Second (shadow-removed) pass of the same photo: noisy, but it has those two prices right. */
    private static final String LECLERC_ENHANCED = """
            =| Caisse 301-3001 21 décembre 2026 13:26 E =
            = Ticket 21/12/26 8 BLEM 02/00 =
            “3 We TVA ii:
            = 4g  TOASTS APERO CAMP PASQUIER 1006 1.501 à 77
            4 RIZ LONG ROMUL/CAROLUX KG 1ER 1.091 a:
            “Tq BV FARINE BLE BIOLOGIQUE T65 K 0991 go:
            —_ FARINE BLE SEMI COMPLETE BIO 1 1.491 Fis
            + SPECIAL CANAPES RONDS NATURE 2 1.391 >>
            —4 GDESTRANCHES CERE&GRAINES SSA5 1.851 FE =—
            S73 BEURRE DOUX PRESIDENT 2506 2.75 1 ae
            3 MC NOEL . 195 3 Ho—
            — = Total 8 articles 13.01 £ =:
            — Bon immedi at 0.45 =
            = Reste à payer 12.56 ET =
            """;

    @Test
    void readsALeclercTicketByCombiningBothPasses() {
        ReceiptParser.Result r = new ReceiptParser()
                .parseBest(() -> LECLERC, () -> LECLERC_ENHANCED, List.of("Leclerc", "Lidl"));
        assertEquals("Leclerc", r.supermarket());
        assertTrue(r.complete());
        assertEquals(List.of("1.50", "1.09", "0.99", "1.49", "1.39", "1.85", "2.75", "1.95"),
                r.lines().stream().map(l -> l.unitPrice().toPlainString()).toList());
        assertEquals("Bv Farine Ble Biologique T65", r.lines().get(2).name());
        assertEquals("Mc Noel", r.lines().get(7).name());
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("0,45")));
    }

    @Test
    void warnsWhenALeclercTicketDoesNotAddUp() {
        ReceiptParser.Result r = new ReceiptParser().parse(LECLERC, List.of("Leclerc"));
        assertFalse(r.complete());
        assertEquals(8, r.lines().size());
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("12,85") && w.contains("13,01")));
    }

    @Test
    void readsLeclercQuantitiesAndKeepsNamesWithSkipWords() {
        ReceiptParser.Result r = new ReceiptParser().parse("""
                E.LECLERC
                TTC TVA
                YAOURT NATURE
                2 X 0.80 1.60 1
                SUPPORT TEL VOITURE 1.57 3
                Total 3 articles 3.17
                """, List.of("Action", "Leclerc"));
        assertEquals("Leclerc", r.supermarket());
        assertTrue(r.complete(), r.warnings().toString());
        assertEquals(List.of("Yaourt Nature", "Support Tel Voiture"),
                r.lines().stream().map(ReceiptParser.Line::name).toList());
    }

    /** First OCR pass of public/facture-format/23-11-2024-Aldi.jpeg: the discount amount is unreadable. */
    private static final String ALDI = """
            soo BORDEAUX,
            - £ 211-233 Bd A. -
            Horaires"
            = RHAU VENTE #44
            MINI PAPILLOTES 1806 5,99 € ]
            1x 5,99€
            = remise immediate “Lage
            mee Nombre de lignes d'articles 1
            == A PAYER 4,79 €
            = TOTAL HT 4,54 €
            TOTAL TVA 0,25 €
            CB 4,79 €
            """;

    /** Second pass of the same photo: a decimal is lost on the item line, but the discount is there. */
    private static final String ALDI_ENHANCED = """
            = +x TICKET DE CAISSE RE =
            corr wk VENTE #44 a. =
            =3 MINI PAPILLOTES 1806 5,9 €1 ==
            = 1x 5,99 € —
            = remise immédiate . -1,20 € EL
            =. en lignes d articles 1 ur =
            =s APA "+ 4,79€ Pes
            """;

    @Test
    void readsAnAldiTicket() {
        for (String text : List.of(ALDI, ALDI_ENHANCED)) {
            ReceiptParser.Result r = new ReceiptParser().parse(text, List.of("Aldi", "Lidl"));
            assertEquals("Aldi", r.supermarket());
            assertEquals(1, r.lines().size());
            ReceiptParser.Line line = r.lines().get(0);
            assertEquals("Mini Papillotes 180g", line.name());
            assertEquals("4.790", line.unitPrice().toPlainString());          // after the discount
            assertEquals("Shelf price 5,99 €, discount 1,20 €", line.description());
        }
        assertTrue(new ReceiptParser().parse(ALDI, List.of("Aldi")).complete());
    }

    /** First OCR pass of public/facture-format/23-11-2024-Stockomani.jpeg: two prices are lost. */
    private static final String STOKOMANI = """
            STOKOMANI
            DES MARQUES, DES PRIX !
            | DESCRIPTION / EAN | PRIX EUR [GI
            À PLATEAU EN BOIS CE 8721 3050385933 3,99 7
            50% DE REMISE 2,00-
            GANT PRINTE 18X32C 3666989459771 PA PME
            MOULE À TARTE PERF 3666154883455 Jiagied
            TOTAL 9,97
            Carte Bancaire 9,97
            DA DES REDUCTIONS 2,00
            """;

    /** Second pass of the same photo: every price is there. */
    private static final String STOKOMANI_ENHANCED = """
            | STOKOMANI +
            | DESCRIPTION / EAN | PRIX EUR JG] f
            K PLATEAU EN BOIS CE 8721305038933 3,99 7 f
            50% DE REMISE 2,00- ;
            GANT PRINTE 18X420 3666989459771 3,99 7 |
            MOULE A TARTE PERF 3606154883455 3,99 7
            TOTAL 9,97 }
            """;

    @Test
    void readsAStokomaniTicketByCombiningBothPasses() {
        ReceiptParser.Result r = new ReceiptParser()
                .parseBest(() -> STOKOMANI, () -> STOKOMANI_ENHANCED, List.of("Stokomani", "Lidl"));
        assertEquals("Stokomani", r.supermarket());
        assertTrue(r.complete(), r.warnings().toString());
        assertEquals(List.of("Plateau En Bois Ce", "Gant Printe 18x32c", "Moule À Tarte Perf"),
                r.lines().stream().map(ReceiptParser.Line::name).toList());
        assertEquals(List.of("1.990", "3.99", "3.99"),
                r.lines().stream().map(l -> l.unitPrice().toPlainString()).toList());
        assertEquals("Kitchenware", new CategoryGuesser().guess("Moule À Tarte Perf").category());
    }

    @Test
    void namesTheStokomaniLinesItCouldNotPrice() {
        ReceiptParser.Result r = new ReceiptParser().parse(STOKOMANI, List.of("Stokomani"));
        assertFalse(r.complete());
        assertEquals(1, r.lines().size());
        assertTrue(r.warnings().get(0).contains("GANT PRINTE"));
    }

    /** The text of public/facture-format/23-11-2024-IKEA.pdf around its products. */
    private static final String IKEA = """
             IKEA BORDEAUX
             33049 Bordeaux Lac
             SIRET 35174572400044 - NAF 4759A
              Art/EAN 50640331       21702
              PICEA GLAUCA CONICA         4,99   2
                                    -------------
              TOTAL                       4,99
              Total articles:      1
              Carte Bancaire             4,99  EUR
             MONTANT
             4,99 EUR
             Total H.T.           4,54        0,45
             Nbre lignes     1    N° Vente:      93
            """;

    @Test
    void readsAnIkeaTicket() {
        ReceiptParser.Result r = new ReceiptParser().parse(IKEA, List.of("IKEA", "Lidl"));
        assertEquals("IKEA", r.supermarket());
        assertTrue(r.complete(), r.warnings().toString());
        assertEquals(1, r.lines().size());
        ReceiptParser.Line line = r.lines().get(0);
        assertEquals("Picea Glauca Conica", line.name());
        assertEquals("4.99", line.unitPrice().toPlainString());
        assertEquals("Ref. 50640331", line.description());
        assertEquals("Plants", new CategoryGuesser().guess(line.name()).category());
    }

    @Test
    void readsIkeaQuantitiesAndDiscounts() {
        ReceiptParser.Result r = new ReceiptParser().parse("""
                Art/EAN 50640331 21702
                PICEA GLAUCA CONICA 9,98 2
                2 x 4,99
                Art/EAN 10234567 11111
                VARDAGEN VERRE 3,00 1
                REMISE -1,00
                TOTAL 11,98
                Total articles: 3
                """, List.of("IKEA"));
        assertTrue(r.complete(), r.warnings().toString());
        assertEquals("4.99", r.lines().get(0).unitPrice().toPlainString());
        assertEquals("2.000", r.lines().get(1).unitPrice().toPlainString());
    }

    @Test
    void suggestsSubCategories() {
        CategoryGuesser guesser = new CategoryGuesser();
        assertEquals(new CategoryGuesser.Guess("Men's Clothing", "Clothing"), guesser.guess("Short H Vert"));
        assertEquals(new CategoryGuesser.Guess("Baking", "Grains & Pulses"), guesser.guess("Levure chimique"));
    }
}
