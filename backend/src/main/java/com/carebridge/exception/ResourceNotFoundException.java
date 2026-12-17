package com.carebridge.exception;

/**
 * Thrown when a requested entity (User, Provider, Booking, etc.) cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
