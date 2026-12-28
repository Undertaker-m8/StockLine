package com.stockline.catalog.repository;

import com.stockline.catalog.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySku(String sku);

    /** An empty search matches everything. */
    @Query("""
            select p from Product p
            where (:active is null or p.active = :active)
              and (locate(lower(:search), lower(p.name)) > 0 or locate(lower(:search), lower(p.sku)) > 0
                   or :search = '')
            """)
    Page<Product> search(String search, Boolean active, Pageable pageable);
}
