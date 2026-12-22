package com.subhash.ims.service;

import com.subhash.ims.entity.Product;
import com.subhash.ims.entity.Units;
import com.subhash.ims.exception.ConflictException;
import com.subhash.ims.repository.ProductRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockServiceTest {

    private final ProductRepository repository = mock(ProductRepository.class);
    private final StockService stock = new StockService(repository);

    private static Product product(long id, String name, String quantity, Units unit) {
        return Product.builder().id(id).name(name).quantity(new BigDecimal(quantity)).unit(unit).build();
    }

    private static void assertNumber(String expected, BigDecimal actual) {
        assertEquals(0, actual.compareTo(new BigDecimal(expected)), "was " + actual);
    }

    @Test
    void findsTheSameNameWhateverTheCaseAccentsOrUnit() {
        Product kg = product(1, "Gros sel de l'île", "1", Units.KILOGRAMS);
        Product pcs = product(2, "Gros sel de l'île", "1", Units.UNITS);
        when(repository.findBySupermarketId(5L)).thenReturn(List.of(kg, pcs));

        assertSame(pcs, stock.findExisting("  GROS SEL  DE L'ILE ", 5L, Units.UNITS).orElseThrow());
        assertSame(kg, stock.findExisting("Gros sel de l'île", 5L, Units.GRAMS).orElseThrow());
        assertTrue(stock.findExisting("Riz basmati", 5L, Units.UNITS).isEmpty());
    }

    @Test
    void frenchAndEnglishNamesAreTheSameProduct() {
        assertEquals(ProductNames.key("Basmati Rice"), ProductNames.key("Riz basmati"));
        assertEquals(ProductNames.key("Olive Oil"), ProductNames.key("Huile d'olive"));
        assertEquals(ProductNames.key("Green Tea"), ProductNames.key("Thé vert"));
        assertEquals(ProductNames.key("Potatoes"), ProductNames.key("Pommes de terre"));
        assertNotEquals(ProductNames.key("Rice"), ProductNames.key("Riz basmati"));
        assertNotEquals(ProductNames.key("Black Pepper"), ProductNames.key("Poivre vert"));
    }

    @Test
    void topsUpAndConvertsUnits() {
        Product rice = product(1, "Rice", "1", Units.KILOGRAMS);
        stock.topUp(rice, new BigDecimal("500"), Units.GRAMS, new BigDecimal("0.002"));
        assertNumber("1.5", rice.getQuantity());
        assertNumber("2", rice.getPrice());
        assertEquals(Units.KILOGRAMS, rice.getUnit());

        Product salt = product(2, "Salt", "500", Units.GRAMS);
        stock.topUp(salt, BigDecimal.ONE, Units.KILOGRAMS, new BigDecimal("1.69"));
        assertNumber("1.5", salt.getQuantity());
        assertNumber("1.69", salt.getPrice());
        assertEquals(Units.KILOGRAMS, salt.getUnit());
    }

    @Test
    void refusesToAddPiecesToAWeight() {
        Product rice = product(1, "Rice", "1", Units.KILOGRAMS);
        assertThrows(ConflictException.class,
                () -> stock.topUp(rice, BigDecimal.ONE, Units.UNITS, BigDecimal.ONE));
        assertNumber("1", rice.getQuantity());
    }
}
