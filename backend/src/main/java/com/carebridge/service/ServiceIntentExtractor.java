package com.carebridge.service;

import com.carebridge.model.enums.ProviderType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Multilingual service intent extractor for English, Hindi, and Telugu.
 * Pipeline: Voice Input -> Language Understanding -> Problem Extraction -> Exact Service Classification.
 */
@Component
public class ServiceIntentExtractor {

    private static final List<String> COMMON_WORDS_HINDI = List.of(
            "चाहिए मुझे", "चाहिएगा", "मुझे", "चाहिए", "है", "कोई", "मेरी", "करवाना", "हो रहा"
    );

    private static final List<String> COMMON_WORDS_TELUGU = List.of(
            "నాకు", "కావాలి", "అది", "నా"
    );

    private static final List<String> COMMON_WORDS_ENGLISH = List.of(
            "i need", "i want", "please", "need", "needed", "find", "there is a", "there is", "i have a", "i have", "my"
    );

    private static final List<String> HINDI_COMMUNITY_PHRASES = List.of(
            "मुझे मदद चाहिए", "काम के लिए आदमी चाहिए", "काम के लिए आदमी"
    );

    private static final List<ServiceMappingRule> MAPPING_RULES = List.of(
            new ServiceMappingRule(
                    "AC_SERVICE",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "AC Mechanic",
                    "AC",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("ac", "air condition"),
                    List.of(
                            "ac mechanic", "find ac mechanic", "ac technician", "air conditioner mechanic",
                            "air conditioner problem", "ac problem", "ac issue", "ac not cooling", "ac not working",
                            "cooling problem", "not cooling", "split ac", "window ac", "air conditioner", "ac repair", "ac gas", "ac",
                            "एसी ठीक करवाना", "एसी ठीक", "एसी मैकेनिक", "एसी प्रॉब्लम", "एसी खराब", "एसी", "कूलिंग",
                            "ఏసీ మెకానిక్", "ఏసీ సమస్య", "ఏసీ రిపేర్", "ఏసీ"
                    ),
                    "AC repair / cooling issue",
                    "MEDIUM",
                    "Turn off the AC unit from the wall socket to prevent compressor strain."
            ),
            new ServiceMappingRule(
                    "PLUMBING",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Plumber",
                    "Plumbing",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("plumb"),
                    List.of(
                            "find plumber", "water leakage problem", "water leakage", "plumbing problem", "pipe problem",
                            "bathroom leakage", "water problem", "water leak", "tap leaking", "pipe leak",
                            "plumber", "plumbing", "leakage", "leaking", "leak", "pipe", "tap", "bathroom", "toilet", "sink", "drain",
                            "प्लंबर", "पानी लीक", "नल खराब", "पाइप", "पानी लीकेज", "पानी की समस्या",
                            "ప్లంబర్", "నీటి లీకేజ్", "పైపు", "నీళ్ళు"
                    ),
                    "Water leakage / plumbing problem",
                    "MEDIUM",
                    "Shut off the nearest angle valve or main water supply if leakage is active."
            ),
            new ServiceMappingRule(
                    "ELECTRICIAN",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Electrician",
                    "Electrical",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("electric"),
                    List.of(
                            "find electrician", "electric mechanic", "electrical mechanic", "electricity problem", "electric problem",
                            "electrical problem", "power problem", "wiring problem", "short circuit", "light problem", "fan is not working", "fan not working", "fan",
                            "electrician", "electricity", "electrical", "electric", "wiring", "power", "fuse", "mcb", "spark", "switchboard",
                            "इलेक्ट्रीशियन", "इलेक्ट्रिशियन", "बिजली की समस्या", "करंट की समस्या", "बिजली", "करंट",
                            "ఎలక్ట్రిషన్", "ఎలక్ట్రీషియన్", "కరెంట్ సమస్య", "కరెంట్"
                    ),
                    "Electricity / electrical fault problem",
                    "HIGH",
                    "Switch off the main MCB breaker if you notice sparks or a burning smell."
            ),
            new ServiceMappingRule(
                    "VEHICLE_EMERGENCY",
                    "VEHICLE_SERVICE",
                    "VEHICLE_EMERGENCY",
                    "Vehicle Repair",
                    "Mechanic",
                    ProviderType.VEHICLE_MECHANIC,
                    List.of("mechanic"),
                    List.of(
                            "find bike mechanic", "mechanic bike problem", "bike mechanic", "bike problem", "bike stopped", "bike repair",
                            "bike breakdown", "bike not starting", "bike puncture", "scooter problem",
                            "car mechanic", "car problem", "car repair", "car breakdown", "vehicle emergency", "vehicle breakdown", "vehicle problem",
                            "flat tyre", "flat tire", "puncture", "battery problem", "battery issue", "fuel delivery", "fuel", "tow my vehicle", "towing", "tow", "breakdown",
                            "bike", "car", "scooter", "motorcycle", "mechanic",
                            "गाड़ी खराब हो गई", "गाड़ी खराब", "बाइक खराब हो गई", "बाइक खराब", "बाइक प्रॉब्लम", "मैकेनिक चाहिए", "मैकेनिक", "बाइक", "कार",
                            "కారు పాడైంది", "బైక్ పాడైంది", "బైక్ సమస్య", "మెకానిక్ కావాలి", "మెకానిక్", "బైక్", "కారు", "కార్"
                    ),
                    "Vehicle breakdown / mechanic problem",
                    "HIGH",
                    "Move your vehicle to a safe road shoulder and turn on hazard lights."
            ),
            new ServiceMappingRule(
                    "COMMUNITY_HELPER",
                    "COMMUNITY_SERVICE",
                    "COMMUNITY_HELPER",
                    "Community Helper",
                    "Helper",
                    ProviderType.COMMUNITY_HELPER,
                    List.of("helper", "community"),
                    List.of(
                            "community helper", "someone for work", "helper", "elder", "grocery", "medicine",
                            "काम के लिए आदमी", "मदद", "बुजुर्ग", "किराना", "दवाई",
                            "హెల్పర్", "పనికి సహాయం", "ఇంటి పని", "కిరాణా", "మందులు", "వృద్ధులు"
                    ),
                    "Community helper / local assistance",
                    "MEDIUM",
                    "A verified nearby community helper can assist with errands or household work."
            ),
            new ServiceMappingRule(
                    "APPLIANCE_REPAIR",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Appliance Repair",
                    "Appliance",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("appliance"),
                    List.of("appliance problem", "appliance", "fridge", "refrigerator", "washing machine", "microwave", "geyser", "फ्रिज", "वाशिंग मशीन", "ఫ్రిడ్జ్", "వాషింగ్ మెషిన్"),
                    "Home appliance problem",
                    "MEDIUM",
                    "Unplug the appliance until a verified technician inspects it."
            ),
            new ServiceMappingRule(
                    "CLEANING",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Cleaning",
                    "Clean",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("clean"),
                    List.of("cleaning", "deep clean", "house clean", "सफाई", "क्लीनिंग", "శుభ్రం", "క్లీనింగ్"),
                    "Home cleaning service",
                    "LOW",
                    "Our verified cleaning team brings eco-safe supplies."
            ),
            new ServiceMappingRule(
                    "RENOVATION",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Renovation",
                    "Renovat",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("renovat"),
                    List.of("renovation", "carpenter", "painting", "पेंटिंग", "कारपेंटर", "పెయింటింగ్", "కార్పెంటర్"),
                    "Home renovation / carpentry / painting",
                    "LOW",
                    "Share room measurements or photos for an accurate quote."
            ),
            new ServiceMappingRule(
                    "HOME_SERVICES",
                    "HOME_SERVICE",
                    "SERVICE_REQUEST",
                    "Home Services",
                    "",
                    ProviderType.HOME_TECHNICIAN,
                    List.of("plumb", "electric", "ac", "appliance", "clean", "renovat"),
                    List.of("home services", "home service", "home repair"),
                    "General home service request",
                    "LOW",
                    "Browse verified home technicians near your location."
            )
    );

