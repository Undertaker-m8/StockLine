package com.stockline.inventory.repository;

import com.stockline.inventory.domain.StockLevel;
import com.stockline.inventory.domain.StockLevelId;
import com.stockline.inventory.service.StockView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface StockLevelRepository extends JpaRepository<StockLevel, StockLevelId> {

    /** Creates the row at 0 if needed; safe when two transactions do it at the same time. */
    @Modifying
    @Query(value = """
            insert into stock_level (product_id, location_id, quantity, version)
            values (:productId, :locationId, 0, 0)
            on conflict do nothing
            """, nativeQuery = true)
    void createIfMissing(Long productId, Long locationId);

    @Query("""
            select new com.stockline.inventory.service.StockView(
                p.id, p.sku, p.name, l.id, l.name, s.quantity, p.reorderThreshold)
            from StockLevel s
            join Product p on p.id = s.id.productId
            join Location l on l.id = s.id.locationId
            where p.id in :productIds and s.quantity > 0 and l.active = true
            order by l.name, p.name
            """)
    List<StockView> availability(Collection<Long> productIds);

    /** An empty search matches everything. */
    @Query(value = """
            select new com.stockline.inventory.service.StockView(
                p.id, p.sku, p.name, l.id, l.name, s.quantity, p.reorderThreshold)
            from StockLevel s
            join Product p on p.id = s.id.productId
            join Location l on l.id = s.id.locationId
            where (:locationId is null or l.id = :locationId)
              and (:productId is null or p.id = :productId)
              and (:search = '' or locate(lower(:search), lower(p.name)) > 0
                   or locate(lower(:search), lower(p.sku)) > 0)
              and (:lowOnly = false or (s.quantity < p.reorderThreshold and p.active = true and l.active = true))
            order by p.name, p.id, l.id
            """, countQuery = """
            select count(*)
            from StockLevel s
            join Product p on p.id = s.id.productId
            join Location l on l.id = s.id.locationId
            where (:locationId is null or l.id = :locationId)
              and (:productId is null or p.id = :productId)
              and (:search = '' or locate(lower(:search), lower(p.name)) > 0
                   or locate(lower(:search), lower(p.sku)) > 0)
              and (:lowOnly = false or (s.quantity < p.reorderThreshold and p.active = true and l.active = true))
            """)
    Page<StockView> search(Long locationId, Long productId, String search, boolean lowOnly, Pageable pageable);
}
