package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.gateway.PaymentGateway;
import com.drivenow.gateway.SmsService;
import com.drivenow.model.Branch;
import com.drivenow.model.Car;
import com.drivenow.model.CarCategory;
import com.drivenow.model.Customer;
import com.drivenow.model.Payment;
import com.drivenow.model.PaymentType;
import com.drivenow.model.Reservation;
import com.drivenow.model.ReservationStatus;
import com.drivenow.model.User;
import com.drivenow.model.pricing.PriceBreakdown;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * UC-03 search, UC-04 make reservation, UC-05 cancel/modify and the shared
 * refund helper used by UC-06 option 3. (UC-06 respondToConflict itself is
 * added by Hossam at the end of this class.)
 */
public class ReservationService {

    private final DataStore store;
    private final PricingService pricing;
    private final PaymentGateway gateway;
    private final SmsService sms;

    public ReservationService(DataStore store, PricingService pricing,
                              PaymentGateway gateway, SmsService sms) {
        this.store = store;
        this.pricing = pricing;
        this.gateway = gateway;
        this.sms = sms;
    }

    /**
     * UC-03 / FR-07: lists cars at a branch that are available for the date
     * range, optionally filtered by category.
     */
    public List<Car> searchCars(Branch branch, CarCategory category,
                                LocalDate from, LocalDate to) {
        if (branch == null) {
            throw new IllegalArgumentException("Branch is required.");
        }
        validateDates(from, to);
        List<Car> result = new ArrayList<>();
        for (Car car : branch.getAvailableCars(from, to)) {
            if (category == null
                    || (car.getCategory() != null
                    && car.getCategory().getId() == category.getId())) {
                result.add(car);
            }
        }
        return result;
    }

    /**
     * UC-03 convenience overload without a category filter.
     */
    public List<Car> searchCars(Branch branch, LocalDate from, LocalDate to) {
        return searchCars(branch, null, from, to);
    }

    /**
     * UC-04 / FR-19: returns the live price breakdown for a prospective
     * reservation without saving anything or charging the card.
     */
    public PriceBreakdown quote(Car car, Branch pickup, Branch ret,
                                LocalDate from, LocalDate to) {
        if (car == null) {
            throw new IllegalArgumentException("Car is required.");
        }
        if (pickup == null || ret == null) {
            throw new IllegalArgumentException("Pickup and return branches are required.");
        }
        validateDates(from, to);
        Reservation temporary = new Reservation(null, null, car, pickup, ret, from, to);
        return pricing.calculatePrice(temporary);
    }

