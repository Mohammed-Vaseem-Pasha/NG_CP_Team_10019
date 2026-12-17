package com.carebridge.model.enums;

/**
 * Lifecycle states for a travel ride booking:
 * REQUESTED -> DRIVER_ASSIGNED -> DRIVER_ARRIVED -> ONGOING -> COMPLETED.
 */
public enum TravelBookingStatus {
    REQUESTED,
    DRIVER_ASSIGNED,
    DRIVER_ARRIVED,
    ONGOING,
    COMPLETED,
    REJECTED,
    CANCELLED,
    // Kept for backward compatibility with any previously saved rows
    BOOKED,
    CONFIRMED,
    ON_THE_WAY
}
