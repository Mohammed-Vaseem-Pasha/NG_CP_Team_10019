package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.ChatMessageRequest;
import com.carebridge.dto.ProviderStatusUpdateRequest;
import com.carebridge.dto.TravelBookingRequest;
import com.carebridge.dto.TravelBookingResponse;
import com.carebridge.dto.TravelRoutePreviewResponse;
import com.carebridge.dto.TravelRouteRequest;
import com.carebridge.model.Driver;
import com.carebridge.model.TravelChatMessage;
import com.carebridge.model.enums.TravelBookingStatus;
import com.carebridge.model.enums.TravelVehicleType;
import com.carebridge.service.TravelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Travel Booking, Driver Dispatch, Driver Dashboard, and Ride Chat.
 * Completely isolated from ServiceProvider and home-service Booking endpoints.
 */
@RestController
@RequestMapping("/api/travel")
@Tag(name = "Travel Booking & Driver Module", description = "Dynamic route preview, travel bookings, driver dispatch, and ride chat")
public class TravelController {

    private final TravelService travelService;

    public TravelController(TravelService travelService) {
        this.travelService = travelService;
    }

    @Operation(summary = "Find available drivers", description = "Lists ONLINE drivers filtered by vehicle type and proximity to pickup coordinates")
    @GetMapping("/drivers")
    public ResponseEntity<ApiResponse<List<Driver>>> getDrivers(
            @RequestParam(required = false) TravelVehicleType vehicleType,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Drivers fetched",
                travelService.findNearbyDrivers(vehicleType, latitude, longitude)
        ));
    }

    @Operation(summary = "Get driver by ID", description = "Fetches travel driver profile")
    @GetMapping("/drivers/{driverId}")
    public ResponseEntity<ApiResponse<Driver>> getDriver(@PathVariable Long driverId) {
        return ResponseEntity.ok(ApiResponse.ok("Driver fetched", travelService.getDriverById(driverId)));
    }

    @Operation(summary = "Get driver by user ID", description = "Fetches travel driver profile linked to a user login")
    @GetMapping("/drivers/by-user/{userId}")
    public ResponseEntity<ApiResponse<Driver>> getDriverByUser(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok("Driver fetched", travelService.getDriverByUserId(userId)));
    }

    @Operation(summary = "Update driver profile", description = "Updates driver name, phone, vehicle type/number, and location")
    @PutMapping("/drivers/{driverId}")
    public ResponseEntity<ApiResponse<Driver>> updateDriverProfile(
            @PathVariable Long driverId,
            @RequestBody java.util.Map<String, String> payload
    ) {
        Driver updated = travelService.updateDriverProfile(driverId, payload);
        return ResponseEntity.ok(ApiResponse.ok("Driver profile updated", updated));
    }

    @Operation(summary = "Update driver ONLINE/OFFLINE status", description = "Toggles driver availability between ONLINE and OFFLINE")
    @PutMapping("/drivers/{driverId}/status")
    public ResponseEntity<ApiResponse<Driver>> updateDriverStatus(
            @PathVariable Long driverId,
            @Valid @RequestBody ProviderStatusUpdateRequest request
    ) {
        Driver updated = travelService.updateDriverStatus(driverId, request.getAvailability());
        return ResponseEntity.ok(ApiResponse.ok("Driver status updated to " + updated.getAvailability(), updated));
    }

    @Operation(summary = "Get incoming ride requests for driver", description = "Returns REQUESTED rides strictly matching this driver's vehicle type")
    @GetMapping("/drivers/{driverId}/requests")
    public ResponseEntity<ApiResponse<List<TravelBookingResponse>>> getDriverIncomingRequests(
            @PathVariable Long driverId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Incoming ride requests fetched",
                travelService.getIncomingRequestsForDriver(driverId)
        ));
    }

    @Operation(summary = "Get driver's accepted and active rides", description = "Lists DRIVER_ASSIGNED, DRIVER_ARRIVED, ONGOING, and COMPLETED rides for this driver")
    @GetMapping("/drivers/{driverId}/rides")
    public ResponseEntity<ApiResponse<List<TravelBookingResponse>>> getDriverRides(@PathVariable Long driverId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Driver rides fetched",
                travelService.getDriverRides(driverId)
        ));
    }

    @Operation(summary = "Preview travel route (GET)", description = "Calculates coordinates, distance, estimatedTime, and available drivers for any source and destination")
    @GetMapping("/route-preview")
    public ResponseEntity<ApiResponse<TravelRoutePreviewResponse>> previewRouteGet(
            @RequestParam String pickupLocation,
            @RequestParam String destinationLocation,
            @RequestParam(required = false) Double pickupLatitude,
            @RequestParam(required = false) Double pickupLongitude,
            @RequestParam(required = false) Double destinationLatitude,
            @RequestParam(required = false) Double destinationLongitude,
            @RequestParam(required = false) Double distanceKm,
            @RequestParam(required = false) Integer estimatedMinutes,
            @RequestParam(defaultValue = "CAB") TravelVehicleType vehicleType,
            @RequestParam(defaultValue = "English") String language
    ) {
        TravelRouteRequest request = new TravelRouteRequest();
        request.setPickupLocation(pickupLocation);
        request.setDestinationLocation(destinationLocation);
        request.setPickupLatitude(pickupLatitude);
        request.setPickupLongitude(pickupLongitude);
        request.setDestinationLatitude(destinationLatitude);
        request.setDestinationLongitude(destinationLongitude);
        request.setDistanceKm(distanceKm);
        request.setEstimatedMinutes(estimatedMinutes);
        request.setVehicleType(vehicleType);
        request.setLanguage(language);

        TravelRoutePreviewResponse preview = travelService.previewRoute(request);
        return ResponseEntity.ok(ApiResponse.ok(preview.getMessage(), preview));
    }

    @Operation(summary = "Preview travel route (POST)", description = "Calculates route metrics and available drivers for any source and destination")
    @PostMapping("/route-preview")
    public ResponseEntity<ApiResponse<TravelRoutePreviewResponse>> previewRoute(
            @Valid @RequestBody TravelRouteRequest request
    ) {
        TravelRoutePreviewResponse preview = travelService.previewRoute(request);
        return ResponseEntity.ok(ApiResponse.ok(preview.getMessage(), preview));
    }

    @Operation(summary = "Create travel ride request", description = "Creates a REQUESTED ride in travel_bookings and dispatches to matching ONLINE drivers")
    @PostMapping("/bookings")
    public ResponseEntity<ApiResponse<TravelBookingResponse>> createBooking(
            @Valid @RequestBody TravelBookingRequest request
    ) {
        TravelBookingResponse created = travelService.createTravelBooking(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created.getStatusMessage(), created));
    }

    @Operation(summary = "Accept ride request", description = "Driver accepts a REQUESTED ride and transitions it to DRIVER_ASSIGNED")
    @PostMapping("/bookings/{id}/accept")
    public ResponseEntity<ApiResponse<TravelBookingResponse>> acceptRide(
            @PathVariable Long id,
            @RequestParam Long driverId
    ) {
        TravelBookingResponse accepted = travelService.acceptRide(id, driverId);
        return ResponseEntity.ok(ApiResponse.ok(accepted.getStatusMessage(), accepted));
    }

    @Operation(summary = "Reject ride request", description = "Driver rejects a REQUESTED ride")
    @PostMapping("/bookings/{id}/reject")
    public ResponseEntity<ApiResponse<TravelBookingResponse>> rejectRide(
            @PathVariable Long id,
            @RequestParam Long driverId
    ) {
        TravelBookingResponse rejected = travelService.rejectRide(id, driverId);
        return ResponseEntity.ok(ApiResponse.ok("Ride request rejected", rejected));
    }

    @Operation(summary = "Get user travel bookings", description = "Lists travel bookings for a user from travel_bookings")
    @GetMapping("/bookings/user/{userId}")
    public ResponseEntity<ApiResponse<List<TravelBookingResponse>>> getUserBookings(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User travel bookings fetched",
                travelService.getUserTravelBookings(userId)
        ));
    }

    @Operation(summary = "Update travel booking status", description = "Transitions ride status (DRIVER_ARRIVED, ONGOING, COMPLETED, CANCELLED)")
    @PatchMapping("/bookings/{id}/status")
    public ResponseEntity<ApiResponse<TravelBookingResponse>> updateStatus(
            @PathVariable Long id,
            @RequestParam TravelBookingStatus status
    ) {
        TravelBookingResponse updated = travelService.updateStatus(id, status);
        return ResponseEntity.ok(ApiResponse.ok(updated.getStatusMessage(), updated));
    }

    @Operation(summary = "Send ride chat message", description = "Sends a chat message between customer and driver for a travel booking")
    @PostMapping("/chat/send")
    public ResponseEntity<ApiResponse<TravelChatMessage>> sendRideChat(
            @Valid @RequestBody ChatMessageRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Ride message sent", travelService.sendRideChatMessage(request)));
    }

    @Operation(summary = "Get ride chat history", description = "Fetches chat messages linked to a travel booking ID")
    @GetMapping("/chat/{bookingId}")
    public ResponseEntity<ApiResponse<List<TravelChatMessage>>> getRideChat(@PathVariable Long bookingId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Ride chat fetched",
                travelService.getRideChatMessages(bookingId)
        ));
    }
}
