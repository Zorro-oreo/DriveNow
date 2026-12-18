package com.drivenow.gateway;

import com.drivenow.model.Payment;

/**
 * Abstraction over the payment provider (NFR-07). The rest of the system
 * depends only on this interface; a real provider can replace the sandbox
 * implementation without touching services or UI.
 */
public interface PaymentGateway {

    /**
     * Charges the given amount to a card. The card number is never stored.
     */
    Payment charge(double amount, String cardNumber);

    /**
     * Refunds a previous successful charge in full.
     */
    Payment refund(Payment payment);

    /**
     * Refunds a partial amount for a reservation (used when modifying a
     * reservation lowers its total price).
     */
    default Payment refund(String reservationNumber, double amount) {
        throw new UnsupportedOperationException(
                "This payment gateway does not support partial refunds.");
    }
}
