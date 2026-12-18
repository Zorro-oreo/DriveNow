package com.drivenow.service;

/**
 * Thrown when a selected car is not available for the requested dates
 * (UC-04 alternative 3a).
 */
public class UnavailableException extends RuntimeException {

    public UnavailableException(String message) {
        super(message);
    }
}
