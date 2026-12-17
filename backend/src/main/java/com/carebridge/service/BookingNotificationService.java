package com.carebridge.service;

import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.BookingNotification;
import com.carebridge.repository.BookingNotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Persists and retrieves booking notifications for providers, users, and admin view.
 */
@Service
public class BookingNotificationService {

    private final BookingNotificationRepository notificationRepository;

    public BookingNotificationService(BookingNotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public BookingNotification createNotification(
            Long bookingId,
            String receiverType,
            Long receiverId,
            String message
    ) {
        BookingNotification notification = new BookingNotification();
        notification.setBookingId(bookingId);
        notification.setReceiverType(receiverType);
        notification.setReceiverId(receiverId);
        notification.setMessage(message);
        notification.setStatus("UNREAD");
        return notificationRepository.save(notification);
    }

    public List<BookingNotification> getProviderNotifications(Long providerId) {
        return notificationRepository.findByReceiverTypeAndReceiverIdOrderByCreatedTimeDesc("PROVIDER", providerId);
    }

    public List<BookingNotification> getUserNotifications(Long userId) {
        return notificationRepository.findByReceiverTypeAndReceiverIdOrderByCreatedTimeDesc("USER", userId);
    }

    public List<BookingNotification> getNotificationsForBooking(Long bookingId) {
        return notificationRepository.findByBookingIdOrderByCreatedTimeAsc(bookingId);
    }

    public List<BookingNotification> getAllNotifications() {
        return notificationRepository.findAllByOrderByCreatedTimeDesc();
    }

    @Transactional
    public BookingNotification markAsRead(Long notificationId) {
        BookingNotification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with ID: " + notificationId));
        n.setStatus("READ");
        return notificationRepository.save(n);
    }
}
