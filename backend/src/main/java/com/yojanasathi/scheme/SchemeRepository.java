package com.yojanasathi.scheme;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SchemeRepository extends JpaRepository<Scheme, Long> {
    List<Scheme> findByActiveTrueOrderByNameAsc();
    List<Scheme> findByActiveTrueAndLastVerifiedOnIsNotNullOrderByNameAsc();
    Optional<Scheme> findByCode(String code);
    long countByActiveTrue();
    long countByActiveTrueAndLastVerifiedOnIsNotNull();
}
