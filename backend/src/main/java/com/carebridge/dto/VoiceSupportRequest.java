package com.carebridge.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload sent from the AI Voice Support UI (spoken transcript or typed problem).
 */
public class VoiceSupportRequest {

    private Long userId;

    @NotBlank(message = "Problem text is required")
    private String spokenText;

    private String location;
    private Double latitude;
    private Double longitude;
    private boolean usingCurrentLocationGps;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getSpokenText() { return spokenText; }
    public void setSpokenText(String spokenText) { this.spokenText = spokenText; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public boolean isUsingCurrentLocationGps() { return usingCurrentLocationGps; }
    public void setUsingCurrentLocationGps(boolean usingCurrentLocationGps) { this.usingCurrentLocationGps = usingCurrentLocationGps; }
}
