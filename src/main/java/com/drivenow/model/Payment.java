package com.drivenow.model;

import java.time.LocalDateTime;

/**
 * A single charge or refund transaction. Card numbers are never stored
 * (FR-27, NFR-04).
 */
public class Payment {

    private final String transactionId;
    private String reservationNumber;
    private final double amount;
    private final LocalDateTime date;
    private final PaymentType type;
    private final boolean successful;

    public Payment(String transactionId, String reservationNumber, double amount,
                   LocalDateTime date, PaymentType type, boolean successful) {
        this.transactionId = transactionId;
        this.reservationNumber = reservationNumber;
        this.amount = amount;
        this.date = date;
        this.type = type;
        this.successful = successful;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getReservationNumber() {
        return reservationNumber;
    }

    public void setReservationNumber(String reservationNumber) {
        this.reservationNumber = reservationNumber;
    }

    public double getAmount() {
        return amount;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public PaymentType getType() {
        return type;
    }

    public boolean isSuccessful() {
        return successful;
    }
}
