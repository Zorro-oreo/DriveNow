package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.gateway.SandboxPaymentGateway;
import com.drivenow.gateway.SimulatedSmsService;
import com.drivenow.model.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class RentalFlowTest {
    private final DataStore store = DataStore.getInstance();
    private final LocalDate today = LocalDate.now();
    private final Branch branch = new Branch(1, "Cairo", "Cairo", "Main");
    private final Branch destination = new Branch(2, "Hurghada", "Hurghada", "Port");
    private final Customer customer = new Customer(1, "Ali", "123", "a@test", "hash", "salt", "L1");
    private final Staff staff = new Staff(2, "Sam", "456", "s@test", "hash", "salt", "S1", branch);
    private final SimulatedSmsService sms = new SimulatedSmsService();
    private final PricingService pricing = new PricingService(store);
    private final SandboxPaymentGateway gateway = new SandboxPaymentGateway();
    private final ReservationService bookings = new ReservationService(store, pricing, gateway, sms);
    private final MaintenanceScheduler checks = new MaintenanceScheduler(store, bookings, sms, Runnable::run);
    private final RentalService rentals = new RentalService(store, pricing, gateway, bookings, checks);

    private Car car(int rank) {
        CarCategory category = new CarCategory(rank, "Class " + rank, 1200 * rank, 100, 180, rank);
        Car car = new Car("C" + store.getCars().size(), "Test", 2025, 0, CarStatus.AVAILABLE,
                today, 0, category, branch);
        branch.addCar(car);
        store.addCar(car);
        return car;
    }

    private Reservation book(Car car, int day) {
        return bookings.makeReservation(customer, car, branch, destination, today.plusDays(day),
                today.plusDays(day + 2), "1234");
    }

    @Test void declinedLateChargeStillTransfersCarAndFlagsNextBooking() {
        Car car = car(1);
        Reservation r = book(car, 0);
        Reservation future = book(car, 6);
        assertThrows(IllegalArgumentException.class, () -> rentals.recordPickup(staff, r, 5, false));
        rentals.recordPickup(staff, r, 5, true);
        var time = r.getReturnDate().atTime(19, 31);
        assertThrows(InvalidMileageException.class, () -> rentals.recordReturn(staff, r, 4, time, destination, "1234"));
        assertEquals(ReservationStatus.PICKED_UP, r.getStatus());
        rentals.recordReturn(staff, r, 100, time, destination, "0000");
        assertEquals(200, customer.getOutstandingBalance());
        assertEquals(ReservationStatus.COMPLETED, r.getStatus());
        assertFalse(branch.getCars().contains(car));
        assertTrue(destination.getCars().contains(car));
        assertEquals(CarStatus.DUE_FOR_SERVICE, car.getStatus());
        assertEquals(ReservationStatus.AWAITING_DECISION, future.getStatus());
        rentals.startService(staff, car);
        checks.checkServiceStatus();
        assertEquals(CarStatus.IN_SERVICE, car.getStatus());
        rentals.recordService(staff, car, "Oil");
        assertEquals(CarStatus.AVAILABLE, car.getStatus());
        assertEquals(100, car.getKmAtLastService());
        assertSame(car, store.getMaintenanceRecords().getLast().getCar());
        assertEquals(staff.getName(), AuditLog.getInstance().getEntries().getLast().userName());
    }

    @Test void successfulLateFeeIsLinkedAndChargedOnlyOnce() {
        Reservation r = book(car(1), 0);
        rentals.recordPickup(staff, r, 0, true);
        var time = r.getReturnDate().atTime(18, 31);
        rentals.recordReturn(staff, r, 10, time, branch, "1234");
        assertThrows(IllegalStateException.class, () -> rentals.recordReturn(staff, r, 10, time, branch, "1234"));
        assertEquals(2, r.getPayments().size());
        assertEquals(100, r.getPayments().getLast().getAmount());
        assertEquals(r.getNumber(), r.getPayments().getLast().getReservationNumber());
        assertEquals(0, customer.getOutstandingBalance());
    }

    @Test void retryAndRescheduleSkipInclusiveOverlapsWithoutRepeatingTheConflict() {
        Car car = car(1);
        Reservation r = book(car, 8);
        book(car, 2);
        car.setLastServiceDate(today.minusDays(180));
        sms.setOnline(false);
        checks.checkServiceStatus();
        assertTrue(sms.getOutbox().stream().noneMatch(n -> n.getReservation() == r));
        sms.setOnline(true);
        checks.checkServiceStatus();
        assertEquals(1, sms.getOutbox().stream().filter(n -> n.getReservation() == r).count());
        bookings.respondToConflict(r, 9);
        assertEquals(ReservationStatus.AWAITING_DECISION, r.getStatus());
        bookings.respondToConflict(r, 2);
        checks.checkServiceStatus();
        assertEquals(today.plusDays(5), r.getPickupDate());
        assertEquals(today.plusDays(7), r.getReturnDate());
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
    }

    @Test void automaticUpgradeUsesNearestRankAndCanBeRefusedForFullRefund() {
        Car original = car(1);
        Reservation r = book(original, 1);
        double total = r.getTotalPrice();
        car(3);
        Car upgrade = car(2);
        book(car(1), 3);
        original.updateKilometers(100);
        checks.checkServiceStatus();
        assertSame(upgrade, r.getCar());
        assertFalse(original.getReservations().contains(r));
        assertEquals(total, r.getTotalPrice());
        rentals.refuseReplacement(staff, r);
        assertEquals(PaymentType.REFUND, r.getPayments().getLast().getType());
        assertEquals(total, r.getPayments().getLast().getAmount());
    }

    @Test void pendingPickupChecksReplacementMileageBeforeCommitting() {
        Car original = car(1);
        Reservation r = book(original, 0);
        original.updateKilometers(100);
        checks.checkServiceStatus();
        Car replacement = car(1);
        replacement.updateKilometers(20);
        assertThrows(InvalidMileageException.class, () -> rentals.recordPickup(staff, r, 10, true));
        assertSame(original, r.getCar());
        assertEquals(ReservationStatus.AWAITING_DECISION, r.getStatus());
        rentals.recordPickup(staff, r, 20, true);
        assertSame(replacement, r.getCar());
        assertEquals(CarStatus.RENTED, replacement.getStatus());
    }

    @Test void manualReplyPrefersSameClassAndRefundIsNotRepeated() {
        Car original = car(1);
        Reservation first = book(original, 4);
        Reservation second = book(original, 9);
        original.updateKilometers(100);
        checks.checkServiceStatus();
        assertThrows(UnavailableException.class, () -> bookings.respondToConflict(first, 1));
        car(2);
        Car similar = car(1);
        bookings.respondToConflict(first, 1);
        assertSame(similar, first.getCar());
        bookings.respondToConflict(second, 3);
        assertThrows(IllegalStateException.class, () -> bookings.respondToConflict(second, 3));
        assertEquals(ReservationStatus.CANCELLED, second.getStatus());
        assertEquals(2, second.getPayments().size());
        assertEquals(second.getTotalPrice(), second.getPayments().getLast().getAmount());
    }
}
