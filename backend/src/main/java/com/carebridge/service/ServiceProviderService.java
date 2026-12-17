package com.carebridge.service;

import com.carebridge.dto.MatchedProviderResponse;
import com.carebridge.dto.ProviderRegisterRequest;
import com.carebridge.dto.ProviderStatusResponse;
import com.carebridge.dto.ProviderUpdateRequest;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.repository.ServiceProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Manages service provider registration, profile updates, ONLINE/OFFLINE availability, and verification status.
 */
@Service
public class ServiceProviderService {

    private final ServiceProviderRepository providerRepository;

    public ServiceProviderService(ServiceProviderRepository providerRepository) {
        this.providerRepository = providerRepository;
    }

    @Transactional
    public MatchedProviderResponse registerProvider(ProviderRegisterRequest request) {
        ServiceProvider provider = new ServiceProvider();
        provider.setUserId(request.getUserId());
        provider.setName(request.getName().trim());
        provider.setPhone(request.getPhone().trim());
        provider.setEmail(request.getEmail());
        provider.setProviderType(request.getProviderType());
        provider.setServiceCategory(request.getServiceCategory().trim());
        provider.setExperience(request.getExperience() != null ? request.getExperience() : 0);
        provider.setArea(request.getArea() != null && !request.getArea().isBlank() ? request.getArea().trim() : "Warangal");
        provider.setLocation(request.getLocation().trim());
        provider.setLatitude(request.getLatitude() != null ? request.getLatitude() : 17.9689);
        provider.setLongitude(request.getLongitude() != null ? request.getLongitude() : 79.5941);
        provider.setAvailability(request.getAvailability() != null ? request.getAvailability() : ProviderAvailability.ONLINE);
        provider.setRating(4.6);
        provider.setVerificationStatus(VerificationStatus.VERIFIED);
        provider.setCharges(request.getCharges() != null ? request.getCharges() : 300.0);

        ServiceProvider saved = providerRepository.save(provider);
        return MatchedProviderResponse.fromEntity(saved, null, null);
    }

    public List<MatchedProviderResponse> getAllProviders(ProviderType type, String category) {
        List<ServiceProvider> providers;
        if (category != null && !category.isBlank()) {
            providers = providerRepository.searchProviders(category.trim(), false);
        } else if (type != null) {
            providers = providerRepository.findByProviderType(type);
        } else {
            providers = providerRepository.findAll();
        }
        return providers.stream()
                .map(p -> MatchedProviderResponse.fromEntity(p, null, null))
                .collect(Collectors.toList());
    }

    public MatchedProviderResponse getProviderById(Long providerId) {
        ServiceProvider provider = findProviderEntity(providerId);
        return MatchedProviderResponse.fromEntity(provider, null, null);
    }

    public MatchedProviderResponse getProviderByUserId(Long userId) {
        ServiceProvider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider profile not found for user ID: " + userId));
        return MatchedProviderResponse.fromEntity(provider, null, null);
    }

    @Transactional
    public MatchedProviderResponse updateProvider(Long providerId, ProviderUpdateRequest request) {
        ServiceProvider provider = findProviderEntity(providerId);

        if (request.getName() != null && !request.getName().isBlank()) {
            provider.setName(request.getName().trim());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            provider.setPhone(request.getPhone().trim());
        }
        if (request.getServiceCategory() != null && !request.getServiceCategory().isBlank()) {
            provider.setServiceCategory(request.getServiceCategory().trim());
        }
        if (request.getExperience() != null) {
            provider.setExperience(request.getExperience());
        }
        if (request.getArea() != null && !request.getArea().isBlank()) {
            provider.setArea(request.getArea().trim());
        }
        if (request.getLocation() != null && !request.getLocation().isBlank()) {
            provider.setLocation(request.getLocation().trim());
        }
        if (request.getLatitude() != null) {
            provider.setLatitude(request.getLatitude());
        }
        if (request.getLongitude() != null) {
            provider.setLongitude(request.getLongitude());
        }
        if (request.getAvailability() != null) {
            provider.setAvailability(request.getAvailability());
        }
        if (request.getCharges() != null) {
            provider.setCharges(request.getCharges());
        }

        ServiceProvider updated = providerRepository.save(provider);
        return MatchedProviderResponse.fromEntity(updated, null, null);
    }

    public ProviderStatusResponse getProviderStatus(Long providerId) {
        ServiceProvider provider = findProviderEntity(providerId);
        return new ProviderStatusResponse(provider.getId(), provider.getName(), provider.getAvailability());
    }

    @Transactional
    public ProviderStatusResponse updateProviderStatus(Long providerId, ProviderAvailability availability) {
        ServiceProvider provider = findProviderEntity(providerId);
        provider.setAvailability(availability);
        ServiceProvider saved = providerRepository.save(provider);
        return new ProviderStatusResponse(saved.getId(), saved.getName(), saved.getAvailability());
    }

    @Transactional
    public MatchedProviderResponse toggleAvailability(Long providerId, boolean available) {
        ServiceProvider provider = findProviderEntity(providerId);
        provider.setAvailability(available ? ProviderAvailability.ONLINE : ProviderAvailability.OFFLINE);
        return MatchedProviderResponse.fromEntity(providerRepository.save(provider), null, null);
    }

    @Transactional
    public MatchedProviderResponse updateVerificationStatus(Long providerId, VerificationStatus status) {
        ServiceProvider provider = findProviderEntity(providerId);
        provider.setVerificationStatus(status);
        return MatchedProviderResponse.fromEntity(providerRepository.save(provider), null, null);
    }

    public ServiceProvider findProviderEntity(Long providerId) {
        return providerRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Service provider not found with ID: " + providerId));
    }
}
