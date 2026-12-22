package com.subhash.ims.repository;

import com.subhash.ims.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Loads products together with their category in ONE query (avoids N+1 selects). */
    @Override
    @EntityGraph(attributePaths = {"category", "category.parent", "supermarket"})
    List<Product> findAll();

    List<Product> findBySupermarketId(Long supermarketId);

    @Query("SELECT p FROM Product p JOIN FETCH p.category JOIN FETCH p.supermarket WHERE p.category.id = :categoryId")
    List<Product> findProductsByCategoryId(@Param("categoryId") Long categoryId);

    @Query("SELECT COUNT(p) FROM Product p WHERE p.category.id = :categoryId")
    long countByCategoryId(@Param("categoryId") Long categoryId);

    // ---- Dashboard aggregates, computed by the database instead of in Java ----

    @Query("SELECT COALESCE(SUM(p.price * p.quantity), 0) FROM Product p")
    BigDecimal totalStockValue();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.quantity = 0")
    long countOutOfStock();

    /** Columns: id, name, icon, productCount, stockValue (categories without products included). */
    @Query("""
            SELECT c.id, c.name, c.icon, COUNT(p), COALESCE(SUM(p.price * p.quantity), 0)
            FROM Category c LEFT JOIN Product p ON p.category = c
            GROUP BY c.id, c.name, c.icon
            ORDER BY COALESCE(SUM(p.price * p.quantity), 0) DESC, c.name
            """)
    List<Object[]> categoryTotals();

    @Query("SELECT p FROM Product p JOIN FETCH p.category WHERE p.quantity <= :limit ORDER BY p.quantity ASC, p.name")
    List<Product> findLowStock(@Param("limit") BigDecimal limit);
}
