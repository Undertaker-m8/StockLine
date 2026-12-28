package com.stockline.transfer.repository;

import com.stockline.transfer.domain.Transfer;
import com.stockline.transfer.domain.TransferStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    /** Locks the row: two people cannot change the same transfer at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transfer t where t.id = :id")
    Optional<Transfer> findForUpdate(Long id);

    @Query("""
            select t from Transfer t
            where (:locationId is null or t.fromLocationId = :locationId or t.toLocationId = :locationId)
              and (:status is null or t.status = :status)
            """)
    Page<Transfer> search(Long locationId, TransferStatus status, Pageable pageable);
}
