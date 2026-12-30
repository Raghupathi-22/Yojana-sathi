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
        String query = q == null || q.isBlank() ? null : q.trim();
        String stateCode = state == null || state.isBlank() ? null : state.trim().toUpperCase();
        return repository.search(category, stateCode, query, includeInactive).stream().map(SchemeDto::from).toList();
    }

    @Transactional(readOnly = true)
    public Scheme getEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Scheme " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public SchemeDto getActive(Long id) {
        Scheme s = getEntity(id);
        if (!s.isActive()) {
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
        s.setActive(active);
        return SchemeDto.from(repository.save(s));
    }
}
