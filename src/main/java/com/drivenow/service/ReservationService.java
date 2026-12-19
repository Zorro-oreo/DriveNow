package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.gateway.PaymentGateway;
import com.drivenow.gateway.SmsService;
import com.drivenow.model.Branch;
import com.drivenow.model.Car;
import com.drivenow.model.CarCategory;
import com.drivenow.model.CarStatus;
import com.drivenow.model.Customer;
import com.drivenow.model.Payment;
import com.drivenow.model.PaymentType;
import com.drivenow.model.Reservation;
import com.drivenow.model.ReservationStatus;
import com.drivenow.model.Staff;
import com.drivenow.model.User;
import com.drivenow.model.pricing.PriceBreakdown;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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

    public List<Car> searchCars(Branch branch, LocalDate from, LocalDate to) {

        return searchCars(branch, null, from, to);

    }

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

        if (!car.isAvailable(from, to)) {

            throw new UnavailableException(
                    "Car " + car.getPlate() + " is not available for the selected dates.");

        }

        String number = nextReservationNumber();
        Reservation reservation = new Reservation(
                number, customer, car, pickup, ret, from, to);

        PriceBreakdown breakdown = pricing.calculatePrice(reservation);

        Payment payment = gateway.charge(breakdown.getTotal(), cardNumber);

        if (payment == null || !payment.isSuccessful()) {

            throw new PaymentDeclinedException(
                    "Payment was declined. Please check the card details and try again.");

        }

        reservation.confirm();
        reservation.addPayment(payment);
        store.addReservation(reservation);
        customer.addReservation(reservation);
        car.addReservation(reservation);
        store.addPayment(payment);

        audit(customer, "Created reservation " + reservation.getNumber());
        store.save();
        return reservation;

    }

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

    public void cancelWithRefund(Reservation reservation) {
        cancelWithRefund(reservation, null);
    }

    void cancelWithRefund(Reservation reservation, Staff actor) {
        if (reservation == null) {

            throw new IllegalArgumentException("Reservation is required.");

        }
        ReservationStatus status = reservation.getStatus();
        if (status != ReservationStatus.CONFIRMED
                && status != ReservationStatus.AWAITING_DECISION) {

            throw new IllegalStateException(
                    "Reservation cannot be cancelled from status " + status + ".");

        }
        cancelAndAudit(reservation, actor == null ? reservation.getCustomer() : actor);
        store.save();
    }

    private void cancelAndAudit(Reservation reservation, User actor) {
        refundRemaining(reservation);
        reservation.cancel();
        audit(actor, (actor instanceof Staff ? "Replacement refused; cancelled "
                : "Cancelled reservation ") + reservation.getNumber());

    }

    public Reservation modify(Reservation reservation, LocalDate newFrom,
                              LocalDate newTo, Branch newReturnBranch,
                              String cardNumber) {

        return modify(reservation, null, newFrom, newTo, newReturnBranch, cardNumber);

    }

    public Reservation modify(Reservation reservation, LocalDate newFrom,
                              LocalDate newTo, String cardNumber) {

        return modify(reservation, null, newFrom, newTo, null, cardNumber);

    }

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

    /** UC-06: process a reply without repricing a replacement or postponed booking. */
    public void respondToConflict(Reservation r, int option) {
        requireConflict(r);
        switch (option) {
            case 1 -> assignReplacement(r, findReplacement(r), r.getCustomer().getName());
            case 2 -> {
                moveAfterService(r);
                r.confirm();
                String message = r.getNumber() + " moved to " + r.getPickupDate() + " through " + r.getReturnDate();
                audit(r.getCustomer(), message);
                sms.send(r, message);
            }
            case 3 -> {
                cancelAndAudit(r, r.getCustomer());
                sms.send(r, r.getNumber() + " cancelled with a full refund.");
            }
            default -> sendOptions(r);
        }
        store.save();
    }

    void sendOptions(Reservation r) {
        sms.send(r, r.getNumber() + ": car due for service. Reply 1 for a similar car or free upgrade, "
                + "2 for a later date, or 3 to cancel with a full refund.");
    }

    private void requireConflict(Reservation r) {
        if (r == null || r.getStatus() != ReservationStatus.AWAITING_DECISION) {
            throw new IllegalStateException("This reservation is not awaiting a maintenance decision.");
        }
    }

    Car findReplacement(Reservation r) {
        return findReplacement(r, false);
    }

    Car findReplacement(Reservation r, boolean forPickup) {
        requireConflict(r);
        CarCategory wanted = r.getCar().getCategory();
        Car upgrade = null;
        for (Car car : r.getPickupBranch().getCars()) {
            if (forPickup && car.getStatus() != CarStatus.AVAILABLE) continue;
            if (car == r.getCar() || car.getCategory() == null || car.isDueForService()
                    || !car.isAvailable(r.getPickupDate(), r.getReturnDate())) continue;
            CarCategory category = car.getCategory();
            if (category.getId() == wanted.getId()) return car;
            if (category.getRank() > wanted.getRank() && (upgrade == null
                    || category.getRank() < upgrade.getCategory().getRank())) upgrade = car;
        }
        if (upgrade == null) throw new UnavailableException("No replacement available. Choose a later date or refund.");
        return upgrade;
    }

    void assignReplacement(Reservation r, Car car, String actor) {
        boolean upgrade = car.getCategory().getRank() > r.getCar().getCategory().getRank();
        r.setCar(car);
        r.confirm();
        String message = r.getNumber() + " confirmed with " + car.getPlate() + (upgrade ? " (free upgrade)" : "");
        AuditLog.getInstance().log(actor, message);
        sms.send(r, message);
    }

    private void moveAfterService(Reservation r) {
        long length = ChronoUnit.DAYS.between(r.getPickupDate(), r.getReturnDate());
        LocalDate start = LocalDate.now().plusDays(2);
        // The car is blocked today. Check its calendar after service, including both endpoints.
        for (Reservation other : r.getCar().getReservations().stream()
                .sorted(Comparator.comparing(Reservation::getPickupDate)).toList()) {
            if (other == r || other.getStatus() == ReservationStatus.CANCELLED
                    || other.getStatus() == ReservationStatus.COMPLETED) continue;
            if (other.overlaps(start, start.plusDays(length))) start = other.getReturnDate().plusDays(1);
        }
        r.moveDates(start, start.plusDays(length));
    }

}
