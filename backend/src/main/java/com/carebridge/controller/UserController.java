package com.carebridge.controller;

import com.carebridge.dto.*;
import com.carebridge.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints for User registration, login, and profile/location management.
 */
@RestController
@RequestMapping("/api/users")
@Tag(name = "User Module", description = "User registration, authentication, profile and location management")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "Register a new user or provider", description = "Creates a new user account and optional provider profile")
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody UserRegisterRequest request) {
        UserResponse created = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Registration successful", created));
    }

    @Operation(summary = "User login", description = "Authenticates user credentials and returns user profile")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UserResponse>> login(@Valid @RequestBody LoginRequest request) {
        UserResponse user = userService.login(request);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", user));
    }

    @Operation(summary = "Get user profile", description = "Fetches user profile and saved location by user ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getProfile(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("User profile fetched", userService.getProfile(id)));
    }

    @Operation(summary = "Update user profile", description = "Updates user contact details, address, and GPS coordinates")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(
            @PathVariable Long id,
            @RequestBody UserProfileUpdateRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Profile updated", userService.updateProfile(id, request)));
    }
}
