package com.carebridge.service;

import com.carebridge.dto.MatchedProviderResponse;
import com.carebridge.dto.VehicleEmergencyRequest;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.VehicleEmergency;
import com.carebridge.model.enums.EmergencyStatus;
import com.carebridge.repository.VehicleEmergencyRepository;
import com.carebridge.util.BookingCodeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles Vehicle Emergency reports (Bike breakdown, Car breakdown, Flat tyre, Battery problem)
 * and pairs emergencies with nearby vehicle mechanics.
 */
@Service
public class VehicleEmergencyService {

    private final VehicleEmergencyRepository emergencyRepository;
    private final ServiceMatchingService matchingService;
    private final UserService userService;

    public VehicleEmergencyService(
            VehicleEmergencyRepository emergencyRepository,
            ServiceMatchingService matchingService,
            UserService userService
    ) {
        this.emergencyRepository = emergencyRepository;
        this.matchingService = matchingService;
        this.userService = userService;
    }

    @Transactional
    public Map<String, Object> reportEmergency(VehicleEmergencyRequest request) {
        userService.findUserEntity(request.getUserId());

        VehicleEmergency emergency = new VehicleEmergency();
        emergency.setUserId(request.getUserId());
        emergency.setVehicleType(request.getVehicleType().trim());
        emergency.setEmergencyType(request.getEmergencyType().trim());
        emergency.setProblemDescription(request.getProblemDescription().trim());
        emergency.setLocation(request.getLocation().trim());
        emergency.setLatitude(request.getLatitude());
        emergency.setLongitude(request.getLongitude());
        emergency.setStatus(EmergencyStatus.REPORTED);

        String searchCategory = request.getVehicleType().toLowerCase().contains("bike")
                ? "Bike Mechanic"
                : "Car Mechanic";

        List<MatchedProviderResponse> nearbyMechanics = matchingService.findMatchingProviders(
                searchCategory,
                request.getLocation(),
                request.getLatitude(),
                request.getLongitude(),
                true
        );

        if (!nearbyMechanics.isEmpty()) {
            emergency.setAssignedProviderId(nearbyMechanics.get(0).getId());
        }
        long maxNum = emergencyRepository.findAll().stream()
                .mapToLong(e -> e.getBookingNumber() != null ? e.getBookingNumber() : 0L)
                .max()
                .orElse(0L);
        long total = emergencyRepository.count();
        long emergencySeq = Math.max(maxNum, total) + 1;
        emergency.setBookingNumber(emergencySeq);
        emergency.setBookingCode(BookingCodeFormatter.format("VE", emergencySeq));

        VehicleEmergency saved = emergencyRepository.save(emergency);

        Map<String, Object> result = new HashMap<>();
        result.put("emergency", saved);
        result.put("nearbyMechanics", nearbyMechanics);
        return result;
    }

    public List<VehicleEmergency> getUserEmergencies(Long userId) {
        return emergencyRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<VehicleEmergency> getAllEmergencies() {
        return emergencyRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public VehicleEmergency updateEmergencyStatus(Long emergencyId, EmergencyStatus status) {
        VehicleEmergency emergency = emergencyRepository.findById(emergencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle emergency not found with ID: " + emergencyId));
        emergency.setStatus(status);
        return emergencyRepository.save(emergency);
    }
}
