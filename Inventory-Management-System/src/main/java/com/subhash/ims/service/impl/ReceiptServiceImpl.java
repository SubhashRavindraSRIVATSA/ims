package com.subhash.ims.service.impl;

import com.subhash.ims.dto.ReceiptDtos.*;
import com.subhash.ims.entity.Category;
import com.subhash.ims.entity.Product;
import com.subhash.ims.entity.Supermarket;
import com.subhash.ims.entity.Units;
import com.subhash.ims.exception.ConflictException;
import com.subhash.ims.exception.ResourceNotFoundException;
import com.subhash.ims.repository.CategoryRepository;
import com.subhash.ims.repository.ProductRepository;
import com.subhash.ims.repository.SupermarketRepository;
import com.subhash.ims.service.ReceiptService;
import com.subhash.ims.service.StockService;
import com.subhash.ims.service.receipt.CategoryGuesser;
import com.subhash.ims.service.receipt.PackSize;
import com.subhash.ims.service.receipt.ReceiptParser;
import com.subhash.ims.service.receipt.ReceiptTextExtractor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.*;

/**
 * Reads a supermarket receipt (PDF or image) on this machine, with OCR and parsing rules, and turns it into
 * products and categories. Nothing is sent to an outside service.
 * Flow: {@link #analyze} produces a draft the user can review, {@link #importItems} saves the confirmed draft.
 */
@Service
@RequiredArgsConstructor
public class ReceiptServiceImpl implements ReceiptService {

    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_PDF_BYTES = 20L * 1024 * 1024;
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/jpg", "image/png", "image/gif", "image/bmp");

    private final CategoryRepository categoryRepository;
    private final SupermarketRepository supermarketRepository;
    private final StockService stock;
    private final ProductRepository productRepository;
    private final ReceiptTextExtractor extractor;
    private final ReceiptParser parser;
    private final CategoryGuesser guesser;

    // ------------------------------------------------------------------ analyze

    @Override
    @Transactional(readOnly = true)
    public Draft analyze(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please choose a receipt file (PDF or image).");
        }
        String type = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase(Locale.ROOT);
        boolean pdf = type.equals("application/pdf");
        if (!pdf && !IMAGE_TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported file type '" + type + "'. Use a PDF, JPEG, PNG, GIF or BMP.");
        }
        long limit = pdf ? MAX_PDF_BYTES : MAX_IMAGE_BYTES;
        if (file.getSize() > limit) {
            throw new IllegalArgumentException("File is too large (max " + (limit / 1024 / 1024) + " MB).");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the uploaded file.");
        }

