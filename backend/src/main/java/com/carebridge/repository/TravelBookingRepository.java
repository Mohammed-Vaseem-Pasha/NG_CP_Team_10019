package com.carebridge.repository;

import com.carebridge.model.TravelBooking;
import com.carebridge.model.enums.TravelBookingStatus;
import com.carebridge.model.enums.TravelVehicleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TravelBookingRepository extends JpaRepository<TravelBooking, Long> {
    List<TravelBooking> findByUserIdOrderByCreatedTimeDesc(Long userId);
    List<TravelBooking> findByDriverIdOrderByCreatedTimeDesc(Long driverId);
    List<TravelBooking> findByVehicleTypeAndStatusOrderByCreatedTimeDesc(
            TravelVehicleType vehicleType,
            TravelBookingStatus status
    );
    boolean existsByUserIdAndStatusIn(Long userId, Collection<TravelBookingStatus> statuses);
}
