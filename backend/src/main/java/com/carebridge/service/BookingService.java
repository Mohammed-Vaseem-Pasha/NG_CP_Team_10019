package com.carebridge.service;

import com.carebridge.dto.BookingCreateRequest;
import com.carebridge.dto.BookingRatingRequest;
import com.carebridge.dto.BookingResponse;
import com.carebridge.exception.BadRequestException;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.Booking;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.User;
import com.carebridge.model.enums.BookingStatus;
import com.carebridge.repository.BookingRepository;
import com.carebridge.repository.ServiceProviderRepository;
import com.carebridge.repository.UserRepository;
import com.carebridge.util.BookingCodeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Orchestrates the CareBridge booking lifecycle:
 * REQUEST_CREATED / PROVIDER_SELECTED -> ACCEPTED -> SERVICE_STARTED -> COMPLETED -> RATED.
 * Automatically persists notifications in `booking_notifications` at each stage.
 */
@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final BookingNotificationService notificationService;

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            ServiceProviderRepository providerRepository,
            BookingNotificationService notificationService
    ) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public BookingResponse createBooking(BookingCreateRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + request.getUserId()));

        ServiceProvider provider = providerRepository.findById(request.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found with ID: " + request.getProviderId()));

        Booking booking = new Booking();
        booking.setUserId(user.getId());
        booking.setProviderId(provider.getId());
        booking.setServiceType(request.getServiceType().trim());
        booking.setDescription(request.getDescription());
        booking.setLocation(request.getLocation().trim());
        booking.setStatus(BookingStatus.PROVIDER_SELECTED);
        String categoryKey = BookingCodeFormatter.resolveBookingCategoryKey(booking.getServiceType());
        Long categoryNumber = nextBookingNumberForCategory(categoryKey);
        String bookingCode = BookingCodeFormatter.format(
                BookingCodeFormatter.prefixForBookingCategory(categoryKey),
                categoryNumber
        );
        booking.setBookingNumber(categoryNumber);
        booking.setBookingCode(bookingCode);

        Booking saved = bookingRepository.save(booking);

        // Save notification for Provider ("New plumbing request near your location")
        notificationService.createNotification(
                saved.getId(),
                "PROVIDER",
                provider.getId(),
                "New " + saved.getServiceType() + " request (" + bookingCode + ") near " + saved.getLocation() + " from " + user.getName()
        );

        // Save notification for User
        notificationService.createNotification(
                saved.getId(),
                "USER",
                user.getId(),
                saved.getServiceType() + " Booking " + bookingCode + " sent to " + provider.getName()
        );

        return toResponse(saved, user, provider);
    }

    private Long nextBookingNumberForCategory(String categoryKey) {
        List<Booking> sameCategory = bookingRepository.findAll().stream()
                .filter(b -> categoryKey.equals(BookingCodeFormatter.resolveBookingCategoryKey(b.getServiceType())))
                .collect(Collectors.toList());
        long max = 0;
        for (Booking b : sameCategory) {
            if (b.getBookingNumber() != null && b.getBookingNumber() > max) {
                max = b.getBookingNumber();
            }
        }
        return Math.max(max, sameCategory.size()) + 1;
    }

    private Long resolveDisplayBookingNumber(Booking booking) {
        if (booking.getBookingNumber() != null) {
            return booking.getBookingNumber();
        }
        String key = BookingCodeFormatter.resolveBookingCategoryKey(booking.getServiceType());
        long rank = bookingRepository.findAll().stream()
                .filter(b -> key.equals(BookingCodeFormatter.resolveBookingCategoryKey(b.getServiceType())))
                .filter(b -> b.getId() != null && booking.getId() != null && b.getId() <= booking.getId())
                .count();
        return Math.max(1L, rank);
    }

    private String resolveDisplayBookingCode(Booking booking) {
        if (booking.getBookingCode() != null && !booking.getBookingCode().isBlank()) {
            return booking.getBookingCode();
        }
        String prefix = BookingCodeFormatter.prefixForBookingCategory(
                BookingCodeFormatter.resolveBookingCategoryKey(booking.getServiceType())
        );
        return BookingCodeFormatter.format(prefix, resolveDisplayBookingNumber(booking));
    }

    public List<BookingResponse> getAllBookings() {
        return bookingRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedDate().compareTo(a.getCreatedDate()))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<BookingResponse> getUserBookings(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedDateDesc(userId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<BookingResponse> getProviderBookings(Long providerId) {
        return bookingRepository.findByProviderIdOrderByCreatedDateDesc(providerId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public BookingResponse getBookingById(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + bookingId));
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse updateBookingStatus(Long bookingId, BookingStatus newStatus) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + bookingId));

        validateTransition(booking.getStatus(), newStatus);
        booking.setStatus(newStatus);
        Booking updated = bookingRepository.save(booking);

        User user = userRepository.findById(updated.getUserId()).orElse(null);
        ServiceProvider provider = providerRepository.findById(updated.getProviderId()).orElse(null);
        String providerName = provider != null ? provider.getName() : "Provider";
        String userName = user != null ? user.getName() : "Customer";
        String displayCode = resolveDisplayBookingCode(updated);

        switch (newStatus) {
            case ACCEPTED -> notificationService.createNotification(
                    updated.getId(), "USER", updated.getUserId(),
                    providerName + " accepted your " + updated.getServiceType() + " request (" + displayCode + ")."
            );
            case SERVICE_STARTED -> notificationService.createNotification(
                    updated.getId(), "USER", updated.getUserId(),
                    providerName + " started service for booking " + displayCode + "."
            );
            case COMPLETED -> notificationService.createNotification(
                    updated.getId(), "USER", updated.getUserId(),
                    "Your " + updated.getServiceType() + " service (" + displayCode + ") is completed. Please rate your provider!"
            );
            case REJECTED -> notificationService.createNotification(
                    updated.getId(), "USER", updated.getUserId(),
                    providerName + " declined booking " + displayCode + "."
            );
            case CANCELLED -> notificationService.createNotification(
                    updated.getId(), "PROVIDER", updated.getProviderId(),
                    userName + " cancelled booking " + displayCode + "."
            );
            default -> {
            }
        }

        return toResponse(updated, user, provider);
    }

    @Transactional
    public BookingResponse rateBooking(Long bookingId, BookingRatingRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + bookingId));

        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BadRequestException("Only completed bookings can be rated.");
        }

        booking.setUserRating(request.getRating());
        booking.setRatingFeedback(request.getFeedback());
        Booking saved = bookingRepository.save(booking);

        // Update provider's rolling average rating
        ServiceProvider provider = providerRepository.findById(booking.getProviderId()).orElse(null);
        if (provider != null) {
            double current = provider.getRating() != null ? provider.getRating() : 4.5;
            double updatedAvg = Math.round(((current + request.getRating()) / 2.0) * 10.0) / 10.0;
            provider.setRating(updatedAvg);
            providerRepository.save(provider);

            notificationService.createNotification(
                    saved.getId(),
                    "PROVIDER",
                    provider.getId(),
                    "Customer rated your service " + request.getRating() + "★ on booking " + resolveDisplayBookingCode(saved)
            );
        }

        User user = userRepository.findById(saved.getUserId()).orElse(null);
        return toResponse(saved, user, provider);
    }

    private void validateTransition(BookingStatus current, BookingStatus target) {
        if (current == BookingStatus.COMPLETED || current == BookingStatus.CANCELLED || current == BookingStatus.REJECTED) {
            throw new BadRequestException("Cannot change status of a booking that is already " + current);
        }
        if (target == null) {
            throw new BadRequestException("Target booking status cannot be null.");
        }
        if (target == BookingStatus.COMPLETED && current != BookingStatus.SERVICE_STARTED) {
            throw new BadRequestException("Booking must transition from Accepted to Ongoing before marking Completed.");
        }
    }

    private BookingResponse toResponse(Booking booking) {
        User user = userRepository.findById(booking.getUserId()).orElse(null);
        ServiceProvider provider = providerRepository.findById(booking.getProviderId()).orElse(null);
        return toResponse(booking, user, provider);
    }

    private BookingResponse toResponse(Booking booking, User user, ServiceProvider provider) {
        BookingResponse dto = new BookingResponse();
        dto.setId(booking.getId());
        dto.setUserId(booking.getUserId());
        dto.setUserName(user != null ? user.getName() : "User #" + booking.getUserId());
        dto.setUserPhone(user != null ? user.getPhone() : "-");
        dto.setProviderId(booking.getProviderId());
        dto.setProviderName(provider != null ? provider.getName() : "Provider #" + booking.getProviderId());
        dto.setProviderPhone(provider != null ? provider.getPhone() : "-");
        dto.setServiceType(booking.getServiceType());
        dto.setDescription(booking.getDescription());
        dto.setLocation(booking.getLocation());
        dto.setStatus(booking.getStatus());
        dto.setBookingNumber(resolveDisplayBookingNumber(booking));
        dto.setBookingCode(resolveDisplayBookingCode(booking));
        dto.setUserRating(booking.getUserRating());
        dto.setRatingFeedback(booking.getRatingFeedback());
        dto.setCreatedDate(booking.getCreatedDate());
        dto.setUpdatedDate(booking.getUpdatedDate());
        return dto;
    }
}
