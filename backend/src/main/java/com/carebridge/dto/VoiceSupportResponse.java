package com.carebridge.dto;

import java.util.List;

/**
 * Structured AI Voice Support diagnosis + intent classification + debug metadata + strictly matched providers.
 */
public class VoiceSupportResponse {

    private String originalInput;
    private String detectedText;
    private String detectedService;
    private String detectedLanguage;
    private String intent;
    private double confidence;
    private boolean clarificationRequired;
    private String responseMessage;
    private String detectedProblem;
    private String category;
    private String requiredService;
    private String urgency;
    private String aiAdvice;
    private Long savedRequestId;
    private Long savedRequestNumber;
    private String savedRequestCode;
    private IntentResponse intentDetails;
    private List<MatchedProviderResponse> nearbyProviders;
    private boolean travelRequest;
    private boolean travelBlocked;
    private boolean usingCurrentLocationPickup;
    private String travelSubType;
    private TravelRoutePreviewResponse travelRoute;
    private boolean locationConfirmationRequired;
    private String originalPickupLocation;
    private String correctedPickupLocation;
    private boolean pickupCorrected;
    private String originalDestinationLocation;
    private String correctedDestinationLocation;
    private boolean destinationCorrected;
    private String originalServiceLocation;
    private String correctedServiceLocation;
    private boolean serviceLocationCorrected;
    private String locationConfirmationPrompt;

    public String getOriginalInput() { return originalInput; }
    public void setOriginalInput(String originalInput) { this.originalInput = originalInput; }
    public String getDetectedText() { return detectedText; }
    public void setDetectedText(String detectedText) { this.detectedText = detectedText; }
    public String getDetectedService() { return detectedService; }
    public void setDetectedService(String detectedService) { this.detectedService = detectedService; }
    public String getDetectedLanguage() { return detectedLanguage; }
    public void setDetectedLanguage(String detectedLanguage) { this.detectedLanguage = detectedLanguage; }
    public String getIntent() { return intent; }
    public void setIntent(String intent) { this.intent = intent; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public boolean isClarificationRequired() { return clarificationRequired; }
    public void setClarificationRequired(boolean clarificationRequired) { this.clarificationRequired = clarificationRequired; }
    public String getResponseMessage() { return responseMessage; }
    public void setResponseMessage(String responseMessage) { this.responseMessage = responseMessage; }
    public String getDetectedProblem() { return detectedProblem; }
    public void setDetectedProblem(String detectedProblem) { this.detectedProblem = detectedProblem; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getRequiredService() { return requiredService; }
    public void setRequiredService(String requiredService) { this.requiredService = requiredService; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public String getAiAdvice() { return aiAdvice; }
    public void setAiAdvice(String aiAdvice) { this.aiAdvice = aiAdvice; }
    public Long getSavedRequestId() { return savedRequestId; }
    public void setSavedRequestId(Long savedRequestId) { this.savedRequestId = savedRequestId; }
    public Long getSavedRequestNumber() { return savedRequestNumber; }
    public void setSavedRequestNumber(Long savedRequestNumber) { this.savedRequestNumber = savedRequestNumber; }
    public String getSavedRequestCode() { return savedRequestCode; }
    public void setSavedRequestCode(String savedRequestCode) { this.savedRequestCode = savedRequestCode; }
    public IntentResponse getIntentDetails() { return intentDetails; }
    public void setIntentDetails(IntentResponse intentDetails) { this.intentDetails = intentDetails; }
    public List<MatchedProviderResponse> getNearbyProviders() { return nearbyProviders; }
    public void setNearbyProviders(List<MatchedProviderResponse> nearbyProviders) { this.nearbyProviders = nearbyProviders; }
    public boolean isTravelRequest() { return travelRequest; }
    public void setTravelRequest(boolean travelRequest) { this.travelRequest = travelRequest; }
    public boolean isTravelBlocked() { return travelBlocked; }
    public void setTravelBlocked(boolean travelBlocked) { this.travelBlocked = travelBlocked; }
    public boolean isUsingCurrentLocationPickup() { return usingCurrentLocationPickup; }
    public void setUsingCurrentLocationPickup(boolean usingCurrentLocationPickup) { this.usingCurrentLocationPickup = usingCurrentLocationPickup; }
    public String getTravelSubType() { return travelSubType; }
    public void setTravelSubType(String travelSubType) { this.travelSubType = travelSubType; }
    public TravelRoutePreviewResponse getTravelRoute() { return travelRoute; }
    public void setTravelRoute(TravelRoutePreviewResponse travelRoute) { this.travelRoute = travelRoute; }
    public boolean isLocationConfirmationRequired() { return locationConfirmationRequired; }
    public void setLocationConfirmationRequired(boolean locationConfirmationRequired) { this.locationConfirmationRequired = locationConfirmationRequired; }
    public String getOriginalPickupLocation() { return originalPickupLocation; }
    public void setOriginalPickupLocation(String originalPickupLocation) { this.originalPickupLocation = originalPickupLocation; }
    public String getCorrectedPickupLocation() { return correctedPickupLocation; }
    public void setCorrectedPickupLocation(String correctedPickupLocation) { this.correctedPickupLocation = correctedPickupLocation; }
    public boolean isPickupCorrected() { return pickupCorrected; }
    public void setPickupCorrected(boolean pickupCorrected) { this.pickupCorrected = pickupCorrected; }
    public String getOriginalDestinationLocation() { return originalDestinationLocation; }
    public void setOriginalDestinationLocation(String originalDestinationLocation) { this.originalDestinationLocation = originalDestinationLocation; }
    public String getCorrectedDestinationLocation() { return correctedDestinationLocation; }
    public void setCorrectedDestinationLocation(String correctedDestinationLocation) { this.correctedDestinationLocation = correctedDestinationLocation; }
    public boolean isDestinationCorrected() { return destinationCorrected; }
    public void setDestinationCorrected(boolean destinationCorrected) { this.destinationCorrected = destinationCorrected; }
    public String getOriginalServiceLocation() { return originalServiceLocation; }
    public void setOriginalServiceLocation(String originalServiceLocation) { this.originalServiceLocation = originalServiceLocation; }
    public String getCorrectedServiceLocation() { return correctedServiceLocation; }
    public void setCorrectedServiceLocation(String correctedServiceLocation) { this.correctedServiceLocation = correctedServiceLocation; }
    public boolean isServiceLocationCorrected() { return serviceLocationCorrected; }
    public void setServiceLocationCorrected(boolean serviceLocationCorrected) { this.serviceLocationCorrected = serviceLocationCorrected; }
    public String getLocationConfirmationPrompt() { return locationConfirmationPrompt; }
    public void setLocationConfirmationPrompt(String locationConfirmationPrompt) { this.locationConfirmationPrompt = locationConfirmationPrompt; }
}
