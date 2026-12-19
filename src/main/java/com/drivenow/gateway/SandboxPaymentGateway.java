package com.drivenow.gateway;

import com.drivenow.model.Payment;
import com.drivenow.model.PaymentType;
import com.drivenow.util.Validator;

import java.time.LocalDateTime;
import java.util.UUID;

public class SandboxPaymentGateway implements PaymentGateway {

    @Override
    public Payment charge(double amount, String cardNumber) {

        if (amount < 0) {

            throw new IllegalArgumentException("Charge amount cannot be negative.");

        }
        // sandbox rules: the card must be 13-19 digits; numbers ending in 0000 are declined
        String digits = Validator.cardDigits(cardNumber);
        boolean approved = Validator.isValidCard(digits) && !digits.endsWith("0000");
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

    private String nextTransactionId(String prefix) {

        return prefix + "-" + UUID.randomUUID();

    }

    private static double roundMoney(double value) {

        return Math.round(value * 100.0) / 100.0;

    }

}
