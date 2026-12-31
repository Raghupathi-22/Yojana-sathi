package com.yojanasathi.scheme;

import com.yojanasathi.common.Category;
import com.yojanasathi.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SchemeService {

    private final SchemeRepository repository;

    public SchemeService(SchemeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<SchemeDto> search(Category category, String state, String q, boolean includeInactive) {
        return search(category, state, q, includeInactive, 0, 50);
    }

    @Transactional(readOnly = true)
    public List<SchemeDto> search(Category category, String state, String q, boolean includeInactive,
                                  int page, int size) {
        if (page < 0 || page > 1000 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be 0-1000 and size must be 1-100");
        }
        String query = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        String stateCode = state == null ? "" : state.trim().toUpperCase(java.util.Locale.ROOT);
        // Dynamic in-memory filtering of the small curated catalogue avoids nullable enum JPQL bindings
        // across different MySQL/Hibernate versions. Keep administrative visibility separate.
        List<Scheme> source = includeInactive ? repository.findAll() :
                repository.findByActiveTrueAndLastVerifiedOnIsNotNullOrderByNameAsc();
        return source.stream()
                .filter(s -> category == null || s.getCategory() == category)
                .filter(s -> stateCode.isEmpty() || s.getStateCode() == null || stateCode.equals(s.getStateCode()))
                .filter(s -> query.isEmpty() || (s.getName() + " " + s.getShortDescription() + " "
                        + s.getBenefitText() + " " + s.getCode())
                        .toLowerCase(java.util.Locale.ROOT).contains(query))
                .sorted(java.util.Comparator.comparing(Scheme::getName))
                .skip((long) page * size)
                .limit(size)
                .map(SchemeDto::from).toList();
    }

    @Transactional(readOnly = true)
    public Scheme getEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Scheme " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public SchemeDto getActive(Long id) {
        Scheme s = getEntity(id);
        if (!s.isActive() || s.getLastVerifiedOn() == null) {
            throw new NotFoundException("Scheme " + id + " not found");
        }
        return SchemeDto.from(s);
    }

    @Transactional(readOnly = true)
    public SchemeDto get(Long id) {
        return SchemeDto.from(getEntity(id));
    }

    @Transactional
    public SchemeDto create(SchemeRequest request) {
        repository.findByCode(request.code()).ifPresent(existing -> {
            throw new IllegalArgumentException("A scheme with code " + request.code() + " already exists");
        });
        Scheme s = new Scheme();
        request.applyTo(s);
        return SchemeDto.from(repository.save(s));
    }

    @Transactional
    public SchemeDto update(Long id, SchemeRequest request) {
        Scheme s = getEntity(id);
        repository.findByCode(request.code()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new IllegalArgumentException("A scheme with code " + request.code() + " already exists");
        });
        request.applyTo(s);
        return SchemeDto.from(repository.save(s));
    }

    /** Schemes are never hard-deleted because applications reference them. */
    @Transactional
    public SchemeDto setActive(Long id, boolean active) {
        Scheme s = getEntity(id);
        if (active && (s.getLastVerifiedOn() == null || s.getOfficialUrl() == null))
            throw new IllegalArgumentException("Verify the official source and record a verification date before publication");
        s.setActive(active);
        return SchemeDto.from(repository.save(s));
    }
}
