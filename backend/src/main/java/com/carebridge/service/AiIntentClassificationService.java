package com.carebridge.service;

import com.carebridge.dto.IntentResponse;
import com.carebridge.service.ServiceIntentExtractor.ExtractionResult;
import com.carebridge.service.ServiceIntentExtractor.ServiceMappingRule;
import org.springframework.stereotype.Service;

/**
 * AI Intent Classification Layer for CareBridge Voice Assistant.
 * Understands English, Hindi, and Telugu inputs while always keeping UI suggestion responses in English.
 */
@Service
public class AiIntentClassificationService {

    public static final double CONFIDENCE_THRESHOLD = 0.60;

    private final ServiceIntentExtractor intentExtractor;

    public AiIntentClassificationService(ServiceIntentExtractor intentExtractor) {
        this.intentExtractor = intentExtractor;
    }

    /**
     * Classifies raw voice/text input into detectedLanguage, intent, and exact serviceType.
     * Response suggestions are returned in clear English regardless of input language.
     */
    public ClassificationResult classify(String rawInput) {
        String text = rawInput != null ? rawInput.trim() : "";
        String language = detectLanguage(text);

        ExtractionResult extraction = intentExtractor.extract(text);
        if (extraction.hasServiceMatch() && extraction.getConfidence() >= CONFIDENCE_THRESHOLD) {
            ServiceMappingRule rule = extraction.getRule();
            String serviceLabel = extraction.getSpecificServiceLabel();
            String message = serviceLabel + " found";

            IntentResponse intentResponse = new IntentResponse(
                    language,
                    extraction.getDetectedText(),
                    rule.getIntent(),
                    serviceLabel,
                    rule.getDetectedService(),
                    rule.getCategory(),
                    extraction.getConfidence(),
                    false,
                    message
            );
            return new ClassificationResult(intentResponse, rule, serviceLabel, rule.getAdvice());
        }

        String clarificationMessage = "Please tell me what help you need. Example: Find AC Mechanic, Find Bike Mechanic, Find Plumber, Find Electrician.";
        IntentResponse clarification = new IntentResponse(
                language,
                extraction.getDetectedText(),
                "GENERAL_HELP",
                "NONE",
                "NONE",
                "UNKNOWN",
                extraction.getConfidence(),
                true,
                clarificationMessage
        );
        return new ClassificationResult(
                clarification,
                null,
                "NONE",
                "Try saying: Find AC Mechanic, Find Bike Mechanic, Find Plumber, or Find Electrician."
        );
    }

    /**
     * Detects whether user input is Hindi, Telugu, or English using script Unicode ranges.
     */
    public String detectLanguage(String text) {
        if (text == null || text.isBlank()) {
            return "English";
        }
        int devanagariCount = 0;
        int teluguCount = 0;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '\u0900' && ch <= '\u097F') {
                devanagariCount++;
            } else if (ch >= '\u0C00' && ch <= '\u0C7F') {
                teluguCount++;
            }
        }

        if (devanagariCount > 0 && devanagariCount >= teluguCount) {
            return "Hindi";
        }
        if (teluguCount > 0) {
            return "Telugu";
        }
        return "English";
    }

    public static class ClassificationResult {
        private final IntentResponse intentResponse;
        private final ServiceMappingRule matchedRule;
        private final String serviceLabel;
        private final String advice;

        public ClassificationResult(
                IntentResponse intentResponse,
                ServiceMappingRule matchedRule,
                String serviceLabel,
                String advice
        ) {
            this.intentResponse = intentResponse;
            this.matchedRule = matchedRule;
            this.serviceLabel = serviceLabel;
            this.advice = advice;
        }

        public IntentResponse getIntentResponse() { return intentResponse; }
        public ServiceMappingRule getMatchedRule() { return matchedRule; }
        public String getServiceLabel() { return serviceLabel; }
        public String getAdvice() { return advice; }
    }
}
