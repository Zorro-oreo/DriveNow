package com.drivenow.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A rental car. Holds its current branch, service data, state and reservations.
 */
public class Car {

    private final String plate;
    private String model;
    private int year;
    private int km;
    private CarStatus status;
    private LocalDate lastServiceDate;
    private int kmAtLastService;
    private CarCategory category;
    private Branch branch;
    private final List<Reservation> reservations = new ArrayList<>();

    public Car(String plate, String model, int year, int km, CarStatus status,
               LocalDate lastServiceDate, int kmAtLastService,
               CarCategory category, Branch branch) {
        this.plate = plate;
        this.model = model;
        this.year = year;
        this.km = km;
        this.status = status == null ? CarStatus.AVAILABLE : status;
        this.lastServiceDate = lastServiceDate;
        this.kmAtLastService = kmAtLastService;
        this.category = category;
        this.branch = branch;
    }

    /**
     * FR-07, FR-22: a car is available when it is not due for service or in
     * service and no active reservation overlaps the requested dates.
     * Overlap includes the boundary dates, so same-day turnaround is blocked.
     */
    public boolean isAvailable(LocalDate from, LocalDate to) {
        return isAvailable(from, to, null);
    }

    /**
     * Same as {@link #isAvailable(LocalDate, LocalDate)} but ignores one
     * reservation (used when modifying a reservation so it does not conflict
     * with itself).
     */
    public boolean isAvailable(LocalDate from, LocalDate to, Reservation ignore) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Pickup and return dates are required.");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("Return date cannot be before pickup date.");
        }
        if (status == CarStatus.DUE_FOR_SERVICE || status == CarStatus.IN_SERVICE) {
            return false;
        }
        for (Reservation reservation : reservations) {
            if (reservation == ignore) {
                continue;
            }
            ReservationStatus s = reservation.getStatus();
            boolean active = s == ReservationStatus.CONFIRMED
                    || s == ReservationStatus.AWAITING_DECISION
                    || s == ReservationStatus.PICKED_UP;
            if (active && reservation.overlaps(from, to)) {
                return false;
            }
        }
        return true;
    }

    /**
     * FR-20, FR-21: due when the kilometre or day interval has been reached.
     */
    public boolean isDueForService() {
        if (category == null) {
            return false;
        }
        if (km - kmAtLastService >= category.getIntervalKm()) {
            return true;
        }
        if (lastServiceDate != null) {
            long days = ChronoUnit.DAYS.between(lastServiceDate, LocalDate.now());
            return days >= category.getIntervalDays();
        }
        return false;
    }

    /**
     * UC-11: updates the odometer after a return (mileage cannot go backwards).
     */
    public void updateKilometers(int newKm) {
        if (newKm < 0) {
            throw new IllegalArgumentException("Mileage cannot be negative.");
        }
        if (newKm < this.km) {
            throw new IllegalArgumentException(
                    "Return mileage cannot be lower than the car's current mileage.");
        }
        this.km = newKm;
    }

    /**
     * FR-12 to FR-14: moves the car between the two branches' car lists.
     */
    public void transferTo(Branch target) {
        if (target == null || target == this.branch) {
            return;
        }
        if (this.branch != null) {
            this.branch.removeCar(this);
        }
        this.branch = target;
        target.addCar(this);
    }

    /**
     * Package-private helper used by {@link Branch#addCar(Car)} to keep both
     * sides of the association in sync without recursion.
     */
    void attachToBranch(Branch branch) {
        this.branch = branch;
    }

    public void addReservation(Reservation reservation) {
        if (reservation == null) {
            return;
        }
        if (!reservations.contains(reservation)) {
            reservations.add(reservation);
        }
    }

    public void removeReservation(Reservation reservation) {
        reservations.remove(reservation);
    }

    public String getPlate() {
        return plate;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public int getKm() {
        return km;
    }

    public CarStatus getStatus() {
        return status;
    }

    public void setStatus(CarStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Car status cannot be null.");
        }
        this.status = status;
    }

    public LocalDate getLastServiceDate() {
        return lastServiceDate;
    }

    public void setLastServiceDate(LocalDate lastServiceDate) {
        this.lastServiceDate = lastServiceDate;
    }

    public int getKmAtLastService() {
        return kmAtLastService;
    }

    public void setKmAtLastService(int kmAtLastService) {
        this.kmAtLastService = kmAtLastService;
    }

    public CarCategory getCategory() {
        return category;
    }

    public void setCategory(CarCategory category) {
        this.category = category;
    }

    public Branch getBranch() {
        return branch;
    }

    public List<Reservation> getReservations() {
        return Collections.unmodifiableList(reservations);
    }
}
