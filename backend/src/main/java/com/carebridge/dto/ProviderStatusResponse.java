package com.carebridge.dto;

import com.carebridge.model.enums.ProviderAvailability;

/**
 * Response payload for GET/PUT /api/providers/{id}/status.
 */
public class ProviderStatusResponse {

    private Long providerId;
    private String name;
    private ProviderAvailability availability;

    public ProviderStatusResponse() {
    }

    public ProviderStatusResponse(Long providerId, String name, ProviderAvailability availability) {
        this.providerId = providerId;
        this.name = name;
        this.availability = availability;
    }

    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ProviderAvailability getAvailability() { return availability; }
    public void setAvailability(ProviderAvailability availability) { this.availability = availability; }
}
