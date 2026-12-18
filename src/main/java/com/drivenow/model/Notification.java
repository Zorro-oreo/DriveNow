package com.drivenow.model;

import java.time.LocalDateTime;

/**
 * Record of an SMS notification sent to a customer (UC-21, UC-22).
 */
public class Notification {

    private final int id;
    private final Customer customer;
    private final Reservation reservation;
    private final String message;
    private final LocalDateTime sentAt;
    private boolean delivered;

    public Notification(int id, Customer customer, Reservation reservation,
                        String message, LocalDateTime sentAt, boolean delivered) {
        this.id = id;
        this.customer = customer;
        this.reservation = reservation;
        this.message = message;
        this.sentAt = sentAt;
        this.delivered = delivered;
    }

    public Notification(int id, Customer customer, Reservation reservation,
                        String message, LocalDateTime sentAt) {
        this(id, customer, reservation, message, sentAt, false);
    }

    public void markDelivered() {
        this.delivered = true;
    }

    public int getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public boolean isDelivered() {
        return delivered;
    }
}