    public String removeCommonWords(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String padded = " " + rawText.trim() + " ";

        for (String phrase : COMMON_WORDS_HINDI) {
            padded = padded.replace(" " + phrase + " ", " ");
        }
        for (String phrase : COMMON_WORDS_TELUGU) {
            padded = padded.replace(" " + phrase + " ", " ");
        }
        for (String phrase : COMMON_WORDS_ENGLISH) {
            padded = padded.replaceAll("(?i)\\b" + Pattern.quote(phrase) + "\\b", " ");
        }

        return padded.replaceAll("\\s+", " ").trim();
    }

    public ExtractionResult extract(String rawText) {
        String raw = rawText != null ? rawText.trim() : "";
        String cleanedText = removeCommonWords(raw);
        if (raw.isBlank()) {
            return new ExtractionResult(cleanedText, null, null, null, 0.15);
        }

        String lowerCleaned = cleanedText.toLowerCase();
        String lowerRaw = raw.toLowerCase();

        for (String phrase : HINDI_COMMUNITY_PHRASES) {
            if (lowerRaw.contains(phrase)) {
                ServiceMappingRule helperRule = findRuleByService("COMMUNITY_HELPER");
                return new ExtractionResult(cleanedText, phrase, helperRule, "Community Helper", 0.94);
            }
        }

        if ("हेल्प".equals(lowerCleaned) || "help".equals(lowerCleaned) || "సహాయం".equals(lowerCleaned)) {
            return new ExtractionResult(cleanedText, null, null, null, 0.30);
        }

        boolean hasVehicleTerm = containsAny(lowerRaw, "bike", "scooter", "motorcycle", "बाइक", "బైక్", "गाड़ी", "कार", "కారు", "కార్")
                || Pattern.compile("(?i)(?<![a-z])car(?![a-z])").matcher(lowerRaw).find();
        boolean isAcMechanicQuery = (lowerRaw.contains("ac") || lowerRaw.contains("एसी") || lowerRaw.contains("ఏసీ"))
                && !hasVehicleTerm;
        boolean isElectricMechanicQuery = (lowerRaw.contains("electric mechanic") || lowerRaw.contains("electrical mechanic"))
                && !hasVehicleTerm;

        ServiceMappingRule bestRule = null;
        String bestKeyword = null;
        int bestScore = 0;

        for (ServiceMappingRule rule : MAPPING_RULES) {
            if ("VEHICLE_EMERGENCY".equals(rule.detectedService) && (isAcMechanicQuery || isElectricMechanicQuery)) {
                continue;
            }

            int longestMatch = 0;
            String ruleKeyword = null;
            int hitCount = 0;

            for (String keyword : rule.keywords) {
                if (matchesKeyword(lowerCleaned, keyword) || matchesKeyword(lowerRaw, keyword)) {
                    hitCount++;
                    if (keyword.length() > longestMatch) {
                        longestMatch = keyword.length();
                        ruleKeyword = keyword;
                    }
                }
            }

            if (hitCount > 0) {
                int compositeScore = (longestMatch * 10) + hitCount;
                if (compositeScore > bestScore) {
                    bestScore = compositeScore;
                    bestRule = rule;
                    bestKeyword = ruleKeyword;
                }
            }
        }

        if (bestRule == null) {
            return new ExtractionResult(cleanedText, null, null, null, 0.25);
        }

        String refinedServiceLabel = resolveSpecificServiceLabel(bestRule, lowerRaw);
        double confidence = Math.min(0.98, 0.90 + (bestKeyword.length() > 6 ? 0.05 : 0.03));
        return new ExtractionResult(cleanedText, bestKeyword, bestRule, refinedServiceLabel, confidence);
    }

