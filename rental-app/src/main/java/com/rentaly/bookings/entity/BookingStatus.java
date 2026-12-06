package com.rentaly.bookings.entity;

/**
 * The lifecycle of a booking.
 *
 *   PENDING   -> created by the customer, waiting for an admin decision
 *   CONFIRMED -> approved by the admin
 *   REJECTED  -> refused by the admin
 *   CANCELLED -> cancelled by the customer
 *   COMPLETED -> rental period finished, closed by the admin
 */
public enum BookingStatus {
    PENDING,
    CONFIRMED,
    REJECTED,
    CANCELLED,
    COMPLETED
}
