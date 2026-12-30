package com.yojanasathi.eligibility;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/api/eligibility")
public class EligibilityController {

    private static final Set<String> CHANNELS = Set.of("web", "android", "chat", "whatsapp");

    private final EligibilityService service;

    public EligibilityController(EligibilityService service) {
        this.service = service;
    }

    @PostMapping("/check")
    public EligibilityResponse check(@Valid @RequestBody CitizenProfile profile,
                                     @RequestHeader(value = "X-Client", required = false) String client) {
        String channel = client != null && CHANNELS.contains(client.toLowerCase()) ? client.toLowerCase() : "web";
        return service.check(profile, channel);
    }
}