    private String resolveSpecificServiceLabel(ServiceMappingRule rule, String lowerRaw) {
        if ("AC_SERVICE".equals(rule.detectedService)) {
            if (lowerRaw.contains("mechanic") || lowerRaw.contains("मैकेनिक") || lowerRaw.contains("మెకానిక్")) {
                return "AC Mechanic";
            }
            return "AC Repair";
        }
        if ("VEHICLE_EMERGENCY".equals(rule.detectedService)) {
            if (containsAny(lowerRaw, "bike", "scooter", "motorcycle", "बाइक", "బైక్")) {
                return "Bike Mechanic";
            }
            if (Pattern.compile("(?i)(?<![a-z])car(?![a-z])").matcher(lowerRaw).find()
                    || containsAny(lowerRaw, "कार", "కారు", "కార్")) {
                return "Car Mechanic";
            }
            return "Vehicle Repair";
        }
        return rule.defaultServiceLabel;
    }

    private ServiceMappingRule findRuleByService(String detectedService) {
        return MAPPING_RULES.stream()
                .filter(r -> r.detectedService.equals(detectedService))
                .findFirst()
                .orElse(null);
    }

    private boolean matchesKeyword(String text, String keyword) {
        String kwLower = keyword.toLowerCase();
        if (kwLower.matches("^[a-z]{1,3}$")) {
            return Pattern.compile("(?i)(?<![a-z])" + Pattern.quote(kwLower) + "(?![a-z])")
                    .matcher(text)
                    .find();
        }
        return text.contains(kwLower);
    }

