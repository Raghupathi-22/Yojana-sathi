package com.yojanasathi.scheme;

import com.yojanasathi.common.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SchemeRepository extends JpaRepository<Scheme, Long> {

    List<Scheme> findByActiveTrueOrderByNameAsc();

    Optional<Scheme> findByCode(String code);

    long countByActiveTrue();

    /** Central schemes plus schemes of the given state. Null filters are ignored. */
    @Query("""
            select s from Scheme s
            where (:includeInactive = true or s.active = true)
              and (:category is null or s.category = :category)
              and (:state is null or s.stateCode is null or s.stateCode = :state)
              and (:q is null
                   or lower(s.name) like lower(concat('%', :q, '%'))
                   or lower(s.shortDescription) like lower(concat('%', :q, '%'))
                   or lower(s.code) like lower(concat('%', :q, '%')))
            order by s.name asc
            """)
    List<Scheme> search(@Param("category") Category category,
                        @Param("state") String state,
                        @Param("q") String q,
                        @Param("includeInactive") boolean includeInactive);
}
