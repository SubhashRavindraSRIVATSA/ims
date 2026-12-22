package com.subhash.ims.service;

import com.subhash.ims.dto.DashboardStats;
import com.subhash.ims.dto.DashboardStats.CategorySummary;
import com.subhash.ims.dto.DashboardStats.LowStockItem;
import com.subhash.ims.repository.CategoryRepository;
import com.subhash.ims.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Builds the dashboard from a handful of aggregate queries (no full-table loads). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    /** The low-stock threshold is compared against each product's quantity in its own unit. */
    public DashboardStats getStats(int threshold) {
        List<CategorySummary> categories = productRepository.categoryTotals().stream()
                .map(r -> new CategorySummary((Long) r[0], (String) r[1], (String) r[2],
                        ((Number) r[3]).longValue(), toBigDecimal(r[4])))
                .toList();

        List<LowStockItem> low = productRepository.findLowStock(BigDecimal.valueOf(threshold)).stream()
                .map(p -> new LowStockItem(p.getId(), p.getName(), p.getIcon(),
                        p.getCategory().getName(), p.getCategory().getIcon(), p.getQuantity(), p.getUnit()))
                .toList();

        return new DashboardStats(
                productRepository.count(),
                categoryRepository.count(),
                toBigDecimal(productRepository.totalStockValue()),
                threshold,
                low.size(),
                productRepository.countOutOfStock(),
                categories,
                low);
    }

    private static BigDecimal toBigDecimal(Object value) {
        return value instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(value));
    }
}
