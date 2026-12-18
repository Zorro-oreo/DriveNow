package com.drivenow.model;

import java.time.LocalDate;

/**
 * History entry for a completed service on a car.
 */
public class MaintenanceRecord {

    private final int id;
    private final Car car;
    private final LocalDate serviceDate;
    private final int kmAtService;
    private String notes;

    public MaintenanceRecord(int id, Car car, LocalDate serviceDate,
                             int kmAtService, String notes) {
        this.id = id;
        this.car = car;
        this.serviceDate = serviceDate;
        this.kmAtService = kmAtService;
        this.notes = notes;
    }

    public int getId() {
        return id;
    }

    public Car getCar() {
        return car;
    }

    public LocalDate getServiceDate() {
        return serviceDate;
    }

    public int getKmAtService() {
        return kmAtService;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
