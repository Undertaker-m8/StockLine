package com.stockline.location.repository;

import com.stockline.location.domain.Location;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LocationRepository extends JpaRepository<Location, Long> {

    boolean existsByCode(String code);

    List<Location> findByActiveTrueOrderByCode();
}
