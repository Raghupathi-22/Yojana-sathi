package com.yojanasathi.scheme;

import com.yojanasathi.common.Category;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/schemes")
public class SchemeController {

    private final SchemeService service;

    public SchemeController(SchemeService service) {
        this.service = service;
    }

    @GetMapping
    public List<SchemeDto> list(@RequestParam(required = false) Category category,
                                @RequestParam(required = false) String state,
                                @RequestParam(required = false) String q,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "50") int size) {
        return service.search(category, state, q, false, page, size);
    }

    @GetMapping("/{id}")
    public SchemeDto get(@PathVariable Long id) {
        return service.getActive(id);
    }
}