        List<Category> categories = categoryRepository.findAll();
        List<Supermarket> supermarkets = supermarketRepository.findAllByOrderByNameAsc();
        List<String> shops = supermarkets.stream().map(Supermarket::getName).toList();
        ReceiptParser.Result parsed = pdf
                ? parser.parse(extractor.fromPdf(bytes), shops)
                : parser.parseBest(() -> extractor.fromImage(bytes), () -> extractor.fromImageEnhanced(bytes), shops);
        if (parsed.lines().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No products could be read from this receipt. Try a sharper, well-lit photo, or the PDF version.");
        }
        return toDraft(parsed, categories, supermarkets);
    }

    private Draft toDraft(ReceiptParser.Result parsed, List<Category> categories, List<Supermarket> supermarkets) {
        Map<String, Category> byName = new HashMap<>();
        categories.forEach(c -> byName.put(norm(c.getName()), c));

        Long shopId = null;
        String shopName = parsed.supermarket();
        if (shopName != null) {
            String wanted = norm(shopName);
            shopId = supermarkets.stream().filter(s -> norm(s.getName()).equals(wanted))
                    .map(Supermarket::getId).findFirst().orElse(null);
        }

        List<DraftItem> items = new ArrayList<>();
        List<String> unitNotes = new ArrayList<>();
        for (ReceiptParser.Line read : parsed.lines()) {
            ReceiptParser.Line l = inPackUnit(read, shopId);
            String cat = "Other";
            String parent = null;

            // 1. A product named after one of your own categories ("Fruit Salad" in a category "Fruit")...
            Category named = categories.stream()
                    .filter(c -> c.getName().length() >= 4 && norm(l.name()).contains(norm(c.getName())))
                    .findFirst().orElse(null);
            if (named != null) {
                cat = named.getName();
            } else {
                // 2. ...otherwise the keyword guess (French and English).
                CategoryGuesser.Guess g = guesser.guess(l.name());
                if (g != null) {
                    cat = g.category();
                    parent = g.parent();
                }
            }

            Category existing = byName.get(norm(cat));
            boolean isNew = existing == null;
            if (existing != null) {
                cat = existing.getName();
                parent = existing.getParent() != null ? existing.getParent().getName() : null;
            } else if (parent != null) {
                Category p = byName.get(norm(parent));
                if (p != null && p.getParent() != null) parent = p.getParent().getName();   // keep one level only
                else if (p != null) parent = p.getName();
            }
            // A product you already stock keeps its unit, so the receipt tops it up.
            Units unit = l.unit();
            Product stocked = shopId == null ? null : stock.findExisting(l.name(), shopId, unit).orElse(null);
            if (stocked != null && !StockService.compatible(stocked.getUnit(), unit)) {
                if (unit == Units.UNITS) {
                    unit = stocked.getUnit();
                }
                unitNotes.add("'" + l.name() + "' is already stocked in " + stocked.getUnit().getLabel()
                        + ". Please check its quantity and price per unit.");
            }
            items.add(new DraftItem(clip(l.name(), 255), l.quantity().setScale(3, RoundingMode.HALF_UP), unit,
                    l.unitPrice().setScale(3, RoundingMode.HALF_UP), cat, parent, isNew, l.description()));
        }

        List<String> warnings = new ArrayList<>(parsed.warnings());
        warnings.addAll(unitNotes);
        warnings.add(0, "This receipt was read automatically on your computer. Please check names, quantities, "
                + "prices and categories before importing.");
        return new Draft(shopName, shopId, items, warnings);
    }

    /**
     * A line counted in pieces whose name gives a weight or volume is restated in kg or L. It stays in pieces when
     * you already stock the product in a unit that could not be topped up that way.
     */
    private ReceiptParser.Line inPackUnit(ReceiptParser.Line line, Long shopId) {
        PackSize pack = line.unit() == Units.UNITS ? PackSize.of(line.name()).orElse(null) : null;
        if (pack == null) {
            return line;
        }
        Product stocked = shopId == null ? null : stock.findExisting(line.name(), shopId, pack.unit()).orElse(null);
        return stocked == null || StockService.compatible(stocked.getUnit(), pack.unit()) ? pack.apply(line) : line;
    }

    // ------------------------------------------------------------------ import

    @Transactional
    @Override
    public ImportResult importItems(ImportRequest request) {
        Supermarket shop = supermarketRepository.findById(request.supermarketId())
                .orElseThrow(() -> new ResourceNotFoundException("Supermarket not found with id: " + request.supermarketId()));

        Map<String, Category> cache = new HashMap<>();
        categoryRepository.findAll().forEach(c -> cache.put(norm(c.getName()), c));
        List<String> createdCategories = new ArrayList<>();

        int created = 0, updated = 0;
        for (ImportItem item : request.items()) {
            String parentName = item.parentCategoryName() == null || item.parentCategoryName().isBlank()
                    ? null : item.parentCategoryName().trim();
            Category category = resolveCategory(item.categoryName().trim(), parentName, cache, createdCategories);

            Optional<Product> existing = stock.findExisting(item.name(), shop.getId(), item.unit());
            if (existing.isPresent()) {
                Product p = existing.get();
                stock.topUp(p, item.quantity(), item.unit(), item.unitPrice());
                p.setCategory(category);
                if (p.getDescription() == null || p.getDescription().isBlank()) {
                    p.setDescription(item.description());          // never overwrite a description you wrote
                }
                productRepository.save(p);
                updated++;
            } else {
                productRepository.save(Product.builder()
                        .name(item.name().trim())
                        .description(item.description())
                        .price(item.unitPrice())
                        .quantity(item.quantity())
                        .unit(item.unit())
                        .category(category)
                        .supermarket(shop)
                        .build());
                created++;
            }
        }
        return new ImportResult(created, updated, createdCategories.size(), createdCategories);
    }

    private Category resolveCategory(String name, String parentName, Map<String, Category> cache, List<String> createdLog) {
        Category found = cache.get(norm(name));
        if (found != null) {
            return found;
        }
        Category parent = null;
        if (parentName != null && !norm(parentName).equals(norm(name))) {
            parent = cache.get(norm(parentName));
            if (parent == null) {
                parent = categoryRepository.save(newCategory(parentName, null));
                cache.put(norm(parentName), parent);
                createdLog.add(parentName);
            } else if (parent.getParent() != null) {
                throw new ConflictException("'" + parent.getName() + "' is already a sub-category; "
                        + "sub-categories can only be one level deep.");
            }
        }
        Category created = categoryRepository.save(newCategory(name, parent));
        cache.put(norm(name), created);
        createdLog.add(parent == null ? name : parent.getName() + " > " + name);
        return created;
    }

    private static Category newCategory(String name, Category parent) {
        Category c = new Category();
        c.setName(name);
        c.setParent(parent);
        return c;
    }

    // ------------------------------------------------------------------ helpers

    private static String norm(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    private static String clip(String s, int max) {
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
