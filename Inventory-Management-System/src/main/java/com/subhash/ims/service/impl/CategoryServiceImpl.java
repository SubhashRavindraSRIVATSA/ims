package com.subhash.ims.service.impl;

import com.subhash.ims.entity.Category;
import com.subhash.ims.exception.ConflictException;
import com.subhash.ims.exception.ResourceNotFoundException;
import com.subhash.ims.repository.CategoryRepository;
import com.subhash.ims.repository.ProductRepository;
import com.subhash.ims.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    public Category createCategory(Category category) {
        String name = category.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category '" + name + "' already exists");
        }
        category.setId(null);
        category.setName(name);
        category.setParent(resolveParent(category.getParent(), null));
        return categoryRepository.save(category);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Category getCategoryById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
    }

    @Override
    public Category updateCategory(Long id, Category category) {
        Category existing = getCategoryById(id);
        String name = category.getName().trim();
        categoryRepository.findByNameIgnoreCase(name).ifPresent(other -> {
            if (!other.getId().equals(id)) {
                throw new ConflictException("Category '" + name + "' already exists");
            }
        });
        existing.setName(name);
        existing.setIcon(category.getIcon());
        existing.setParent(resolveParent(category.getParent(), existing));
        return categoryRepository.save(existing);
    }

    @Override
    public void deleteCategory(Long id) {
        Category existing = getCategoryById(id);
        long children = categoryRepository.countByParentId(id);
        if (children > 0) {
            throw new ConflictException("Cannot delete '" + existing.getName() + "': it has "
                    + children + " sub-categor" + (children == 1 ? "y" : "ies") + ". Delete or move them first.");
        }
        long inUse = productRepository.countByCategoryId(id);
        if (inUse > 0) {
            throw new ConflictException("Cannot delete '" + existing.getName() + "': it has "
                    + inUse + " product(s). Move or delete them first.");
        }
        categoryRepository.delete(existing);
    }

    /** Validates the requested parent: it must exist, be top-level, and not be the category itself or its child. */
    private Category resolveParent(Category requested, Category self) {
        if (requested == null || requested.getId() == null) {
            return null;
        }
        Category parent = categoryRepository.findById(requested.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent category not found with id: " + requested.getId()));
        if (self != null && self.getId() != null) {
            if (parent.getId().equals(self.getId())) {
                throw new ConflictException("A category cannot be its own parent");
            }
            if (categoryRepository.countByParentId(self.getId()) > 0) {
                throw new ConflictException("'" + self.getName() + "' has sub-categories, so it cannot become a sub-category itself");
            }
        }
        if (parent.getParent() != null) {
            throw new ConflictException("Sub-categories can only be one level deep: '" + parent.getName()
                    + "' is already a sub-category");
        }
        return parent;
    }

    @Override
    public List<CategoryDropdownResponse> getDropdownList() {
        List<Category> categories = categoryRepository.findAll();
        return categories.stream()
                .map(cat -> new CategoryDropdownResponse(cat.getId(), cat.getName()))
                .collect(Collectors.toList());
    }
}