    private boolean containsAny(String text, String... tokens) {
        for (String t : tokens) {
            if (text.contains(t)) return true;
        }
        return false;
    }

    public static class ExtractionResult {
        private final String detectedText;
        private final String matchedKeyword;
        private final ServiceMappingRule rule;
        private final String specificServiceLabel;
        private final double confidence;

        public ExtractionResult(
                String detectedText,
                String matchedKeyword,
                ServiceMappingRule rule,
                String specificServiceLabel,
                double confidence
        ) {
            this.detectedText = detectedText;
            this.matchedKeyword = matchedKeyword;
            this.rule = rule;
            this.specificServiceLabel = specificServiceLabel;
            this.confidence = confidence;
        }

        public String getDetectedText() { return detectedText; }
        public String getMatchedKeyword() { return matchedKeyword; }
        public ServiceMappingRule getRule() { return rule; }
        public String getSpecificServiceLabel() { return specificServiceLabel; }
        public double getConfidence() { return confidence; }
        public boolean hasServiceMatch() { return rule != null; }
    }

    public static class ServiceMappingRule {
        private final String detectedService;
        private final String category;
        private final String intent;
        private final String defaultServiceLabel;
        private final String matchingQuery;
        private final ProviderType requiredProviderType;
        private final List<String> strictCategoryTokens;
        private final List<String> keywords;
        private final String detectedProblem;
        private final String urgency;
        private final String advice;

        public ServiceMappingRule(
                String detectedService,
                String category,
                String intent,
                String defaultServiceLabel,
                String matchingQuery,
                ProviderType requiredProviderType,
                List<String> strictCategoryTokens,
                List<String> keywords,
                String detectedProblem,
                String urgency,
                String advice
        ) {
            this.detectedService = detectedService;
            this.category = category;
            this.intent = intent;
            this.defaultServiceLabel = defaultServiceLabel;
            this.matchingQuery = matchingQuery;
            this.requiredProviderType = requiredProviderType;
            this.strictCategoryTokens = strictCategoryTokens;
            this.keywords = keywords;
            this.detectedProblem = detectedProblem;
            this.urgency = urgency;
            this.advice = advice;
        }

        public String getDetectedService() { return detectedService; }
        public String getCategory() { return category; }
        public String getIntent() { return intent; }
        public String getDefaultServiceLabel() { return defaultServiceLabel; }
        public String getMatchingQuery() { return matchingQuery; }
        public ProviderType getRequiredProviderType() { return requiredProviderType; }
        public List<String> getStrictCategoryTokens() { return strictCategoryTokens; }
        public List<String> getKeywords() { return keywords; }
        public String getDetectedProblem() { return detectedProblem; }
        public String getUrgency() { return urgency; }
        public String getAdvice() { return advice; }
    }
}
