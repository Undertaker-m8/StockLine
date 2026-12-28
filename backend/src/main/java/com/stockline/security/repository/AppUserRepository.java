package com.stockline.security.repository;

import com.stockline.security.domain.AppUser;
import com.stockline.security.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AppUser> findByRoleAndActiveTrue(Role role);

    List<AppUser> findByRoleAndLocationIdAndActiveTrue(Role role, Long locationId);
}