    /**
     * UC-04 / FR-07, FR-19, FR-27, NFR-06: checks availability, calculates
     * the price, charges through the gateway and only then saves the
     * confirmed reservation. If payment is declined nothing is saved.
     */
    public Reservation makeReservation(Customer customer, Car car, Branch pickup,
                                       Branch ret, LocalDate from, LocalDate to,
                                       String cardNumber) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer is required.");
        }
        if (car == null) {
            throw new IllegalArgumentException("Car is required.");
        }
        if (pickup == null || ret == null) {
            throw new IllegalArgumentException("Pickup and return branches are required.");
        }
        validateDates(from, to);

        // 1. Availability check (UC-04 alternative 3a)
        if (!car.isAvailable(from, to)) {
            throw new UnavailableException(
                    "Car " + car.getPlate() + " is not available for the selected dates.");
        }

        // 2. Build the reservation but do not save it yet
        String number = nextReservationNumber();
        Reservation reservation = new Reservation(
                number, customer, car, pickup, ret, from, to);

        // 3. Price it
        PriceBreakdown breakdown = pricing.calculatePrice(reservation);

        // 4. Charge through the gateway interface
        Payment payment = gateway.charge(breakdown.getTotal(), cardNumber);

        // 5. Declined: nothing is saved (UC-04 alternative 8a, NFR-06)
        if (payment == null || !payment.isSuccessful()) {
            throw new PaymentDeclinedException(
                    "Payment was declined. Please check the card details and try again.");
        }

        // 6. Persist only after successful payment
        reservation.confirm();
        reservation.addPayment(payment);
        store.addReservation(reservation);
        customer.addReservation(reservation);
        car.addReservation(reservation);
        store.addPayment(payment);

        // 7. Audit and save
        audit(customer, "Created reservation " + reservation.getNumber());
        store.save();
        return reservation;
    }

    /**
     * UC-05: cancels a CONFIRMED reservation before pickup and refunds all
     * successful charges through the gateway.
     */
    public void cancel(Reservation reservation) {
        if (reservation == null) {
            throw new IllegalArgumentException("Reservation is required.");
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Only a CONFIRMED reservation can be cancelled.");
        }
        cancelWithRefund(reservation);
    }

    /**
     * Refunds the remaining paid amount and cancels the reservation. Shared
     * with UC-06 option 3 (customer chooses a full refund after a maintenance
     * conflict), where the status is AWAITING_DECISION.
     */
    public void cancelWithRefund(Reservation reservation) {
        if (reservation == null) {
            throw new IllegalArgumentException("Reservation is required.");
        }
        ReservationStatus status = reservation.getStatus();
        if (status != ReservationStatus.CONFIRMED
                && status != ReservationStatus.AWAITING_DECISION) {
            throw new IllegalStateException(
                    "Reservation cannot be cancelled from status " + status + ".");
        }
        refundRemaining(reservation);
        reservation.cancel();
        audit(reservation.getCustomer(),
                "Cancelled reservation " + reservation.getNumber());
        store.save();
    }

    /**
     * UC-05: changes the dates and/or return branch of a CONFIRMED
     * reservation, re-quoting and charging or refunding the difference.
     */
    public Reservation modify(Reservation reservation, LocalDate newFrom,
                              LocalDate newTo, Branch newReturnBranch,
                              String cardNumber) {
        return modify(reservation, null, newFrom, newTo, newReturnBranch, cardNumber);
    }

    /**
     * UC-05 convenience overload keeping the same return branch.
     */
    public Reservation modify(Reservation reservation, LocalDate newFrom,
                              LocalDate newTo, String cardNumber) {
        return modify(reservation, null, newFrom, newTo, null, cardNumber);
    }

    /**
     * UC-05: full modify (optional car swap, new dates and/or return branch).
     * Any extra amount is charged before anything changes; a lower price is
     * refunded through the gateway. Nothing changes if the adjustment fails.
     */
    public Reservation modify(Reservation reservation, Car newCar,
                              LocalDate newFrom, LocalDate newTo,
                              Branch newReturnBranch, String cardNumber) {
        if (reservation == null) {
            throw new IllegalArgumentException("Reservation is required.");
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalStateException(
                    "Only a CONFIRMED reservation can be modified.");
        }

        LocalDate from = newFrom != null ? newFrom : reservation.getPickupDate();
        LocalDate to = newTo != null ? newTo : reservation.getReturnDate();
        validateDates(from, to);

        Car targetCar = newCar != null ? newCar : reservation.getCar();
        Branch targetReturn = newReturnBranch != null
                ? newReturnBranch : reservation.getReturnBranch();
        if (targetCar == null || reservation.getPickupBranch() == null || targetReturn == null) {
            throw new IllegalArgumentException("Reservation needs a car, pickup and return branch.");
        }

        boolean sameCar = targetCar == reservation.getCar();
        boolean available = sameCar
                ? targetCar.isAvailable(from, to, reservation)
                : targetCar.isAvailable(from, to);
        if (!available) {
            throw new UnavailableException(
                    "Car " + targetCar.getPlate() + " is not available for the new dates.");
        }

        Reservation quote = new Reservation(reservation.getNumber(),
                reservation.getCustomer(), targetCar, reservation.getPickupBranch(),
                targetReturn, from, to);
        PriceBreakdown breakdown = pricing.calculatePrice(quote);
        double newTotal = breakdown.getTotal();
        double difference = PriceBreakdown.roundMoney(
                newTotal - reservation.getTotalPrice());

        Payment adjustment = null;
        if (difference > 0) {
            adjustment = gateway.charge(difference, cardNumber);
            if (adjustment == null || !adjustment.isSuccessful()) {
                throw new PaymentDeclinedException(
                        "Additional payment of " + difference
                                + " EGP was declined.");
            }
            adjustment.setReservationNumber(reservation.getNumber());
        } else if (difference < 0) {
            double refundAmount = PriceBreakdown.roundMoney(-difference);
            adjustment = gateway.refund(reservation.getNumber(), refundAmount);
            if (adjustment == null || !adjustment.isSuccessful()) {
                throw new IllegalStateException(
                        "Refund of " + refundAmount + " EGP failed.");
            }
        }

        if (!sameCar) {
            reservation.setCar(targetCar);
        }
        reservation.setReturnBranch(targetReturn);
        reservation.moveDates(from, to);
        reservation.setOneWayFee(quote.getOneWayFee());
        reservation.setTotalPrice(newTotal);

        if (adjustment != null) {
            reservation.addPayment(adjustment);
            store.addPayment(adjustment);
        }

        audit(reservation.getCustomer(),
                "Modified reservation " + reservation.getNumber());
        store.save();
        return reservation;
    }

    /**
     * Refunds the net amount the customer has paid, preferring full refunds of
     * each successful charge (FR-11 / UC-05) and falling back to a partial
     * refund when earlier modifications already refunded part of a charge.
     */
    private void refundRemaining(Reservation reservation) {
        double netPaid = 0.0;
        for (Payment payment : reservation.getPayments()) {
            if (!payment.isSuccessful()) {
                continue;
            }
            if (payment.getType() == PaymentType.CHARGE) {
                netPaid += payment.getAmount();
            } else if (payment.getType() == PaymentType.REFUND) {
                netPaid -= payment.getAmount();
            }
        }
        netPaid = PriceBreakdown.roundMoney(netPaid);
        if (netPaid <= 0.0) {
            return;
        }

        for (Payment charge : new ArrayList<>(reservation.getPayments())) {
            if (netPaid <= 0.0) {
                break;
            }
            if (!charge.isSuccessful() || charge.getType() != PaymentType.CHARGE) {
                continue;
            }
            double amount = Math.min(charge.getAmount(), netPaid);
            Payment refund;
            if (Math.abs(amount - charge.getAmount()) < 0.005) {
                refund = gateway.refund(charge);
            } else {
                refund = gateway.refund(reservation.getNumber(), amount);
            }
            if (refund == null || !refund.isSuccessful()) {
                throw new IllegalStateException(
                        "Refund for reservation " + reservation.getNumber() + " failed.");
            }
            refund.setReservationNumber(reservation.getNumber());
            reservation.addPayment(refund);
            store.addPayment(refund);
            netPaid = PriceBreakdown.roundMoney(netPaid - amount);
        }
    }

    private String nextReservationNumber() {
        int max = 1000;
        List<Reservation> reservations = store.getReservations();
        if (reservations != null) {
            for (Reservation reservation : reservations) {
                String number = reservation.getNumber();
                if (number == null) {
                    continue;
                }
                int i = number.length();
                while (i > 0 && Character.isDigit(number.charAt(i - 1))) {
                    i--;
                }
                if (i < number.length()) {
                    try {
                        max = Math.max(max, Integer.parseInt(number.substring(i)));
                    } catch (NumberFormatException ignored) {
                        // Ignore malformed numbers and keep the current maximum
                    }
                }
            }
        }
        return "RES-" + (max + 1);
    }

    private void validateDates(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Pickup and return dates are required.");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException(
                    "Return date cannot be before pickup date.");
        }
    }

    private void audit(User user, String action) {
        AuditLog.getInstance().log(user, action);
    }
}
