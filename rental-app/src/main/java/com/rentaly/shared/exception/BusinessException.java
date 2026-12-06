package com.rentaly.shared.exception;

/**
 * Thrown when the user does something that is not allowed by the business
 * rules (for example booking an already booked car, or cancelling a
 * completed booking). The message is safe to show to the user.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
