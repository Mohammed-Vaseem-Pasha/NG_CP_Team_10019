package com.carebridge.service;

import com.carebridge.dto.CommunityHelperRequest;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.CommunityHelper;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.repository.CommunityHelperRepository;
import com.carebridge.repository.ServiceProviderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages Community Helper registration, search, and availability.
 * Syncs newly registered helpers with the `providers` table so they can also receive bookings.
 */
@Service
public class CommunityHelperService {

    private final CommunityHelperRepository helperRepository;
    private final ServiceProviderRepository providerRepository;

    public CommunityHelperService(
            CommunityHelperRepository helperRepository,
            ServiceProviderRepository providerRepository
    ) {
        this.helperRepository = helperRepository;
        this.providerRepository = providerRepository;
    }

    @Transactional
    public CommunityHelper registerHelper(CommunityHelperRequest request) {
        // Also create a corresponding ServiceProvider entry so bookings work uniformly
        ServiceProvider provider = new ServiceProvider();
        provider.setName(request.getName().trim());
        provider.setPhone(request.getPhone().trim());
        provider.setProviderType(ProviderType.COMMUNITY_HELPER);
        provider.setServiceCategory("Community Helper - " + request.getSkills().trim());
        provider.setExperience(1);
        provider.setArea("Warangal");
        provider.setLocation(request.getLocation().trim());
        provider.setLatitude(request.getLatitude() != null ? request.getLatitude() : 17.9689);
        provider.setLongitude(request.getLongitude() != null ? request.getLongitude() : 79.5941);
        boolean isAvailable = request.getAvailability() == null || request.getAvailability();
        provider.setAvailability(isAvailable ? ProviderAvailability.ONLINE : ProviderAvailability.OFFLINE);
        provider.setRating(4.7);
        provider.setVerificationStatus(VerificationStatus.VERIFIED);
        provider.setCharges(request.getCharges());

        ServiceProvider savedProvider = providerRepository.save(provider);

        CommunityHelper helper = new CommunityHelper();
        helper.setProviderId(savedProvider.getId());
        helper.setName(request.getName().trim());
        helper.setPhone(request.getPhone().trim());
        helper.setSkills(request.getSkills().trim());
        helper.setLocation(request.getLocation().trim());
        helper.setLatitude(savedProvider.getLatitude());
        helper.setLongitude(savedProvider.getLongitude());
        helper.setCharges(request.getCharges());
        helper.setAvailability(isAvailable);
        helper.setRating(4.7);

        return helperRepository.save(helper);
    }

    public List<CommunityHelper> listHelpers(String skill, String location) {
        if ((skill == null || skill.isBlank()) && (location == null || location.isBlank())) {
            return helperRepository.findAll();
        }
        return helperRepository.searchHelpers(skill, location);
    }

    @Transactional
    public CommunityHelper updateAvailability(Long helperId, boolean available) {
        CommunityHelper helper = helperRepository.findById(helperId)
                .orElseThrow(() -> new ResourceNotFoundException("Community helper not found with ID: " + helperId));
        helper.setAvailability(available);
        if (helper.getProviderId() != null) {
            providerRepository.findById(helper.getProviderId()).ifPresent(p -> {
                p.setAvailability(available ? ProviderAvailability.ONLINE : ProviderAvailability.OFFLINE);
                providerRepository.save(p);
            });
        }
        return helperRepository.save(helper);
    }
}
