package com.carebridge.dto;

import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class ProviderRegisterRequest {

    private Long userId;

    @NotBlank(message = "Provider name is required")
    private String name;

    @NotBlank(message = "Phone is required")
    private String phone;

    private String email;

    @NotNull(message = "Provider type is required")
    private ProviderType providerType;

    @NotBlank(message = "Service category is required")
    private String serviceCategory;

    private Integer experience = 0;

    private String area;

    @NotBlank(message = "Location is required")
    private String location;

    private Double latitude;
    private Double longitude;
    private ProviderAvailability availability = ProviderAvailability.ONLINE;
    private Double charges = 0.0;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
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
    public Double getCharges() { return charges; }
    public void setCharges(Double charges) { this.charges = charges; }
}
