package com.carebridge.repository;

import com.carebridge.model.Booking;
import com.carebridge.model.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserIdOrderByCreatedDateDesc(Long userId);
    List<Booking> findByProviderIdOrderByCreatedDateDesc(Long providerId);
    List<Booking> findByStatusOrderByCreatedDateDesc(BookingStatus status);
}
