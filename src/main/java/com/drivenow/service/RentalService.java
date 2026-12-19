package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.gateway.PaymentGateway;
import com.drivenow.model.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class RentalService {
    private final DataStore store;
    private final PricingService pricing;
    private final PaymentGateway gateway;
    private final ReservationService reservations;
    private final MaintenanceScheduler scheduler;
    private final AuditLog audit = AuditLog.getInstance();

    public RentalService(DataStore store, PricingService pricing, PaymentGateway gateway,
                         ReservationService reservations, MaintenanceScheduler scheduler) {
        this.store = store;
        this.pricing = pricing;
        this.gateway = gateway;
        this.reservations = reservations;
        this.scheduler = scheduler;
    }

    /** UC-10: verify the license and odometer before committing a pickup or replacement. */
    public void recordPickup(Staff staff, Reservation r, int km, boolean licenseVerified) {
        if (staff == null || r == null) throw new IllegalArgumentException("Staff and reservation are required.");
        if (!licenseVerified) throw new IllegalArgumentException("Verify the driver's license before pickup.");
        boolean pending = r.getStatus() == ReservationStatus.AWAITING_DECISION;
        Car car = pending ? reservations.findReplacement(r, true) : r.getCar();
        if (car.getStatus() != CarStatus.AVAILABLE || car.isDueForService()
                || car.getBranch() != r.getPickupBranch()) {
            throw new UnavailableException("Car is not ready at the pickup branch.");
        }
        if (km < car.getKm()) throw new InvalidMileageException("Pickup mileage is below the car's odometer.");
        if (pending) reservations.assignReplacement(r, car, staff.getName());
        r.markPickedUp(km);
        car.updateKilometers(km);
        car.setStatus(CarStatus.RENTED);
        audit.log(staff, "Picked up " + car.getPlate() + " for " + r.getNumber() + " at " + km + " km");
        store.save();
    }

    /** UC-10, FR-26: refund a replacement refused at the counter. */
    public void refuseReplacement(Staff staff, Reservation r) {
        if (staff == null) throw new IllegalArgumentException("Staff is required.");
        reservations.cancelWithRefund(r, staff);
    }

    /** UC-11, FR-10–14: close a rental even when a late charge is declined. */
    public void recordReturn(Staff staff, Reservation r, int returnKm, LocalDateTime returnTime,
                             Branch returnBranch, String cardNumber) {
        if (staff == null || r == null || returnTime == null || returnBranch == null) {
            throw new IllegalArgumentException("Staff, reservation, return time and branch are required.");
        }
        Car car = r.getCar();
        if (returnKm < Math.max(r.getPickupKm(), car.getKm())) {
            throw new InvalidMileageException("Return mileage cannot be below pickup or current mileage.");
        }
        if (returnTime.toLocalDate().isBefore(r.getPickupDate())) {
            throw new IllegalArgumentException("Return cannot be before pickup.");
        }
        r.complete(returnKm, returnTime);
        if (r.isLate()) {
            double fee = pricing.calculateLateFee(r);
            Payment payment;
            try {
                payment = gateway.charge(fee, cardNumber);
            } catch (PaymentDeclinedException declined) {
                payment = null;
            }
            if (payment != null && payment.isSuccessful()) {
                r.addPayment(payment);
                store.addPayment(payment);
                audit.log(staff, r.getNumber() + " charged late fee of " + fee + " EGP");
            } else {
                r.getCustomer().addToBalance(fee);
                audit.log(staff, r.getNumber() + " unpaid late fee of " + fee + " EGP added to balance");
            }
        }
        r.setReturnBranch(returnBranch);
        if (car.getBranch() != returnBranch) car.transferTo(returnBranch);
        car.updateKilometers(returnKm);
        if (car.isDueForService()) scheduler.markDue(car);
        else car.setStatus(CarStatus.AVAILABLE);
        audit.log(staff, "Returned " + r.getNumber() + " to " + returnBranch.getName() + " at " + returnKm + " km");
        store.save();
    }

    /** UC-23: begin work on a due car. */
    public void startService(Staff staff, Car car) {
        if (staff == null || car == null) throw new IllegalArgumentException("Staff and car are required.");
        if (car.getStatus() != CarStatus.DUE_FOR_SERVICE) throw new IllegalStateException("Car is not due for service.");
        car.setStatus(CarStatus.IN_SERVICE);
        audit.log(staff, "Started service for " + car.getPlate());
        store.save();
    }

    /** UC-23: record completed work and reset both service intervals. */
    public void recordService(Staff staff, Car car, String notes) {
        if (staff == null || car == null) throw new IllegalArgumentException("Staff and car are required.");
        if (car.getStatus() != CarStatus.IN_SERVICE) throw new IllegalStateException("Start service first.");
        int id = store.getMaintenanceRecords().stream().mapToInt(MaintenanceRecord::getId).max().orElse(0) + 1;
        LocalDate today = LocalDate.now();
        store.addMaintenanceRecord(new MaintenanceRecord(id, car, today, car.getKm(), notes));
        car.setLastServiceDate(today);
        car.setKmAtLastService(car.getKm());
        car.setStatus(CarStatus.AVAILABLE);
        audit.log(staff, "Completed service for " + car.getPlate() + " at " + car.getKm() + " km");
        store.save();
    }
}
