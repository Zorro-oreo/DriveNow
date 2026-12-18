package com.drivenow.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Rental branch. Holds the cars currently parked at that branch.
 */
public class Branch {

    private final int id;
    private String name;
    private String city;
    private String address;
    private final List<Car> cars = new ArrayList<>();

    public Branch(int id, String name, String city, String address) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.address = address;
    }

    /**
     * UC-03: cars at this branch that are available for the whole date range.
     */
    public List<Car> getAvailableCars(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Pickup and return dates are required.");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("Return date cannot be before pickup date.");
        }
        List<Car> available = new ArrayList<>();
        for (Car car : cars) {
            if (car.isAvailable(from, to)) {
                available.add(car);
            }
        }
        return available;
    }

    /**
     * Adds a car to this branch and keeps the car's branch link in sync.
     */
    public void addCar(Car car) {
        if (car == null) {
            return;
        }
        if (!cars.contains(car)) {
            cars.add(car);
        }
        if (car.getBranch() != this) {
            car.attachToBranch(this);
        }
    }

    public void removeCar(Car car) {
        cars.remove(car);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public List<Car> getCars() {
        return Collections.unmodifiableList(cars);
    }
}
