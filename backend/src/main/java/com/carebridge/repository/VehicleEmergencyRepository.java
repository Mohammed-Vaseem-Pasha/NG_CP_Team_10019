package com.carebridge.repository;

import com.carebridge.model.VehicleEmergency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VehicleEmergencyRepository extends JpaRepository<VehicleEmergency, Long> {
    List<VehicleEmergency> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<VehicleEmergency> findAllByOrderByCreatedAtDesc();
}
