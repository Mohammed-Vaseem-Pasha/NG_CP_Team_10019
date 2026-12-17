package com.carebridge.exception;

/**
 * Thrown when client input or state transitions are invalid.
 */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
