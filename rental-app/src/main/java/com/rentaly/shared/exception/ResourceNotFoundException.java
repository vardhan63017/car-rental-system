package com.rentaly.shared.exception;

/**
 * Thrown when something (usually a car, user or booking) cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
