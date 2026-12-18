package com.drivenow.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A booking linking a customer, a car, pickup/return branches, dates, prices
 * and payments. Status can only be changed through the transition methods
 * below; there is no public status setter (encapsulation).
 */
public class Reservation {

    /** Cars are due back at 18:00 on the return date (FR-11). */
    public static final LocalTime DUE_TIME = LocalTime.of(18, 0);
    /** 30 minutes of grace before a late fee starts (FR-11). */
    public static final int GRACE_MINUTES = 30;

    private final String number;
    private Customer customer;
    private Car car;
    private Branch pickupBranch;
    private Branch returnBranch;
    private LocalDate pickupDate;
    private LocalDate returnDate;
    private LocalDateTime actualReturnTime;
    private int pickupKm;
    private int returnKm;
    private double totalPrice;
    private double oneWayFee;
    private double lateFee;
    private ReservationStatus status;
    private final List<Payment> payments = new ArrayList<>();

    /**
     * Creates a not-yet-confirmed reservation. Used while quoting and before
     * payment succeeds; it is not attached to the car or customer yet.
     */
    public Reservation(String number, Customer customer, Car car,
                       Branch pickupBranch, Branch returnBranch,
                       LocalDate pickupDate, LocalDate returnDate) {
        this.number = number;
        this.customer = customer;
        this.car = car;
        this.pickupBranch = pickupBranch;
        this.returnBranch = returnBranch;
        this.pickupDate = pickupDate;
        this.returnDate = returnDate;
        this.status = null;
    }

    /**
     * Full constructor used when loading an existing reservation from the
     * database. Linking a loaded reservation with a status also restores the
     * car/customer reservation collections.
     */
    public Reservation(String number, Customer customer, Car car,
                       Branch pickupBranch, Branch returnBranch,
                       LocalDate pickupDate, LocalDate returnDate,
                       LocalDateTime actualReturnTime, int pickupKm, int returnKm,
                       double totalPrice, double oneWayFee, double lateFee,
                       ReservationStatus status) {
        this.number = number;
        this.customer = customer;
        this.car = car;
        this.pickupBranch = pickupBranch;
        this.returnBranch = returnBranch;
        this.pickupDate = pickupDate;
        this.returnDate = returnDate;
        this.actualReturnTime = actualReturnTime;
        this.pickupKm = pickupKm;
        this.returnKm = returnKm;
        this.totalPrice = totalPrice;
        this.oneWayFee = oneWayFee;
        this.lateFee = lateFee;
        this.status = status;
        if (status != null && car != null) {
            car.addReservation(this);
        }
        if (status != null && customer != null) {
            customer.addReservation(this);
        }
    }

    /**
     * UC-04: called after a successful payment. Also resolves an
     * AWAITING_DECISION reservation back to CONFIRMED for options 1 and 2.
     */
    public void confirm() {
        if (status == ReservationStatus.CONFIRMED) {
            return;
        }
        if (status != null && status != ReservationStatus.AWAITING_DECISION) {
            throw new IllegalStateException(
                    "Reservation cannot be confirmed from status " + status + ".");
        }
        this.status = ReservationStatus.CONFIRMED;
    }

    /**
     * UC-05: cancels a confirmed reservation (or one awaiting a conflict
     * decision when the customer chooses a refund).
     */
    public void cancel() {
        if (status != ReservationStatus.CONFIRMED
                && status != ReservationStatus.AWAITING_DECISION) {
            throw new IllegalStateException(
                    "Reservation cannot be cancelled from status " + status + ".");
        }
        this.status = ReservationStatus.CANCELLED;
    }

    /**
     * UC-10: guard enforced by the state diagram - only CONFIRMED can be
     * picked up.
     */
    public void markPickedUp(int km) {
        if (status != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Only a CONFIRMED reservation can be picked up.");
        }
        if (km < 0) {
            throw new IllegalArgumentException("Pickup mileage cannot be negative.");
        }
        this.pickupKm = km;
        this.status = ReservationStatus.PICKED_UP;
    }

