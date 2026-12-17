package com.carebridge.repository;

import com.carebridge.model.Driver;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.TravelVehicleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for travel drivers (`drivers` table).
 */
@Repository
public interface DriverRepository extends JpaRepository<Driver, Long> {

    Optional<Driver> findByUserId(Long userId);

    Optional<Driver> findByEmailIgnoreCase(String email);

    List<Driver> findByVehicleTypeAndAvailability(TravelVehicleType vehicleType, ProviderAvailability availability);

    List<Driver> findByAvailability(ProviderAvailability availability);
}
