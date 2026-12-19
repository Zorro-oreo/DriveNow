package com.drivenow.service;

import com.drivenow.data.AuditLog;
import com.drivenow.data.DataStore;
import com.drivenow.gateway.SmsService;
import com.drivenow.model.Car;
import com.drivenow.model.CarStatus;
import com.drivenow.model.Reservation;
import com.drivenow.model.ReservationStatus;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class MaintenanceScheduler implements AutoCloseable {
    private final DataStore store;
    private final ReservationService reservations;
    private final SmsService sms;
    private final AuditLog audit = AuditLog.getInstance();
    private final Executor dispatcher;
    private ScheduledExecutorService timer;

    public MaintenanceScheduler(DataStore store, ReservationService reservations, SmsService sms, Executor dispatcher) {
        this.store = store;
        this.reservations = reservations;
        this.sms = sms;
        this.dispatcher = dispatcher;
    }

    /** UC-21, UC-23: retry delivery, flag due cars and handle unanswered requests. */
    public void checkServiceStatus() {
        sms.retryPending();
        int count = 0;
        for (Car car : store.getCars()) {
            // Only transition once: option 2 reconfirms the same car for after service.
            if (car.getStatus() == CarStatus.AVAILABLE && car.isDueForService()) {
                markDue(car);
                count++;
            }
        }
        audit.log("Scheduler", "Service check: " + count + " newly due cars");
        autoAssignReplacements();
    }

    void markDue(Car car) {
        car.setStatus(CarStatus.DUE_FOR_SERVICE);
        audit.log("Scheduler", car.getPlate() + " due for service");
        for (Reservation r : car.getReservations()) {
            if (r.getStatus() == ReservationStatus.CONFIRMED && !r.getPickupDate().isBefore(LocalDate.now())) {
                r.markAwaitingDecision();
                audit.log("Scheduler", r.getNumber() + " awaiting maintenance decision");
                reservations.sendOptions(r);
            }
        }
    }

    /** FR-26: with date-only pickups, process today's and tomorrow's outstanding decisions. */
    public void autoAssignReplacements() {
        LocalDate today = LocalDate.now();
        for (Reservation r : store.getReservations()) {
            if (r.getStatus() != ReservationStatus.AWAITING_DECISION || r.getPickupDate().isBefore(today)
                    || r.getPickupDate().isAfter(today.plusDays(1))) continue;
            try {
                reservations.assignReplacement(r, reservations.findReplacement(r), "Scheduler");
            } catch (UnavailableException e) {
                audit.log("Scheduler", r.getNumber() + ": " + e.getMessage());
            }
        }
        store.save();
    }

    /** UC-21: schedule at 02:00 local time, dispatching on the store owner's thread. */
    public synchronized void start() {
        if (timer != null) return;
        timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("service-check").factory());
        scheduleNext();
    }

    private synchronized void scheduleNext() {
        if (timer == null) return;
        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime next = now.toLocalDate().atTime(2, 0).atZone(now.getZone());
        if (!next.isAfter(now)) next = next.plusDays(1);
        timer.schedule(() -> {
            scheduleNext();
            dispatcher.execute(this::checkServiceStatus);
        }, Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS);
    }

    /** UC-21: stop the timer at application shutdown. */
    @Override
    public synchronized void close() {
        if (timer != null) timer.shutdownNow();
        timer = null;
    }
}
