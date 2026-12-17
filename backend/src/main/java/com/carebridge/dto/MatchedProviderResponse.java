package com.carebridge.dto;

import com.carebridge.model.ServiceProvider;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.VerificationStatus;

/**
 * Response DTO representing a matched or listed service provider with computed distance and match score.
 */
public class MatchedProviderResponse {

    private Long id;
    private Long userId;
    private String name;
    private String phone;
    private ProviderType providerType;
    private String serviceCategory;
    private Integer experience;
    private String area;
    private String location;
    private Double latitude;
    private Double longitude;
    private ProviderAvailability availability;
    private Double rating;
    private VerificationStatus verificationStatus;
    private Double charges;
    private Double distanceKm;
    private Double matchScore;

    public static MatchedProviderResponse fromEntity(ServiceProvider p, Double distanceKm, Double matchScore) {
        MatchedProviderResponse dto = new MatchedProviderResponse();
        dto.setId(p.getId());
        dto.setUserId(p.getUserId());
        dto.setName(p.getName());
        dto.setPhone(p.getPhone());
        dto.setProviderType(p.getProviderType());
        dto.setServiceCategory(p.getServiceCategory());
        dto.setExperience(p.getExperience());
        dto.setArea(p.getArea());
        dto.setLocation(p.getLocation());
        dto.setLatitude(p.getLatitude());
        dto.setLongitude(p.getLongitude());
        dto.setAvailability(p.getAvailability());
        dto.setRating(p.getRating());
        dto.setVerificationStatus(p.getVerificationStatus());
        dto.setCharges(p.getCharges());
        dto.setDistanceKm(distanceKm);
        dto.setMatchScore(matchScore);
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public ProviderType getProviderType() { return providerType; }
    public void setProviderType(ProviderType providerType) { this.providerType = providerType; }
    public String getServiceCategory() { return serviceCategory; }
    public void setServiceCategory(String serviceCategory) { this.serviceCategory = serviceCategory; }
    public Integer getExperience() { return experience; }
    public void setExperience(Integer experience) { this.experience = experience; }
    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public ProviderAvailability getAvailability() { return availability; }
    public void setAvailability(ProviderAvailability availability) { this.availability = availability; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(VerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public Double getCharges() { return charges; }
    public void setCharges(Double charges) { this.charges = charges; }
    public Double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Double distanceKm) { this.distanceKm = distanceKm; }
    public Double getMatchScore() { return matchScore; }
    public void setMatchScore(Double matchScore) { this.matchScore = matchScore; }
}
