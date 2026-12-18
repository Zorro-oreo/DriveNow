package com.drivenow.service;

/**
 * Thrown when the payment gateway declines a charge (UC-04 alternative 8a,
 * NFR-06: nothing is saved when payment fails).
 */
public class PaymentDeclinedException extends RuntimeException {

    public PaymentDeclinedException(String message) {
        super(message);
    }
}
