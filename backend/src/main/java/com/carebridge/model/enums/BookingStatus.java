package com.carebridge.model.enums;

/**
 * Lifecycle states of a booking from creation to completion.
 */
public enum BookingStatus {
    REQUEST_CREATED,
    PROVIDER_SELECTED,
    ACCEPTED,
    SERVICE_STARTED,
    COMPLETED,
    REJECTED,
    CANCELLED
}
