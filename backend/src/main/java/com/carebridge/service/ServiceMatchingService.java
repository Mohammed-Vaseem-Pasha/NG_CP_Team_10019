package com.carebridge.service;

import com.carebridge.dto.MatchedProviderResponse;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.repository.ServiceProviderRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Smart Service Matching Engine.
 * Matches users with verified, available providers based on service category,
 * geographic proximity (Haversine distance + text fallback), availability, and rating.
 */
@Service
public class ServiceMatchingService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final ServiceProviderRepository providerRepository;

    public ServiceMatchingService(ServiceProviderRepository providerRepository) {
        this.providerRepository = providerRepository;
    }

    private static final List<String> ALLOWED_WARANGAL_AREAS = List.of(
            "warangal", "hanamkonda", "kazipet", "subedari", "bollikunta",
            "nakkalagutta", "hunter road", "madikonda", "balasamudram",
            "kothawada", "lashkar bazaar"
    );

    private static final List<String> BLOCKED_EXTERNAL_CITIES = List.of(
            "bengaluru", "bangalore", "hyderabad", "secunderabad", "indiranagar",
            "koramangala", "madhapur", "gachibowli", "mumbai", "delhi",
            "chennai", "pune", "kolkata", "noida", "gurgaon"
    );

    /**
     * Finds and ranks nearby Warangal-district service providers for a requested service category and GPS/text location.
     */
    public List<MatchedProviderResponse> findMatchingProviders(
            String serviceCategory,
            String userLocation,
            Double userLat,
            Double userLng,
            boolean onlyAvailable
    ) {
        List<ServiceProvider> candidates = providerRepository.searchProviders(
                normalizeCategoryQuery(serviceCategory),
                onlyAvailable
        );

        // If exact category filter returns nothing, fall back to available verified providers
        if (candidates.isEmpty()) {
            candidates = onlyAvailable
                    ? providerRepository.findByAvailability(ProviderAvailability.ONLINE)
                    : providerRepository.findAll();
        }

        return candidates.stream()
                .filter(this::isAllowedWarangalProvider)
                .map(provider -> buildMatchedResponse(provider, serviceCategory, userLocation, userLat, userLng))
                .sorted(Comparator.comparing(MatchedProviderResponse::getMatchScore).reversed())
                .collect(Collectors.toList());
    }

    private boolean isAllowedWarangalProvider(ServiceProvider p) {
        String loc = p.getLocation() != null ? p.getLocation().toLowerCase() : "";
        String area = p.getArea() != null ? p.getArea().toLowerCase() : "";
        String combined = area + " " + loc;
        for (String blocked : BLOCKED_EXTERNAL_CITIES) {
            if (combined.contains(blocked)) {
                return false;
            }
        }
        return ALLOWED_WARANGAL_AREAS.stream().anyMatch(combined::contains);
    }

    private MatchedProviderResponse buildMatchedResponse(
            ServiceProvider provider,
            String requestedCategory,
            String userLocation,
            Double userLat,
            Double userLng
    ) {
        double distanceKm = calculateDistanceKm(
                userLat, userLng,
                provider.getLatitude(), provider.getLongitude(),
                userLocation, provider.getLocation()
        );

        double score = computeMatchScore(provider, requestedCategory, distanceKm);
        return MatchedProviderResponse.fromEntity(provider, roundOneDecimal(distanceKm), roundOneDecimal(score));
    }

    /**
     * Computes composite suitability score (0 - 100) using category relevance,
     * proximity, provider rating, availability, and verification status.
     */
    private double computeMatchScore(ServiceProvider provider, String requestedCategory, double distanceKm) {
        double score = 0.0;

        // Category relevance (up to 35 points)
        if (requestedCategory != null && !requestedCategory.isBlank()) {
            String pCat = provider.getServiceCategory().toLowerCase();
            String req = requestedCategory.toLowerCase();
            if (pCat.equals(req) || pCat.contains(req) || req.contains(pCat)) {
                score += 35.0;
            }
        } else {
            score += 20.0;
        }

        // Proximity score (up to 30 points; closer = higher)
        double distanceFactor = Math.max(0.0, 30.0 - (distanceKm * 1.5));
        score += distanceFactor;

        // Rating score (up to 20 points)
        double rating = provider.getRating() != null ? provider.getRating() : 4.0;
        score += (rating / 5.0) * 20.0;

        // Availability & verification bonuses (15 points)
        if (provider.getAvailability() == ProviderAvailability.ONLINE) {
            score += 10.0;
        }
        if (provider.getVerificationStatus() == VerificationStatus.VERIFIED) {
            score += 5.0;
        }

        return Math.min(100.0, score);
    }

    /**
     * Haversine distance calculation in kilometers, with deterministic text-based fallback
     * if coordinates are not supplied.
     */
    private double calculateDistanceKm(
            Double lat1, Double lng1,
            Double lat2, Double lng2,
            String loc1, String loc2
    ) {
        if (lat1 != null && lng1 != null && lat2 != null && lng2 != null) {
            double dLat = Math.toRadians(lat2 - lat1);
            double dLng = Math.toRadians(lng2 - lng1);
            double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                    + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                    * Math.sin(dLng / 2) * Math.sin(dLng / 2);
            double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
            return Math.max(0.3, EARTH_RADIUS_KM * c);
        }

        if (loc1 != null && loc2 != null && !loc1.isBlank() && !loc2.isBlank()) {
            String l1 = loc1.trim().toLowerCase();
            String l2 = loc2.trim().toLowerCase();
            if (l1.equals(l2) || l1.contains(l2) || l2.contains(l1)) {
                return 1.5;
            }
        }
        return 4.2;
    }

    private String normalizeCategoryQuery(String category) {
        if (category == null || category.isBlank()) {
            return "";
        }
        String lower = category.trim().toLowerCase();
        if (lower.contains("plumb") || lower.contains("leak") || lower.contains("pipe")) {
            return "Plumb";
        }
        if (lower.contains("electr") || lower.contains("wiring") || lower.contains("power")) {
            return "Electric";
        }
        if (lower.contains("bike") || lower.contains("scooter")) {
            return "Bike";
        }
        if (lower.contains("car") || lower.contains("tyre") || lower.contains("battery") || lower.contains("mechanic")) {
            return "Mechanic";
        }
        if (lower.contains("ac") || lower.contains("air condition")) {
            return "AC";
        }
        if (lower.contains("appliance") || lower.contains("fridge") || lower.contains("washing")) {
            return "Appliance";
        }
        if (lower.contains("clean")) {
            return "Clean";
        }
        if (lower.contains("renovat") || lower.contains("paint") || lower.contains("carpent")) {
            return "Renovat";
        }
        if (lower.contains("elder") || lower.contains("grocery") || lower.contains("medicine") || lower.contains("helper")) {
            return "Helper";
        }
        return category.trim();
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
