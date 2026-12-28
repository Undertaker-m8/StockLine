package com.stockline.purchasing.repository;

import com.stockline.purchasing.domain.PurchaseOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    /** Locks the row: the same delivery cannot be recorded twice at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findForUpdate(Long id);

    @Query("select o from PurchaseOrder o where :locationId is null or o.locationId = :locationId")
    Page<PurchaseOrder> search(Long locationId, Pageable pageable);
}
