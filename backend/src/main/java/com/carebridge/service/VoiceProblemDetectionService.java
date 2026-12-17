package com.carebridge.service;

import com.carebridge.dto.IntentResponse;
import com.carebridge.dto.MatchedProviderResponse;
import com.carebridge.dto.TravelRoutePreviewResponse;
import com.carebridge.dto.TravelRouteRequest;
import com.carebridge.dto.VoiceSupportRequest;
import com.carebridge.dto.VoiceSupportResponse;
import com.carebridge.model.ServiceRequest;
import com.carebridge.repository.ServiceRequestRepository;
import com.carebridge.util.BookingCodeFormatter;
import com.carebridge.service.AiIntentClassificationService.ClassificationResult;
import com.carebridge.service.AiTravelIntentService.TravelExtraction;
import com.carebridge.service.FuzzyLocationCorrectionService.LocationCorrectionResult;
import com.carebridge.service.ServiceIntentExtractor.ServiceMappingRule;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * CareBridge AI Voice Support problem & Warangal travel detection service.
 * Flow: Voice Input -> Language Understanding -> Travel or Service Classification ->
 * Warangal Validation / Strict Provider Filtering -> Response.
 */
@Service
public class VoiceProblemDetectionService {

    private final AiIntentClassificationService intentClassificationService;
    private final AiTravelIntentService travelIntentService;
    private final FuzzyLocationCorrectionService locationCorrectionService;
    private final TravelService travelService;
    private final ServiceMatchingService matchingService;
    private final ServiceRequestRepository serviceRequestRepository;

    public VoiceProblemDetectionService(
            AiIntentClassificationService intentClassificationService,
            AiTravelIntentService travelIntentService,
            FuzzyLocationCorrectionService locationCorrectionService,
            TravelService travelService,
            ServiceMatchingService matchingService,
            ServiceRequestRepository serviceRequestRepository
    ) {
        this.intentClassificationService = intentClassificationService;
        this.travelIntentService = travelIntentService;
        this.locationCorrectionService = locationCorrectionService;
        this.travelService = travelService;
        this.matchingService = matchingService;
        this.serviceRequestRepository = serviceRequestRepository;
    }

    public IntentResponse classifyIntent(String spokenText) {
        Optional<TravelExtraction> travelOpt = travelIntentService.tryExtractTravel(spokenText, "");
        if (travelOpt.isPresent()) {
            TravelExtraction t = travelOpt.get();
            String lang = intentClassificationService.detectLanguage(spokenText);
            return new IntentResponse(
                    lang,
                    spokenText,
                    "TRAVEL_BOOKING",
                    t.getVehicleType().name(),
                    t.getTravelSubType(),
                    "TRAVEL",
                    0.95,
                    false,
                    t.getVehicleType().name().replace("_", " ") + " travel booking ready"
            );
        }
        return intentClassificationService.classify(spokenText).getIntentResponse();
    }

