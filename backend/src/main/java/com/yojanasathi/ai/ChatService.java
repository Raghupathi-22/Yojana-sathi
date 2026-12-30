package com.yojanasathi.ai;

import com.yojanasathi.ai.AiDtos.ChatProfile;
import com.yojanasathi.ai.AiDtos.ChatRequest;
import com.yojanasathi.ai.AiDtos.ChatResponse;
import com.yojanasathi.ai.AiDtos.ExtractRequest;
import com.yojanasathi.ai.AiDtos.ExtractResult;
import com.yojanasathi.ai.AiDtos.ReplyRequest;
import com.yojanasathi.ai.AiDtos.ReplyScheme;
import com.yojanasathi.eligibility.EligibilityResponse;
import com.yojanasathi.eligibility.EligibilityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/** Conversational eligibility check: AI understands free text, the backend decides eligibility. */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final int SCHEMES_IN_REPLY = 5;

    private final AiClient ai;
    private final EligibilityService eligibilityService;

    public ChatService(AiClient ai, EligibilityService eligibilityService) {
        this.ai = ai;
        this.eligibilityService = eligibilityService;
    }

    public ChatResponse chat(ChatRequest request) {
        String language = request.language() == null ? "en" : request.language();
        ChatProfile known = request.profile() == null ? ChatProfile.empty() : request.profile();
        try {
            ExtractResult extracted = ai.extractProfile(new ExtractRequest(request.message(), language, known));
            ChatProfile profile = extracted.profile() == null ? known : extracted.profile();
            List<String> missing = extracted.missing() == null ? List.of() : extracted.missing();

            if (!missing.isEmpty() || !profile.isComplete()) {
                String reply = ai.reply(new ReplyRequest(language, missing, profile, null, List.of(), extracted.clarification())).reply();
                String pending = extracted.pending() != null ? extracted.pending() : (missing.isEmpty() ? null : missing.get(0));
                return new ChatResponse(reply, profile, missing, null, true, pending);
            }

            EligibilityResponse eligibility = eligibilityService.check(profile.toCitizenProfile(), "chat");
            List<ReplyScheme> top = eligibility.matches().stream().limit(SCHEMES_IN_REPLY)
                    .map(m -> new ReplyScheme(m.scheme().name(), m.scheme().benefitText())).toList();
            String reply = ai.reply(new ReplyRequest(language, List.of(), profile, eligibility.summary(), top, null)).reply();
            return new ChatResponse(reply, profile, List.of(), eligibility, true, null);
        } catch (AiClient.AiUnavailableException e) {
            log.warn("AI service unavailable: {}", e.getMessage());
            return new ChatResponse(
                    "Our assistant is busy right now. Please use the 'Check eligibility' form - it works without the assistant.",
                    known, List.of(), null, false, null);
        }
    }
}
