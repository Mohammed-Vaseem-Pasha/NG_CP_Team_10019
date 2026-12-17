package com.carebridge.service;

import com.carebridge.dto.ServiceRequestCreateDto;
import com.carebridge.model.ServiceRequest;
import com.carebridge.repository.ServiceRequestRepository;
import com.carebridge.util.BookingCodeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Provides the Home Service catalog (Plumbing, Electrical, AC repair, Appliance repair,
 * Cleaning, Renovation) and manages user service request history.
 */
@Service
public class HomeServiceService {

    private final ServiceRequestRepository serviceRequestRepository;
    private final UserService userService;

    public HomeServiceService(ServiceRequestRepository serviceRequestRepository, UserService userService) {
        this.serviceRequestRepository = serviceRequestRepository;
        this.userService = userService;
    }

    public List<Map<String, Object>> getHomeServiceCatalog() {
        return List.of(
                Map.of(
                        "name", "Plumbing",
                        "description", "Pipe leaks, bathroom fittings, clogged drains, water tank & tap repairs.",
                        "baseCharge", 299,
                        "icon", "droplet"
                ),
                Map.of(
                        "name", "Electrical",
                        "description", "Wiring faults, MCB tripping, ceiling fans, inverter & switchboard repairs.",
                        "baseCharge", 249,
                        "icon", "bolt"
                ),
                Map.of(
                        "name", "AC repair",
                        "description", "AC gas refill, cooling diagnostics, jet servicing, and compressor repair.",
                        "baseCharge", 499,
                        "icon", "wind"
                ),
                Map.of(
                        "name", "Appliance repair",
                        "description", "Refrigerator, washing machine, microwave, and geyser doorstep repair.",
                        "baseCharge", 349,
                        "icon", "wrench"
                ),
                Map.of(
                        "name", "Cleaning",
                        "description", "Deep home cleaning, kitchen degreasing, bathroom & sofa sanitization.",
                        "baseCharge", 599,
                        "icon", "sparkles"
                ),
                Map.of(
                        "name", "Renovation",
                        "description", "Wall painting, carpentry, tiling, waterproofing, and modular upgrades.",
                        "baseCharge", 999,
                        "icon", "hammer"
                )
        );
    }

    @Transactional
    public ServiceRequest createServiceRequest(ServiceRequestCreateDto dto) {
        userService.findUserEntity(dto.getUserId());

        ServiceRequest request = new ServiceRequest();
        request.setUserId(dto.getUserId());
        request.setCategory(dto.getCategory().trim());
        request.setServiceType(dto.getServiceType().trim());
        request.setDescription(dto.getDescription().trim());
        request.setLocation(dto.getLocation().trim());
        request.setLatitude(dto.getLatitude());
        request.setLongitude(dto.getLongitude());
        request.setSource("WEB");
        request.setStatus("OPEN");
        List<ServiceRequest> webRequests = serviceRequestRepository.findAll().stream()
                .filter(sr -> !"VOICE_AI".equalsIgnoreCase(sr.getSource()))
                .toList();
        long maxWeb = webRequests.stream()
                .mapToLong(sr -> sr.getBookingNumber() != null ? sr.getBookingNumber() : 0L)
                .max()
                .orElse(0L);
        long nextSeq = Math.max(maxWeb, webRequests.size()) + 1;
        request.setBookingNumber(nextSeq);
        String prefix = BookingCodeFormatter.prefixForServiceRequest(
                request.getServiceType(),
                request.getCategory(),
                request.getSource()
        );
        request.setBookingCode(BookingCodeFormatter.format(prefix, nextSeq));

        return serviceRequestRepository.save(request);
    }

    public List<ServiceRequest> getUserServiceRequests(Long userId) {
        return serviceRequestRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}