    @Transactional
    public VoiceSupportResponse analyzeAndRecommend(VoiceSupportRequest request) {
        String text = request.getSpokenText() != null ? request.getSpokenText().trim() : "";
        String language = intentClassificationService.detectLanguage(text);

        // 1. Check if input is a travel booking request (AUTO / BIKE_TAXI / CAB)
        Optional<TravelExtraction> travelOpt = travelIntentService.tryExtractTravel(text, request.getLocation());
        if (travelOpt.isPresent()) {
            return handleTravelVoiceRequest(text, language, travelOpt.get(), request);
        }

        // 2. Otherwise execute Service Problem Classification & Strict Provider Matching
        ClassificationResult classification = intentClassificationService.classify(text);
        IntentResponse intent = classification.getIntentResponse();
        ServiceMappingRule rule = classification.getMatchedRule();

        VoiceSupportResponse response = new VoiceSupportResponse();
        response.setOriginalInput(text);
        response.setDetectedText(intent.getDetectedText());
        response.setDetectedService(intent.getDetectedService());
        response.setDetectedLanguage(intent.getDetectedLanguage());
        response.setIntent(intent.getIntent());
        response.setConfidence(intent.getConfidence());
        response.setClarificationRequired(intent.isClarificationRequired());
        response.setResponseMessage(intent.getResponseMessage());
        response.setIntentDetails(intent);
        response.setAiAdvice(classification.getAdvice());
        response.setTravelRequest(false);

        if (intent.isClarificationRequired() || rule == null) {
            response.setDetectedProblem("No specific service detected");
            response.setCategory("UNKNOWN");
            response.setRequiredService("Clarification Needed");
            response.setUrgency("LOW");
            response.setSavedRequestId(null);
            response.setNearbyProviders(Collections.emptyList());
            return response;
        }

        String rawLoc = request.getLocation() != null && !request.getLocation().isBlank()
                ? request.getLocation().trim()
                : "Warangal, Telangana, India";
        LocationCorrectionResult serviceLocFix = locationCorrectionService.correctLocation(rawLoc);
        String userLoc = !serviceLocFix.correctedLocation().isBlank()
                ? serviceLocFix.correctedLocation()
                : rawLoc;

        if (serviceLocFix.wasCorrected()) {
            response.setServiceLocationCorrected(true);
            response.setOriginalServiceLocation(rawLoc);
            response.setCorrectedServiceLocation(userLoc);
            response.setLocationConfirmationRequired(true);
            response.setLocationConfirmationPrompt("Did you mean: " + userLoc + ", Warangal?");
        }

        List<MatchedProviderResponse> candidates = matchingService.findMatchingProviders(
                rule.getMatchingQuery(),
                userLoc,
                request.getLatitude(),
                request.getLongitude(),
                true
        );

        List<MatchedProviderResponse> strictProviders = filterStrictlyByService(
                candidates,
                rule,
                classification.getServiceLabel(),
                text
        );

        Long savedRequestId = null;
        Long savedRequestNumber = null;
        String savedRequestCode = null;
        if (request.getUserId() != null) {
            ServiceRequest sr = new ServiceRequest();
            sr.setUserId(request.getUserId());
            sr.setCategory(rule.getCategory());
            sr.setServiceType(classification.getServiceLabel());
            sr.setDescription(text);
            sr.setLocation(userLoc);
            sr.setLatitude(request.getLatitude());
            sr.setLongitude(request.getLongitude());
            sr.setSource("VOICE_AI");
            sr.setStatus("OPEN");

            List<ServiceRequest> voiceRequests = serviceRequestRepository.findAll().stream()
                    .filter(existing -> "VOICE_AI".equalsIgnoreCase(existing.getSource()))
                    .collect(Collectors.toList());
            long maxVoice = voiceRequests.stream()
                    .mapToLong(existing -> existing.getBookingNumber() != null ? existing.getBookingNumber() : 0L)
                    .max()
                    .orElse(0L);
            long aiSeq = Math.max(maxVoice, voiceRequests.size()) + 1;
            String aiCode = BookingCodeFormatter.format("AI", aiSeq);
            sr.setBookingNumber(aiSeq);
            sr.setBookingCode(aiCode);

            ServiceRequest savedSr = serviceRequestRepository.save(sr);
            savedRequestId = savedSr.getId();
            savedRequestNumber = savedSr.getBookingNumber();
            savedRequestCode = savedSr.getBookingCode();
        }

        response.setDetectedProblem(rule.getDetectedProblem());
        response.setCategory(rule.getCategory());
        response.setRequiredService(classification.getServiceLabel());
        response.setUrgency(rule.getUrgency());
        response.setSavedRequestId(savedRequestId);
        response.setSavedRequestNumber(savedRequestNumber);
        response.setSavedRequestCode(savedRequestCode);
        response.setNearbyProviders(strictProviders);
        return response;
    }

