package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.CommunityHelperRequest;
import com.carebridge.model.CommunityHelper;
import com.carebridge.service.CommunityHelperService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Community Helper registration, search, and availability updates.
 */
@RestController
@RequestMapping("/api/community-helpers")
@Tag(name = "Community Helper Module", description = "Register and discover community helpers for elder care, grocery, and errands")
public class CommunityHelperController {

    private final CommunityHelperService helperService;

    public CommunityHelperController(CommunityHelperService helperService) {
        this.helperService = helperService;
    }

    @Operation(summary = "Register a community helper", description = "Registers a local helper and links a bookable provider record")
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<CommunityHelper>> register(
            @Valid @RequestBody CommunityHelperRequest request
    ) {
        CommunityHelper created = helperService.registerHelper(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Community helper registered", created));
    }

    @Operation(summary = "List community helpers", description = "Lists community helpers with optional skill and location filters")
    @GetMapping
    public ResponseEntity<ApiResponse<List<CommunityHelper>>> list(
            @RequestParam(required = false) String skill,
            @RequestParam(required = false) String location
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Community helpers fetched",
                helperService.listHelpers(skill, location)
        ));
    }

    @Operation(summary = "Update helper availability", description = "Updates availability status for a community helper")
    @PatchMapping("/{id}/availability")
    public ResponseEntity<ApiResponse<CommunityHelper>> updateAvailability(
            @PathVariable Long id,
            @RequestParam boolean available
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Helper availability updated",
                helperService.updateAvailability(id, available)
        ));
    }
}
