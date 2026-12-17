package com.carebridge.dto;

import com.carebridge.model.Driver;
import com.carebridge.model.enums.TravelVehicleType;
import java.util.List;

/**
 * Preview of a Warangal-only travel route, validation result, distance/ETA, and nearby Warangal drivers.
 */
public class TravelRoutePreviewResponse {

    private boolean valid;
    private boolean routeAvailable;
    private String message;
    private TravelVehicleType vehicleType;
    private String pickupLocation;
    private String destinationLocation;
    private String pickupArea;
    private String pickupAddress;
    private Double pickupLatitude;
    private Double pickupLongitude;
    private String destinationArea;
    private String destinationAddress;
    private Double destinationLatitude;
    private Double destinationLongitude;
    private String distance;
    private String estimatedTime;
    private Double distanceKm;
    private Integer estimatedMinutes;
    private Double estimatedFare;
    private List<Driver> nearbyDrivers;

    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }
    public boolean isRouteAvailable() { return routeAvailable; }
    public void setRouteAvailable(boolean routeAvailable) { this.routeAvailable = routeAvailable; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public TravelVehicleType getVehicleType() { return vehicleType; }
    public void setVehicleType(TravelVehicleType vehicleType) { this.vehicleType = vehicleType; }
    public String getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(String pickupLocation) { this.pickupLocation = pickupLocation; }
    public String getDestinationLocation() { return destinationLocation; }
    public void setDestinationLocation(String destinationLocation) { this.destinationLocation = destinationLocation; }
    public String getPickupArea() { return pickupArea; }
    public void setPickupArea(String pickupArea) { this.pickupArea = pickupArea; }
    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }
    public Double getPickupLatitude() { return pickupLatitude; }
    public void setPickupLatitude(Double pickupLatitude) { this.pickupLatitude = pickupLatitude; }
    public Double getPickupLongitude() { return pickupLongitude; }
    public void setPickupLongitude(Double pickupLongitude) { this.pickupLongitude = pickupLongitude; }
    public String getDestinationArea() { return destinationArea; }
    public void setDestinationArea(String destinationArea) { this.destinationArea = destinationArea; }
    public String getDestinationAddress() { return destinationAddress; }
    public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }
    public Double getDestinationLatitude() { return destinationLatitude; }
    public void setDestinationLatitude(Double destinationLatitude) { this.destinationLatitude = destinationLatitude; }
    public Double getDestinationLongitude() { return destinationLongitude; }
    public void setDestinationLongitude(Double destinationLongitude) { this.destinationLongitude = destinationLongitude; }
    public String getDistance() { return distance; }
    public void setDistance(String distance) { this.distance = distance; }
    public String getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(String estimatedTime) { this.estimatedTime = estimatedTime; }
    public Double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Double distanceKm) { this.distanceKm = distanceKm; }
    public Integer getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(Integer estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }
    public Double getEstimatedFare() { return estimatedFare; }
    public void setEstimatedFare(Double estimatedFare) { this.estimatedFare = estimatedFare; }
    public List<Driver> getNearbyDrivers() { return nearbyDrivers; }
    public void setNearbyDrivers(List<Driver> nearbyDrivers) { this.nearbyDrivers = nearbyDrivers; }
}