    private VoiceSupportResponse handleTravelVoiceRequest(
            String text,
            String language,
            TravelExtraction extraction,
            VoiceSupportRequest request
    ) {
        VoiceSupportResponse response = new VoiceSupportResponse();
        response.setOriginalInput(text);
        response.setDetectedText(
                (extraction.getPickupLocation() != null ? extraction.getPickupLocation() : "")
                        + " -> "
                        + (extraction.getDestinationLocation() != null ? extraction.getDestinationLocation() : "")
        );
        response.setDetectedService(extraction.getTravelSubType());
        response.setDetectedLanguage(language);
        response.setIntent(extraction.getIntent());
        response.setConfidence(0.95);
        response.setTravelRequest(true);
        response.setTravelSubType(extraction.getTravelSubType());
        response.setCategory("TRAVEL");
        response.setRequiredService(extraction.getVehicleType().name());
        response.setNearbyProviders(Collections.emptyList());

        boolean gpsAvailable = request.isUsingCurrentLocationGps()
                && request.getLatitude() != null
                && request.getLongitude() != null;

        if (extraction.isSourceFromCurrentLocation() && !gpsAvailable
                && (extraction.getPickupLocation() == null || extraction.getPickupLocation().isBlank())) {
            response.setClarificationRequired(true);
            response.setTravelBlocked(false);
            response.setDetectedProblem("Current location unavailable");
            response.setUrgency("LOW");
            response.setResponseMessage("Unable to access your current location. Please enter your pickup location manually.");
            response.setAiAdvice("Allow browser GPS access or speak both source and destination.");
            return response;
        }

        if (extraction.getPickupLocation() == null || extraction.getPickupLocation().isBlank()
                || extraction.getDestinationLocation() == null || extraction.getDestinationLocation().isBlank()) {
            response.setClarificationRequired(true);
            response.setTravelBlocked(false);
            response.setDetectedProblem("Pickup or destination not specified");
            response.setUrgency("LOW");
            response.setResponseMessage("Please specify pickup and destination. Example: Book a cab from Hanamkonda to Warangal Railway Station.");
            response.setAiAdvice("Use the travel map form or speak both source and destination.");
            return response;
        }

        TravelRouteRequest routeReq = new TravelRouteRequest();
        routeReq.setPickupLocation(extraction.getPickupLocation());
        routeReq.setDestinationLocation(extraction.getDestinationLocation());
        routeReq.setVehicleType(extraction.getVehicleType());
        routeReq.setLanguage(language);
        if (extraction.isSourceFromCurrentLocation() && gpsAvailable) {
            routeReq.setPickupLatitude(request.getLatitude());
            routeReq.setPickupLongitude(request.getLongitude());
        }

        TravelRoutePreviewResponse routePreview = travelService.previewRoute(routeReq);

        response.setClarificationRequired(false);
        response.setTravelBlocked(false);
        response.setUsingCurrentLocationPickup(extraction.isSourceFromCurrentLocation());
        response.setTravelRoute(routePreview);
        response.setOriginalPickupLocation(extraction.getRawPickupLocation());
        response.setCorrectedPickupLocation(extraction.getPickupLocation());
        response.setPickupCorrected(extraction.isPickupCorrected());
        response.setOriginalDestinationLocation(extraction.getRawDestinationLocation());
        response.setCorrectedDestinationLocation(extraction.getDestinationLocation());
        response.setDestinationCorrected(extraction.isDestinationCorrected());

        if (extraction.isPickupCorrected() || extraction.isDestinationCorrected()) {
            response.setLocationConfirmationRequired(true);
            if (extraction.isPickupCorrected() && extraction.isDestinationCorrected()) {
                response.setLocationConfirmationPrompt(
                        extraction.getPickupLocation() + ", Warangal → " + extraction.getDestinationLocation() + ", Warangal?"
                );
            } else if (extraction.isPickupCorrected()) {
                response.setLocationConfirmationPrompt(extraction.getPickupLocation() + ", Warangal?");
            } else {
                response.setLocationConfirmationPrompt(extraction.getDestinationLocation() + ", Warangal?");
            }
        }
        response.setDetectedProblem(
                "Trip from " + routePreview.getPickupLocation() + " to " + routePreview.getDestinationLocation()
        );
        response.setUrgency("MEDIUM");
        response.setResponseMessage(
                extraction.getVehicleType().name().replace("_", " ") + " route ready"
        );
        response.setAiAdvice(
                "Distance: " + routePreview.getDistance() + " • Est. Time: "
                        + routePreview.getEstimatedTime() + " • Est. Fare: Rs. "
                        + Math.round(routePreview.getEstimatedFare())
        );
        return response;
    }

    private List<MatchedProviderResponse> filterStrictlyByService(
            List<MatchedProviderResponse> candidates,
            ServiceMappingRule rule,
            String serviceLabel,
            String rawText
    ) {
        String lowerText = rawText != null ? rawText.toLowerCase() : "";

        return candidates.stream()
                .filter(p -> p.getProviderType() == rule.getRequiredProviderType())
                .filter(p -> {
                    String cat = p.getServiceCategory() != null ? p.getServiceCategory().toLowerCase() : "";

                    if ("VEHICLE_EMERGENCY".equals(rule.getDetectedService())) {
                        if ("Bike Mechanic".equals(serviceLabel)
                                || containsAny(lowerText, "bike", "scooter", "motorcycle", "बाइक", "బైక్")) {
                            return cat.contains("bike");
                        }
                        if ("Car Mechanic".equals(serviceLabel)
                                || Pattern.compile("(?i)(?<![a-z])car(?![a-z])").matcher(lowerText).find()
                                || containsAny(lowerText, "कार", "కారు", "కార్")) {
                            return cat.contains("car");
                        }
                        return cat.contains("mechanic");
                    }

                    if ("AC_SERVICE".equals(rule.getDetectedService())) {
                        return Pattern.compile("(?i)(?<![a-z])ac(?![a-z])").matcher(cat).find()
                                || cat.contains("air condition");
                    }

                    return rule.getStrictCategoryTokens().stream()
                            .anyMatch(token -> cat.contains(token.toLowerCase()));
                })
                .collect(Collectors.toList());
    }

    private boolean containsAny(String text, String... tokens) {
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
