package com.subhash.ims.service;

import com.subhash.ims.entity.Product;
import com.subhash.ims.entity.Units;
import com.subhash.ims.exception.ConflictException;
import com.subhash.ims.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Optional;

/**
 * The single rule for "is this product already in stock?", used by the product form and the receipt import:
 * same name at the same supermarket. Names are compared by {@link ProductNames}: case, accents, word order
 * and French/English do not matter.
 */
@Component
@RequiredArgsConstructor
public class StockService {

    private final ProductRepository productRepository;

    /** The product to top up, preferring one already in {@code unit}, then one with a convertible unit. */
    public Optional<Product> findExisting(String name, Long supermarketId, Units unit) {
        String wanted = ProductNames.key(name);
        return productRepository.findBySupermarketId(supermarketId).stream()
                .filter(p -> ProductNames.key(p.getName()).equals(wanted))
                .min(Comparator.<Product>comparingInt(p -> p.getUnit() == unit ? 0 : compatible(p.getUnit(), unit) ? 1 : 2)
                        .thenComparing(Product::getId));
    }

    /**
     * Adds a purchase to an existing product and takes over the latest price. Grams/kilograms and
     * millilitres/litres are converted; the result is kept in the larger unit so no precision is lost.
     */
    public void topUp(Product product, BigDecimal quantity, Units unit, BigDecimal unitPrice) {
        Units stockUnit = product.getUnit();
        if (!compatible(stockUnit, unit)) {
            throw new ConflictException("'" + product.getName() + "' is already stocked in " + stockUnit.getLabel()
                    + " at this supermarket. Enter it in " + stockUnit.getLabel() + " so it can be topped up.");
        }
        Units result = size(stockUnit) >= size(unit) ? stockUnit : unit;
        product.setQuantity(convert(product.getQuantity(), stockUnit, result).add(convert(quantity, unit, result)));
        // A price is "per unit", so it converts the opposite way to a quantity.
        product.setPrice(convert(unitPrice, result, unit));
        product.setUnit(result);
    }

    public static boolean compatible(Units a, Units b) {
        return a == b || dimension(a).equals(dimension(b));
    }

    private static BigDecimal convert(BigDecimal value, Units from, Units to) {
        return value.movePointRight(size(from) - size(to));
    }

    private static String dimension(Units u) {
        return switch (u) {
            case GRAMS, KILOGRAMS -> "mass";
            case LITRES, MILLILITRES -> "volume";
            case UNITS -> "count";
        };
    }

    /** Power of ten relative to the small unit of the same dimension. */
    private static int size(Units u) {
        return u == Units.KILOGRAMS || u == Units.LITRES ? 3 : 0;
    }
}
