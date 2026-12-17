package com.carebridge.repository;

import com.carebridge.model.TravelChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TravelChatRepository extends JpaRepository<TravelChatMessage, Long> {
    List<TravelChatMessage> findByBookingIdOrderByTimestampAsc(Long bookingId);
}
