package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.BookingResponse;
import com.carebridge.model.enums.BookingStatus;
import com.carebridge.repository.ServiceProviderRepository;
import com.carebridge.repository.ServiceRequestRepository;
import com.carebridge.repository.UserRepository;
import com.carebridge.service.BookingNotificationService;
import com.carebridge.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST endpoint powering the CareBridge Admin & Presentation Demo Dashboard.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin Dashboard Module", description = "Platform metrics, active bookings overview, and live notification feed")
public class AdminController {

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceRequestRepository serviceRequestRepository;
    private final BookingService bookingService;
    private final BookingNotificationService notificationService;

    public AdminController(
            UserRepository userRepository,
            ServiceProviderRepository providerRepository,
            ServiceRequestRepository serviceRequestRepository,
            BookingService bookingService,
            BookingNotificationService notificationService
    ) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.serviceRequestRepository = serviceRequestRepository;
        this.bookingService = bookingService;
        this.notificationService = notificationService;
    }

    @Operation(
            summary = "Get admin dashboard summary",
            description = "Returns total users, total providers, active requests, completed services, current bookings, and recent notifications"
    )
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboardSummary() {
        List<BookingResponse> allBookings = bookingService.getAllBookings();

        long activeBookings = allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.REQUEST_CREATED
                        || b.getStatus() == BookingStatus.PROVIDER_SELECTED
                        || b.getStatus() == BookingStatus.ACCEPTED
                        || b.getStatus() == BookingStatus.SERVICE_STARTED)
                .count();

        long completedServices = allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
                .count();

        long openServiceRequests = serviceRequestRepository.count();

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalUsers", userRepository.count());
        summary.put("totalProviders", providerRepository.count());
        summary.put("activeRequests", activeBookings + openServiceRequests);
        summary.put("activeBookings", activeBookings);
        summary.put("completedServices", completedServices);
        summary.put("currentBookings", allBookings);
        summary.put("recentNotifications", notificationService.getAllNotifications());

        return ResponseEntity.ok(ApiResponse.ok("Admin dashboard summary fetched", summary));
    }
}
