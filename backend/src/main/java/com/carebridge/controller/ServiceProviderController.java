package com.carebridge.controller;

import com.carebridge.dto.*;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.service.ServiceProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Service Provider registration, discovery, profile management, and ONLINE/OFFLINE status.
 */
@RestController
@RequestMapping("/api/providers")
@Tag(name = "Service Provider Module", description = "Registration, profile updates, ONLINE/OFFLINE availability, and verification for providers")
public class ServiceProviderController {

    private final ServiceProviderService providerService;

    public ServiceProviderController(ServiceProviderService providerService) {
        this.providerService = providerService;
    }

    @Operation(summary = "Register a service provider", description = "Registers a home technician, vehicle mechanic, or community helper")
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> register(
            @Valid @RequestBody ProviderRegisterRequest request
    ) {
        MatchedProviderResponse created = providerService.registerProvider(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Provider registered successfully", created));
    }

    @Operation(summary = "List service providers", description = "Fetches all providers with optional filtering by type or category")
    @GetMapping
    public ResponseEntity<ApiResponse<List<MatchedProviderResponse>>> getAll(
            @RequestParam(required = false) ProviderType type,
            @RequestParam(required = false) String category
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Providers fetched",
                providerService.getAllProviders(type, category)
        ));
    }

    @Operation(summary = "Get provider by ID", description = "Fetches provider details by provider ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Provider fetched", providerService.getProviderById(id)));
    }

    @Operation(summary = "Get provider by user ID", description = "Fetches linked provider profile using user account ID")
    @GetMapping("/by-user/{userId}")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> getByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok("Provider fetched", providerService.getProviderByUserId(userId)));
    }

    @Operation(summary = "Update provider profile", description = "Updates provider category, experience, charges, and location")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> update(
            @PathVariable Long id,
            @RequestBody ProviderUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Provider updated", providerService.updateProvider(id, request)));
    }

    @Operation(summary = "Get provider ONLINE/OFFLINE status", description = "Returns current availability status (ONLINE or OFFLINE)")
    @GetMapping("/{id}/status")
    public ResponseEntity<ApiResponse<ProviderStatusResponse>> getStatus(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Provider availability status fetched",
                providerService.getProviderStatus(id)
        ));
    }

    @Operation(summary = "Update provider ONLINE/OFFLINE status", description = "Updates provider availability to ONLINE or OFFLINE")
    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<ProviderStatusResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody ProviderStatusUpdateRequest request
    ) {
        ProviderStatusResponse updated = providerService.updateProviderStatus(id, request.getAvailability());
        return ResponseEntity.ok(ApiResponse.ok("Provider status updated to " + updated.getAvailability(), updated));
    }

    @Operation(summary = "Toggle provider availability", description = "Legacy availability toggle setting ONLINE or OFFLINE")
    @PatchMapping("/{id}/availability")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> toggleAvailability(
            @PathVariable Long id,
            @RequestParam boolean available
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Availability updated",
                providerService.toggleAvailability(id, available)
        ));
    }

    @Operation(summary = "Update verification status", description = "Updates trust verification status of a service provider")
    @PatchMapping("/{id}/verification")
    public ResponseEntity<ApiResponse<MatchedProviderResponse>> updateVerification(
            @PathVariable Long id,
            @RequestParam VerificationStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Verification status updated",
                providerService.updateVerificationStatus(id, status)
        ));
    }
}
