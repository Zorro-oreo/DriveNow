package com.drivenow.model;

/**
 * Lifecycle states of a {@link Reservation}.
 */
public enum ReservationStatus {
    CONFIRMED,
    AWAITING_DECISION,
    PICKED_UP,
    COMPLETED,
    CANCELLED
}
