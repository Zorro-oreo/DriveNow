package com.drivenow.gateway;

import com.drivenow.model.Payment;

public interface PaymentGateway {

    Payment charge(double amount, String cardNumber);

    Payment refund(Payment payment);

    default Payment refund(String reservationNumber, double amount) {

        throw new UnsupportedOperationException(
                "This payment gateway does not support partial refunds.");

    }

}
