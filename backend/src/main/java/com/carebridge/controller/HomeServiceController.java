package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.ServiceRequestCreateDto;
import com.carebridge.model.ServiceRequest;
import com.carebridge.service.HomeServiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for Home Service catalog and user service request history.
 */
@RestController
@RequestMapping("/api/home-services")
@Tag(name = "Home Service & Request Module", description = "Home service catalog and user service request management")
public class HomeServiceController {

    private final HomeServiceService homeServiceService;

    public HomeServiceController(HomeServiceService homeServiceService) {
        this.homeServiceService = homeServiceService;
    }

    @Operation(summary = "Get home service catalog", description = "Returns supported home services such as Plumbing, Electrical, AC repair, Cleaning, and Renovation")
    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Home services catalog fetched",
                homeServiceService.getHomeServiceCatalog()
        ));
    }

    @Operation(summary = "Create a service request", description = "Creates a new home service request for a user")
    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<ServiceRequest>> createRequest(
            @Valid @RequestBody ServiceRequestCreateDto dto
    ) {
        ServiceRequest created = homeServiceService.createServiceRequest(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Service request created", created));
    }

    @Operation(summary = "Get user service requests", description = "Fetches service request history for a given user ID")
    @GetMapping("/requests/user/{userId}")
    public ResponseEntity<ApiResponse<List<ServiceRequest>>> getUserRequests(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User service requests fetched",
                homeServiceService.getUserServiceRequests(userId)
        ));
    }
}
