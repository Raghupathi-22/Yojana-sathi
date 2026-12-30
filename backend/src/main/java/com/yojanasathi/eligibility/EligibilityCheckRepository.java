package com.yojanasathi.eligibility;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface EligibilityCheckRepository extends JpaRepository<EligibilityCheck, Long> {

    long countByCreatedAtAfter(LocalDateTime since);

    @Query("select c.stateCode, count(c) from EligibilityCheck c where c.stateCode is not null group by c.stateCode order by count(c) desc")
    List<Object[]> countByState();

    @Query("select c.channel, count(c) from EligibilityCheck c group by c.channel")
    List<Object[]> countByChannel();
}
