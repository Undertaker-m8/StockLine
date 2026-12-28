package com.stockline.sales.repository;

import com.stockline.sales.domain.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    Optional<Sale> findByIdempotencyKey(String idempotencyKey);

    @Query("select s from Sale s where :locationId is null or s.locationId = :locationId")
    Page<Sale> search(Long locationId, Pageable pageable);
}
