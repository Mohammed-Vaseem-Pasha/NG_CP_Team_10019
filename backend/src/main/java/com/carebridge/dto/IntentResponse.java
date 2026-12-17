package com.carebridge.dto;

/**
 * Structured output of the CareBridge AI Intent Classification Layer.
 */
public class IntentResponse {

    private String detectedLanguage;
    private String detectedText;
    private String intent;
    private String serviceType;
    private String detectedService;
    private String category;
    private double confidence;
    private boolean clarificationRequired;
    private String responseMessage;

    public IntentResponse() {
    }

    public IntentResponse(
            String detectedLanguage,
            String detectedText,
            String intent,
            String serviceType,
            String detectedService,
            String category,
            double confidence,
            boolean clarificationRequired,
            String responseMessage
    ) {
        this.detectedLanguage = detectedLanguage;
        this.detectedText = detectedText;
        this.intent = intent;
        this.serviceType = serviceType;
        this.detectedService = detectedService;
        this.category = category;
        this.confidence = confidence;
        this.clarificationRequired = clarificationRequired;
        this.responseMessage = responseMessage;
    }

    public String getDetectedLanguage() { return detectedLanguage; }
    public void setDetectedLanguage(String detectedLanguage) { this.detectedLanguage = detectedLanguage; }
    public String getDetectedText() { return detectedText; }
    public void setDetectedText(String detectedText) { this.detectedText = detectedText; }
    public String getIntent() { return intent; }
    public void setIntent(String intent) { this.intent = intent; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getDetectedService() { return detectedService; }
    public void setDetectedService(String detectedService) { this.detectedService = detectedService; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public boolean isClarificationRequired() { return clarificationRequired; }
    public void setClarificationRequired(boolean clarificationRequired) { this.clarificationRequired = clarificationRequired; }
    public String getResponseMessage() { return responseMessage; }
    public void setResponseMessage(String responseMessage) { this.responseMessage = responseMessage; }
}
