package com.carebridge.exception;

/**
 * Thrown when login credentials are invalid or access is unauthorized.
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
