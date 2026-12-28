package com.stockline.catalog.api;

import com.stockline.catalog.domain.Product;
import com.stockline.catalog.service.ProductService;
import com.stockline.common.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
class ProductController {

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    record ProductResponse(Long id, String sku, String name, String category, long unitPriceMinor, String currency,
                           long reorderThreshold, boolean active) {
        static ProductResponse of(Product p) {
            return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getCategory(), p.getUnitPriceMinor(),
                    p.getCurrency(), p.getReorderThreshold(), p.isActive());
        }
    }

    record CreateProductRequest(@NotBlank @Size(max = 100) String sku,
                                @NotBlank @Size(max = 200) String name,
                                @Size(max = 100) String category,
                                @NotNull @PositiveOrZero Long unitPriceMinor,
                                @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
                                @NotNull @PositiveOrZero Long reorderThreshold) {
    }

    record UpdateProductRequest(@Size(max = 200) @Pattern(regexp = ".*\\S.*") String name,
                                @Size(max = 100) String category,
                                @PositiveOrZero Long unitPriceMinor,
                                @PositiveOrZero Long reorderThreshold,
                                Boolean active) {
    }

    @GetMapping
    PageResponse<ProductResponse> list(@RequestParam(required = false) String search,
                                       @RequestParam(required = false) Boolean active,
                                       @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(products.search(search, active, pageable).map(ProductResponse::of));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    ProductResponse create(@Valid @RequestBody CreateProductRequest r) {
        return ProductResponse.of(products.create(r.sku(), r.name(), r.category(), r.unitPriceMinor(), r.currency(),
                r.reorderThreshold()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ProductResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest r) {
        return ProductResponse.of(products.update(id, r.name(), r.category(), r.unitPriceMinor(),
                r.reorderThreshold(), r.active()));
    }
}
