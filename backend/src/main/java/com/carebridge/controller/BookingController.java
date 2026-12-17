package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.BookingCreateRequest;
import com.carebridge.dto.BookingRatingRequest;
import com.carebridge.dto.BookingResponse;
import com.carebridge.dto.BookingStatusUpdateRequest;
import com.carebridge.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for Booking creation, history lookup, status transitions, and customer rating.
 */
@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Booking Module", description = "Create bookings, track booking history, manage service lifecycle status, and submit ratings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Operation(summary = "Create a booking", description = "Books a selected service provider and creates provider/user notifications")
    @PostMapping
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @Valid @RequestBody BookingCreateRequest request
    ) {
        BookingResponse created = bookingService.createBooking(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Booking created successfully", created));
    }

    @Operation(summary = "List all bookings", description = "Lists all platform bookings ordered by latest")
    @GetMapping
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getAllBookings() {
        return ResponseEntity.ok(ApiResponse.ok("All bookings fetched", bookingService.getAllBookings()));
    }

    @Operation(summary = "Get booking by ID", description = "Fetches booking details and current lifecycle status")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BookingResponse>> getBooking(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Booking fetched", bookingService.getBookingById(id)));
    }

    @Operation(summary = "Get user bookings", description = "Lists all bookings made by a specific user")
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getUserBookings(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.ok("User bookings fetched", bookingService.getUserBookings(userId)));
    }

    @Operation(summary = "Get provider bookings", description = "Lists all booking requests received by a specific provider")
    @GetMapping("/provider/{providerId}")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getProviderBookings(@PathVariable Long providerId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Provider bookings fetched",
                bookingService.getProviderBookings(providerId)
        ));
    }

    @Operation(summary = "Update booking status", description = "Transitions booking status (ACCEPTED, SERVICE_STARTED, COMPLETED, REJECTED, CANCELLED)")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<BookingResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody BookingStatusUpdateRequest request
    ) {
        BookingResponse updated = bookingService.updateBookingStatus(id, request.getStatus());
        return ResponseEntity.ok(ApiResponse.ok("Booking status updated", updated));
    }

    @Operation(summary = "Rate completed booking", description = "Allows user to submit 1-5 star rating and feedback for a completed booking")
    @PostMapping("/{id}/rating")
    public ResponseEntity<ApiResponse<BookingResponse>> rateBooking(
            @PathVariable Long id,
            @Valid @RequestBody BookingRatingRequest request
    ) {
        BookingResponse rated = bookingService.rateBooking(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Thank you for your rating!", rated));
    }
}
