package com.drivenow.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Customer / kiosk user. Owns reservations and any unpaid balance.
 */
public class Customer extends User {

    private final String licenseNumber;
    private double outstandingBalance;
    private final List<Reservation> reservations = new ArrayList<>();

    public Customer(int id, String name, String phone, String email,
                    String passwordHash, String salt, String licenseNumber,
                    double outstandingBalance) {
        super(id, name, phone, email, passwordHash, salt);
        this.licenseNumber = licenseNumber;
        this.outstandingBalance = outstandingBalance;
    }

    public Customer(int id, String name, String phone, String email,
                    String passwordHash, String salt, String licenseNumber) {
        this(id, name, phone, email, passwordHash, salt, licenseNumber, 0.0);
    }

    @Override
    public String getRole() {
        return "CUSTOMER";
    }

    /**
     * Adds a reservation to this customer's history without creating duplicates.
     */
    public void addReservation(Reservation reservation) {
        if (reservation == null) {
            return;
        }
        if (!reservations.contains(reservation)) {
            reservations.add(reservation);
        }
        if (reservation.getCustomer() != this) {
            reservation.setCustomer(this);
        }
    }

    /**
     * Adds an unpaid amount (for example an uncollected late fee) to the balance.
     */
    public void addToBalance(double amount) {
        if (amount == 0.0) {
            return;
        }
        this.outstandingBalance = roundMoney(this.outstandingBalance + amount);
    }

    private static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public double getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(double outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public List<Reservation> getReservations() {
        return Collections.unmodifiableList(reservations);
    }
}
