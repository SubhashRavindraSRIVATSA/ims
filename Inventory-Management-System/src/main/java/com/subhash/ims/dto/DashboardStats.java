package com.subhash.ims.dto;

import com.subhash.ims.entity.Units;

import java.math.BigDecimal;
import java.util.List;

public record DashboardStats(
        long totalProducts,
        long totalCategories,
        BigDecimal inventoryValue,
        int lowStockThreshold,
        long lowStockCount,
        long outOfStockCount,
        List<CategorySummary> categories,
        List<LowStockItem> lowStockItems) {

    public record CategorySummary(Long id, String name, String icon, long productCount, BigDecimal value) {}

    public record LowStockItem(Long id, String name, String icon, String categoryName, String categoryIcon,
                              BigDecimal quantity, Units unit) {}
}
