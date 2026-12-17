package com.carebridge.dto;

import com.carebridge.model.enums.BookingStatus;
import java.time.LocalDateTime;

/**
 * Enriched booking response including user and provider contact metadata for dashboards.
 */
public class BookingResponse {

    private Long id;
    private Long userId;
    private String userName;
    private String userPhone;
    private Long providerId;
    private String providerName;
    private String providerPhone;
    private String serviceType;
    private String description;
    private String location;
    private BookingStatus status;
    private Long bookingNumber;
    private String bookingCode;
    private Integer userRating;
    private String ratingFeedback;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhone() { return userPhone; }
    public void setUserPhone(String userPhone) { this.userPhone = userPhone; }
    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getProviderPhone() { return providerPhone; }
    public void setProviderPhone(String providerPhone) { this.providerPhone = providerPhone; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }
    public Long getBookingNumber() { return bookingNumber; }
    public void setBookingNumber(Long bookingNumber) { this.bookingNumber = bookingNumber; }
    public String getBookingCode() { return bookingCode; }
    public void setBookingCode(String bookingCode) { this.bookingCode = bookingCode; }
    public Integer getUserRating() { return userRating; }
    public void setUserRating(Integer userRating) { this.userRating = userRating; }
    public String getRatingFeedback() { return ratingFeedback; }
    public void setRatingFeedback(String ratingFeedback) { this.ratingFeedback = ratingFeedback; }
    public LocalDateTime getCreatedDate() { return createdDate; }
    public void setCreatedDate(LocalDateTime createdDate) { this.createdDate = createdDate; }
    public LocalDateTime getUpdatedDate() { return updatedDate; }
    public void setUpdatedDate(LocalDateTime updatedDate) { this.updatedDate = updatedDate; }
}
