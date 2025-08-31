package com.subhash.ims.service.impl;

import com.subhash.ims.entity.Category;
import com.subhash.ims.entity.Product;
import com.subhash.ims.exception.ResourceNotFoundException;
import com.subhash.ims.repository.CategoryRepository;
import com.subhash.ims.repository.SupermarketRepository;
import com.subhash.ims.entity.Supermarket;
import com.subhash.ims.repository.ProductRepository;
import com.subhash.ims.service.ProductService;
import com.subhash.ims.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final StockService stock;
    private final CategoryRepository categoryRepository;
    private final SupermarketRepository supermarketRepository;

    @Override
    public Saved createProduct(Product product) {
        product.setId(null);
        product.setCategory(resolveCategory(product.getCategory()));
        product.setSupermarket(resolveSupermarket(product.getSupermarket()));

        Product existing = stock.findExisting(product.getName(), product.getSupermarket().getId(), product.getUnit())
                .orElse(null);
        if (existing == null) {
            return new Saved(productRepository.save(product), false);
        }
        stock.topUp(existing, product.getQuantity(), product.getUnit(), product.getPrice());
        existing.setCategory(product.getCategory());
        if (existing.getDescription() == null || existing.getDescription().isBlank()) {
            existing.setDescription(product.getDescription());
        }
        if (existing.getIcon() == null) {
            existing.setIcon(product.getIcon());
        }
        return new Saved(productRepository.save(existing), true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    @Override
    public Product updateProduct(Long id, Product product) {
        Product existing = getProductById(id);
        existing.setName(product.getName());
        existing.setDescription(product.getDescription());
        existing.setPrice(product.getPrice());
        existing.setQuantity(product.getQuantity());
        existing.setUnit(product.getUnit());
        existing.setIcon(product.getIcon());
        existing.setCategory(resolveCategory(product.getCategory()));
        existing.setSupermarket(resolveSupermarket(product.getSupermarket()));
        return productRepository.save(existing);
    }

    @Override
    public int deleteProducts(List<Long> ids) {
        List<Product> found = productRepository.findAllById(ids);
        productRepository.deleteAll(found);
        return found.size();
    }

    @Override
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Product not found with id: " + id);
        }
        productRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> getProductsByCategory(Long categoryId) {
        return productRepository.findProductsByCategoryId(categoryId);
    }

    private Category resolveCategory(Category category) {
        if (category == null || category.getId() == null) {
            throw new ResourceNotFoundException("A valid category is required");
        }
        return categoryRepository.findById(category.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + category.getId()));
    }

    private Supermarket resolveSupermarket(Supermarket supermarket) {
        if (supermarket == null || supermarket.getId() == null) {
            throw new ResourceNotFoundException("A valid supermarket is required");
        }
        return supermarketRepository.findById(supermarket.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Supermarket not found with id: " + supermarket.getId()));
    }

    private ProductResponse toResponse(Product p) {
        return new ProductResponse(
                p.getId(), p.getName(), p.getSku(), p.getPrice(),
                p.getQuantityType(), p.getCategory().getId(), p.getCategory().getName(),
                p.getCreatedAt(), p.getUpdatedAt()
        );
    }

    private Product find(Long id) throws ChangeSetPersister.NotFoundException {
        return products.findById(id)
                .orElseThrow(() -> new ChangeSetPersister.NotFoundException());
    }

}
