package com.stockline.inventory.repository;

import com.stockline.inventory.domain.StockMovement;
import com.stockline.inventory.service.MovementView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;

/** Append-only: no update or delete method is exposed. */
public interface StockMovementRepository extends Repository<StockMovement, Long> {

    StockMovement save(StockMovement movement);

    @Query(value = """
            select new com.stockline.inventory.service.MovementView(
                m.id, p.id, p.sku, p.name, l.id, l.name, m.type, m.quantityDelta, m.referenceType, m.referenceId,
                m.occurredAt, u.email, m.note)
            from StockMovement m
            join Product p on p.id = m.productId
            join Location l on l.id = m.locationId
            left join AppUser u on u.id = m.actorId
            where (:productId is null or m.productId = :productId)
              and (:locationId is null or m.locationId = :locationId)
              and m.occurredAt >= :from and m.occurredAt < :to
            order by m.occurredAt desc, m.id desc
            """, countQuery = """
            select count(*) from StockMovement m
            where (:productId is null or m.productId = :productId)
              and (:locationId is null or m.locationId = :locationId)
              and m.occurredAt >= :from and m.occurredAt < :to
            """)
    Page<MovementView> search(Long productId, Long locationId, Instant from, Instant to, Pageable pageable);
}
