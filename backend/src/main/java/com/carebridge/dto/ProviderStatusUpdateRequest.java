package com.carebridge.dto;

import com.carebridge.model.enums.ProviderAvailability;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a provider's ONLINE / OFFLINE status.
 */
public class ProviderStatusUpdateRequest {

    @NotNull(message = "Availability status is required (ONLINE or OFFLINE)")
    private ProviderAvailability availability;

    public ProviderAvailability getAvailability() {
        return availability;
    }

    public void setAvailability(ProviderAvailability availability) {
        this.availability = availability;
    }
}
