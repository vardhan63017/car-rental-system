package com.rentaly.entity;

/**
 * Lifecycle states of a simulated payment session.
 */
public enum PaymentStatus {
    PENDING,
    SUCCESS,
    FAILED,
    EXPIRED,
    CANCELLED
}
