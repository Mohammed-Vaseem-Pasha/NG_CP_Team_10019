package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.model.BookingNotification;
import com.carebridge.service.BookingNotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for booking notifications delivered to users, providers, and admin tracking.
 */
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Booking Notification Module", description = "View and manage notifications generated during the booking lifecycle")
public class BookingNotificationController {

    private final BookingNotificationService notificationService;

    public BookingNotificationController(BookingNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Operation(summary = "Get provider notifications", description = "Lists booking notifications received by a service provider")
    @GetMapping("/provider/{providerId}")
    public ResponseEntity<ApiResponse<List<BookingNotification>>> getProviderNotifications(
            @PathVariable Long providerId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Provider notifications fetched",
                notificationService.getProviderNotifications(providerId)
        ));
    }

    @Operation(summary = "Get user notifications", description = "Lists booking notifications received by a user")
    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<BookingNotification>>> getUserNotifications(
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "User notifications fetched",
                notificationService.getUserNotifications(userId)
        ));
    }

    @Operation(summary = "Get booking timeline notifications", description = "Lists all notification events for a single booking ID")
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<ApiResponse<List<BookingNotification>>> getBookingNotifications(
            @PathVariable Long bookingId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Booking notifications fetched",
                notificationService.getNotificationsForBooking(bookingId)
        ));
    }

    @Operation(summary = "Mark notification as read", description = "Updates notification status to READ")
    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<BookingNotification>> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Notification marked as read",
                notificationService.markAsRead(id)
        ));
    }
}
