package com.stockline.catalog.service;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.repository.ProductRepository;
import com.stockline.common.api.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class ProductService {

    private final ProductRepository products;

    ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    public Page<Product> search(String search, Boolean active, Pageable pageable) {
        return products.search(search == null ? "" : search.strip(), active, pageable);
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return products.findById(id).orElseThrow(() -> ApiException.notFound("Produit", id));
    }

    /** Products by id; fails if one of them does not exist. */
    @Transactional(readOnly = true)
    public Map<Long, Product> getAll(Collection<Long> ids) {
        Map<Long, Product> found = products.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        for (Long id : new TreeSet<>(ids)) {
            if (!found.containsKey(id)) {
                throw ApiException.notFound("Produit", id);
            }
        }
        return found;
    }

    /** Same as {@link #getAll}, and also refuses disabled products. */
    @Transactional(readOnly = true)
    public Map<Long, Product> requireActive(Collection<Long> ids) {
        Map<Long, Product> found = getAll(ids);
        for (Product product : found.values()) {
            if (!product.isActive()) {
                throw ApiException.rule("PRODUCT_INACTIVE", "Le produit " + product.getSku() + " est désactivé",
                        Map.of("productId", product.getId()));
            }
        }
        return found;
    }

    public Product create(String sku, String name, String category, long unitPriceMinor, String currency,
                          long reorderThreshold) {
        String normalized = sku.strip().toUpperCase(Locale.ROOT);
        if (products.existsBySku(normalized)) {
            throw ApiException.conflict("SKU_TAKEN", "Ce SKU existe déjà");
        }
        return products.save(new Product(normalized, name.strip(), category, unitPriceMinor, currency,
                reorderThreshold));
    }

    /** Null means "leave unchanged". SKU and currency never change: the history refers to them. */
    public Product update(Long id, String name, String category, Long unitPriceMinor, Long reorderThreshold,
                          Boolean active) {
        Product product = get(id);
        if (name != null) {
            product.setName(name.strip());
        }
        if (category != null) {
            product.setCategory(category);
        }
        if (unitPriceMinor != null) {
            product.setUnitPriceMinor(unitPriceMinor);
        }
        if (reorderThreshold != null) {
            product.setReorderThreshold(reorderThreshold);
        }
        if (active != null) {
            product.setActive(active);
        }
        return product;
    }
}
