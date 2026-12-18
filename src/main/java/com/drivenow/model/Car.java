package com.drivenow.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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

    public boolean isAvailable(LocalDate from, LocalDate to) {

        return isAvailable(from, to, null);

    }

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
