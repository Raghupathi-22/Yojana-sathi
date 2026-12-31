package com.yojanasathi.ai;

import com.yojanasathi.ai.AiDtos.*;
import com.yojanasathi.common.*;
import com.yojanasathi.eligibility.EligibilityResponse;
import com.yojanasathi.eligibility.EligibilityService;
import com.yojanasathi.meta.MetaController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Deterministic conversation state is owned by Java; the optional NLP service enriches it. */
@Service
public class ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final Pattern AGE_PREFIX = Pattern.compile("^\\s*(\\d{1,3})(?:\\s*[,;]|\\s*$)");
    private final AiClient ai;
    private final EligibilityService eligibilityService;
    public ChatService(AiClient ai, EligibilityService eligibilityService) {
        this.ai = ai; this.eligibilityService = eligibilityService;
    }

    public ChatResponse chat(ChatRequest request) {
        String lang = request.language() == null ? "en" : request.language();
        ChatProfile known = request.profile() == null ? ChatProfile.empty() : request.profile();
        String raw = request.message().trim();
        List<String> before = missing(known);
        String pending = before.isEmpty() ? null : before.get(0);
        ChatProfile profile = localExtract(raw, known, pending);
        boolean pythonAvailable = true;
        try {
            // Recognise concise input even if a previous Python image is still deployed.
            ExtractResult extracted = ai.extractProfile(new ExtractRequest(raw, lang, profile));
            if (extracted.profile() != null) profile = mergeMissing(profile, extracted.profile());
        } catch (AiClient.AiUnavailableException e) {
            pythonAvailable = false;
            log.warn("NLP service unavailable; using local conversation parser");
        }
        List<String> remaining = missing(profile);
        if (!remaining.isEmpty()) {
            // The question and completed-field summary are deterministic: no repeated questions,
            // no second LLM call and no invented facts. No paid AI token is required.
            String next = remaining.get(0);
            return new ChatResponse(question(profile, next, lang), profile, remaining, null, pythonAvailable, next);
        }
        EligibilityResponse results = eligibilityService.check(profile.toCitizenProfile(), "chat");
        String reply = switch (lang) {
            case "te" -> results.summary().schemeCount() + " సంభావ్య పథకాలు లభించాయి. వివరాలు మరియు అధికారిక అర్హతను పరిశీలించండి.";
            case "hi" -> results.summary().schemeCount() + " संभावित योजनाएँ मिलीं। आधिकारिक पात्रता और विवरण जाँचें।";
            default -> "Found " + results.summary().schemeCount() + " potential scheme(s). Review the details and confirm official eligibility.";
        };
        return new ChatResponse(reply, profile, List.of(), results, pythonAvailable, null);
    }

    static List<String> missing(ChatProfile p) {
        List<String> list = new ArrayList<>();
        if (p.age() == null || p.age() < 0 || p.age() > 120) list.add("age");
        if (p.stateCode() == null || MetaController.STATES.stream().noneMatch(s -> s.code().equals(p.stateCode()))) list.add("stateCode");
        if (p.gender() == null || p.gender() == Gender.ANY) list.add("gender");
        if (p.occupation() == null) list.add("occupation");
        if (p.annualIncome() == null || p.annualIncome() < 0) list.add("annualIncome");
        return list;
    }

    static ChatProfile localExtract(String raw, ChatProfile p, String pending) {
        String t = raw.toLowerCase(Locale.ROOT).trim();
        Integer age = p.age();
        Long income = p.annualIncome();
        String state = p.stateCode();
        Gender gender = p.gender();
        Occupation occupation = p.occupation();
        var m = AGE_PREFIX.matcher(t);
        if ((age == null || "age".equals(pending)) && m.find()) {
            int n = Integer.parseInt(m.group(1));
            if (n >= 1 && n <= 120 && (!t.matches("\\d+") || "age".equals(pending))) age = n;
        }
        if (state == null || "stateCode".equals(pending)) {
            for (var s : MetaController.STATES) {
                if (t.contains(s.name().toLowerCase(Locale.ROOT)) || t.equals(s.code().toLowerCase(Locale.ROOT))) {
                    state = s.code(); break;
                }
            }
            if (t.contains("hyderabad") || t.contains("తెలంగాణ") || t.contains("तेलंगाना") || t.equals("tg")) state = "TS";
        }
        if (gender == null) {
            if (t.matches(".*\\b(female|woman|mahila)\\b.*") || t.equals("f") || t.contains("మహిళ") || t.contains("महिला")) gender = Gender.FEMALE;
            else if (t.matches(".*\\b(male|man)\\b.*") || t.equals("m") || t.contains("పురుషుడు") || t.contains("पुरुष")) gender = Gender.MALE;
            else if ("gender".equals(pending) && t.equals("other")) gender = Gender.OTHER;
        }
        if (occupation == null) {
            if (t.matches(".*\\b(software|developer|programmer|employee|salaried)\\b.*")) occupation = Occupation.SALARIED;
            else if (t.matches(".*\\b(farmer|kisan|rythu)\\b.*") || t.contains("రైతు") || t.contains("किसान")) occupation = Occupation.FARMER;
            else if (t.matches(".*\\b(student|studying)\\b.*")) occupation = Occupation.STUDENT;
            else if (t.matches(".*\\b(unemployed|jobless)\\b.*")) occupation = Occupation.UNEMPLOYED;
            else if (t.matches(".*\\b(worker|labour|labor)\\b.*")) occupation = Occupation.WORKER;
            else if (t.matches(".*\\b(business|shop)\\b.*")) occupation = Occupation.SELF_EMPLOYED;
        }
        if (income == null && "annualIncome".equals(pending)) {
            String n = t.replace(",", "").replace("₹", "").trim();
            try {
                if (n.matches("\\d{1,15}")) income = Long.parseLong(n);
                else {
                    var amount = Pattern.compile("^(\\d+(?:\\.\\d+)?)\\s*(lakhs?|lacs?|thousand|k)\\s*(.*)$").matcher(n);
                    if (amount.matches()) {
                        java.math.BigDecimal value = new java.math.BigDecimal(amount.group(1));
                        value = value.multiply(java.math.BigDecimal.valueOf(amount.group(2).startsWith("la") ? 100000 : 1000));
                        if (amount.group(3).contains("month")) value = value.multiply(java.math.BigDecimal.valueOf(12));
                        income = value.longValueExact();
                    }
                }
            } catch (ArithmeticException | NumberFormatException ignored) { /* ask for clarification */ }
        }
        return new ChatProfile(age, gender, state, income, occupation, p.socialCategory(), p.areaType(), p.hasDisability());
    }

    static ChatProfile mergeMissing(ChatProfile a, ChatProfile b) {
        // Only enrich missing fields; never overwrite values already captured deterministically.
        String candidateState = a.stateCode() != null ? a.stateCode() : b.stateCode();
        String state = MetaController.STATES.stream().anyMatch(s -> s.code().equals(candidateState)) ? candidateState : null;
        return new ChatProfile(a.age() != null ? a.age() : b.age(), a.gender() != null ? a.gender() : b.gender(),
                state, a.annualIncome() != null ? a.annualIncome() : b.annualIncome(),
                a.occupation() != null ? a.occupation() : b.occupation(),
                a.socialCategory() != null ? a.socialCategory() : b.socialCategory(),
                a.areaType() != null ? a.areaType() : b.areaType(),
                a.hasDisability() != null ? a.hasDisability() : b.hasDisability());
    }

    private static String question(ChatProfile p, String field, String lang) {
        return switch (lang) {
            case "te" -> switch (field) {
                case "age" -> "మీ వయస్సు ఎంత?"; case "stateCode" -> "మీ రాష్ట్రం ఏది?";
                case "gender" -> "మీ లింగం? (పురుషుడు / మహిళ / ఇతర)";
                case "occupation" -> "మీరు ఏ పని చేస్తారు?"; default -> "మీ కుటుంబ వార్షిక ఆదాయం ఎంత? (రూపాయల్లో)";
            };
            case "hi" -> switch (field) {
                case "age" -> "आपकी उम्र कितनी है?"; case "stateCode" -> "आप किस राज्य में रहते हैं?";
                case "gender" -> "आपका लिंग क्या है? (पुरुष / महिला / अन्य)";
                case "occupation" -> "आप क्या काम करते हैं?"; default -> "आपकी वार्षिक पारिवारिक आय कितनी है? (रुपयों में)";
            };
            default -> {
                String prefix = p.age() != null ? "Age " + p.age() + " noted. " : "";
                yield prefix + switch (field) {
                    case "age" -> "How old are you?"; case "stateCode" -> "Which state do you live in?";
                    case "gender" -> "What is your gender? (Male / Female / Other)";
                    case "occupation" -> "What do you do for work?";
                    default -> "What is your annual family income in rupees? (e.g. 10 lakh)";
                };
            }
        };
    }
}
