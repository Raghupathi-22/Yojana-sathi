package com.yojanasathi.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BenefitApplicationRepository extends JpaRepository<BenefitApplication, Long> {

    @EntityGraph(attributePaths = "scheme")
    Optional<BenefitApplication> findByTrackingCode(String trackingCode);

    boolean existsByTrackingCode(String trackingCode);

    @EntityGraph(attributePaths = "scheme")
    Page<BenefitApplication> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = "scheme")
    Page<BenefitApplication> findByStatusOrderByCreatedAtDesc(BenefitApplication.Status status, Pageable pageable);

    @Query("select a.status, count(a) from BenefitApplication a group by a.status")
    List<Object[]> countByStatus();

    @Query("select a.scheme.name, count(a) from BenefitApplication a group by a.scheme.name order by count(a) desc")
    List<Object[]> countByScheme();
}
