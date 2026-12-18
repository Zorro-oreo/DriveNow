package com.drivenow.gateway;

import com.drivenow.model.Payment;
import com.drivenow.model.PaymentType;

import java.time.LocalDateTime;

/**
 * Sandbox payment gateway (FR-27, NFR-06): approves every card except numbers
 * ending in 0000, and never stores the card number.
 */
public class SandboxPaymentGateway implements PaymentGateway {

    private long transactionCounter = 1000L;

    @Override
    public Payment charge(double amount, String cardNumber) {
        if (amount < 0) {
            throw new IllegalArgumentException("Charge amount cannot be negative.");
        }
        String trimmedCard = cardNumber == null ? "" : cardNumber.trim();
        boolean approved = !trimmedCard.isEmpty() && !trimmedCard.endsWith("0000");
        return new Payment(nextTransactionId("TXN"), null, roundMoney(amount),
                LocalDateTime.now(), PaymentType.CHARGE, approved);
    }

    @Override
    public Payment refund(Payment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment to refund is required.");
        }
        boolean refunded = payment.isSuccessful() && payment.getType() == PaymentType.CHARGE;
        return new Payment(nextTransactionId("RFD"), payment.getReservationNumber(),
                roundMoney(payment.getAmount()), LocalDateTime.now(),
                PaymentType.REFUND, refunded);
    }

    @Override
    public Payment refund(String reservationNumber, double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Refund amount cannot be negative.");
        }
        return new Payment(nextTransactionId("RFD"), reservationNumber,
                roundMoney(amount), LocalDateTime.now(), PaymentType.REFUND, true);
    }

    private synchronized String nextTransactionId(String prefix) {
        return prefix + "-" + (++transactionCounter);
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