    /**
     * UC-11: completes a picked-up reservation with its return mileage and time.
     */
    public void complete(int returnKm, LocalDateTime returnTime) {
        if (status != ReservationStatus.PICKED_UP) {
            throw new IllegalStateException(
                    "Only a PICKED_UP reservation can be completed.");
        }
        if (returnKm < pickupKm) {
            throw new IllegalArgumentException(
                    "Return mileage cannot be lower than pickup mileage.");
        }
        if (returnTime == null) {
            throw new IllegalArgumentException("Return time is required.");
        }
        this.returnKm = returnKm;
        this.actualReturnTime = returnTime;
        this.status = ReservationStatus.COMPLETED;
    }

    /**
     * UC-21: scheduler moves a CONFIRMED reservation to AWAITING_DECISION
     * when its car becomes due for service.
     */
    public void markAwaitingDecision() {
        if (status != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Only a CONFIRMED reservation can await a maintenance decision.");
        }
        this.status = ReservationStatus.AWAITING_DECISION;
    }

    /**
     * UC-06 option 2: moves the booking to new dates (same car and length).
     */
    public void moveDates(LocalDate newPickupDate, LocalDate newReturnDate) {
        if (newPickupDate == null || newReturnDate == null) {
            throw new IllegalArgumentException("Pickup and return dates are required.");
        }
        if (newReturnDate.isBefore(newPickupDate)) {
            throw new IllegalArgumentException(
                    "Return date cannot be before pickup date.");
        }
        this.pickupDate = newPickupDate;
        this.returnDate = newReturnDate;
    }

    /**
     * UC-06 option 1: swaps the car and keeps both cars' reservation lists
     * consistent.
     */
    public void setCar(Car newCar) {
        if (newCar == this.car) {
            return;
        }
        if (this.car != null) {
            this.car.removeReservation(this);
        }
        this.car = newCar;
        if (newCar != null) {
            newCar.addReservation(this);
        }
    }

    public void setReturnBranch(Branch returnBranch) {
        this.returnBranch = returnBranch;
    }

    /**
     * Adds a payment to this reservation and stamps it with the reservation
     * number so the payments table can link back.
     */
    public void addPayment(Payment payment) {
        if (payment == null) {
            return;
        }
        if (payment.getReservationNumber() == null) {
            payment.setReservationNumber(number);
        }
        if (!payments.contains(payment)) {
            payments.add(payment);
        }
    }

    /**
     * FR-12: true when the car is returned to a branch different from pickup.
     */
    public boolean isOneWay() {
        if (pickupBranch == null || returnBranch == null) {
            return false;
        }
        return pickupBranch.getId() != returnBranch.getId();
    }

    /** Date/time after which a late fee applies (18:00 + 30 min grace). */
    public LocalDateTime lateFeeStart() {
        return returnDate.atTime(DUE_TIME).plusMinutes(GRACE_MINUTES);
    }

    /**
     * FR-11: true once the actual return is past the 30-minute grace period.
     */
    public boolean isLate() {
        return actualReturnTime != null
                && actualReturnTime.isAfter(lateFeeStart());
    }

    /**
     * FR-07 overlap test, boundary inclusive: no same-day turnaround.
     */
    public boolean overlaps(LocalDate from, LocalDate to) {
        return !(returnDate.isBefore(from) || to.isBefore(pickupDate));
    }

    public boolean overlaps(Reservation other) {
        return overlaps(other.pickupDate, other.returnDate);
    }

    /** Number of billed days, at least 1. */
    public long getDays() {
        long days = ChronoUnit.DAYS.between(pickupDate, returnDate);
        return Math.max(days, 1);
    }

    public String getNumber() {
        return number;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public Car getCar() {
        return car;
    }

    public Branch getPickupBranch() {
        return pickupBranch;
    }

    public void setPickupBranch(Branch pickupBranch) {
        this.pickupBranch = pickupBranch;
    }

    public Branch getReturnBranch() {
        return returnBranch;
    }

    public LocalDate getPickupDate() {
        return pickupDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public LocalDateTime getActualReturnTime() {
        return actualReturnTime;
    }

    public int getPickupKm() {
        return pickupKm;
    }

    public int getReturnKm() {
        return returnKm;
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(double totalPrice) {
        this.totalPrice = totalPrice;
    }

    public double getOneWayFee() {
        return oneWayFee;
    }

    public void setOneWayFee(double oneWayFee) {
        this.oneWayFee = oneWayFee;
    }

    public double getLateFee() {
        return lateFee;
    }

    public void setLateFee(double lateFee) {
        this.lateFee = lateFee;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }
}
