package com.carebridge.dto;

import com.carebridge.model.enums.ProviderAvailability;

public class ProviderUpdateRequest {

    private String name;
    private String phone;
    private String serviceCategory;
    private Integer experience;
    private String area;
    private String location;
    private Double latitude;
    private Double longitude;
    private ProviderAvailability availability;
    private Double charges;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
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
