package com.subhash.ims.service;

import com.subhash.ims.entity.Product;

import java.util.List;

public interface ProductService {
    /** Adds the product, or tops up the one with the same name at that supermarket. */
    Saved createProduct(Product product);

    record Saved(Product product, boolean restocked) {}

    /** Deletes the products that still exist among these ids and returns how many there were. */
    int deleteProducts(List<Long> ids);
    List<Product> getAllProducts();
    Product getProductById(Long id);
    Product updateProduct(Long id, Product product);
    void deleteProduct(Long id);
    List<Product> getProductsByCategory(Long categoryId);
}
