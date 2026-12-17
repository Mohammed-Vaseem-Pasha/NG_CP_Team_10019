package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.MatchedProviderResponse;
import com.carebridge.service.ServiceMatchingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoint for Smart Service Matching based on category, location, availability, and rating.
 */
@RestController
@RequestMapping("/api/matching")
@Tag(name = "Smart Service Matching Module", description = "Ranks nearby verified providers by category, proximity, availability, and rating")
public class MatchingController {

    private final ServiceMatchingService matchingService;

    public MatchingController(ServiceMatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @Operation(summary = "Match nearby providers", description = "Finds and ranks providers based on category, user location, coordinates, availability, and rating")
    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<List<MatchedProviderResponse>>> matchProviders(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(defaultValue = "true") boolean onlyAvailable
    ) {
        List<MatchedProviderResponse> matches = matchingService.findMatchingProviders(
                category, location, latitude, longitude, onlyAvailable
        );
        return ResponseEntity.ok(ApiResponse.ok("Nearby providers matched", matches));
    }
}
