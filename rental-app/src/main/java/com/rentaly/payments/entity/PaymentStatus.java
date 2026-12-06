package com.rentaly.payments.entity;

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
