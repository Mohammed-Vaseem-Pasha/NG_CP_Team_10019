package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.VehicleEmergencyRequest;
import com.carebridge.model.VehicleEmergency;
import com.carebridge.model.enums.EmergencyStatus;
import com.carebridge.service.VehicleEmergencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for Vehicle Emergency reporting and mechanic dispatch tracking.
 */
@RestController
@RequestMapping("/api/vehicle-emergencies")
@Tag(name = "Vehicle Emergency Module", description = "Report bike/car breakdowns, flat tyres, battery issues and track mechanic dispatch")
public class VehicleEmergencyController {

    private final VehicleEmergencyService emergencyService;

    public VehicleEmergencyController(VehicleEmergencyService emergencyService) {
        this.emergencyService = emergencyService;
    }

    @Operation(summary = "Report vehicle emergency", description = "Logs a roadside breakdown and returns nearby matched mechanics")
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> reportEmergency(
            @Valid @RequestBody VehicleEmergencyRequest request
    ) {
        Map<String, Object> result = emergencyService.reportEmergency(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Vehicle emergency reported and nearby mechanics found", result));
    }

    @Operation(summary = "List all vehicle emergencies", description = "Returns all reported vehicle emergencies ordered by most recent")
    @GetMapping
    public ResponseEntity<ApiResponse<List<VehicleEmergency>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok("Vehicle emergencies fetched", emergencyService.getAllEmergencies()));
    }

    @Operation(summary = "Get user vehicle emergencies", description = "Fetches vehicle emergency history for a specific user ID")
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<VehicleEmergency>>> getByUser(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User vehicle emergencies fetched",
                emergencyService.getUserEmergencies(userId)
        ));
    }

    @Operation(summary = "Update emergency status", description = "Updates roadside emergency progress status")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<VehicleEmergency>> updateStatus(
            @PathVariable Long id,
            @RequestParam EmergencyStatus status
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Emergency status updated",
                emergencyService.updateEmergencyStatus(id, status)
        ));
    }
}
