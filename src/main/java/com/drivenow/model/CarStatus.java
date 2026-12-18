package com.drivenow.model;

/**
 * Lifecycle states of a {@link Car} (FR-22, FR-24).
 */
public enum CarStatus {
    AVAILABLE,
    RENTED,
    DUE_FOR_SERVICE,
    IN_SERVICE
}
