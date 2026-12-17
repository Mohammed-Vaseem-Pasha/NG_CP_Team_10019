package com.carebridge.repository;

import com.carebridge.model.BookingNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingNotificationRepository extends JpaRepository<BookingNotification, Long> {

    List<BookingNotification> findByReceiverTypeAndReceiverIdOrderByCreatedTimeDesc(String receiverType, Long receiverId);

    List<BookingNotification> findByBookingIdOrderByCreatedTimeAsc(Long bookingId);

    List<BookingNotification> findAllByOrderByCreatedTimeDesc();
}
