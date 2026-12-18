package com.drivenow.model;

/**
 * Vehicle category with its base daily rate, service interval and rank.
 * The rank tells the pricing/upgrade logic which category is "higher".
 */
public class CarCategory {

    private final int id;
    private String name;
    private double baseDailyRate;
    private int intervalKm;
    private int intervalDays;
    private int rank;

    public CarCategory(int id, String name, double baseDailyRate,
                       int intervalKm, int intervalDays, int rank) {
        this.id = id;
        this.name = name;
        this.baseDailyRate = baseDailyRate;
        this.intervalKm = intervalKm;
        this.intervalDays = intervalDays;
        this.rank = rank;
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

    public double getBaseDailyRate() {
        return baseDailyRate;
    }

    public void setBaseDailyRate(double baseDailyRate) {
        this.baseDailyRate = baseDailyRate;
    }

    public int getIntervalKm() {
        return intervalKm;
    }

    public void setIntervalKm(int intervalKm) {
        this.intervalKm = intervalKm;
    }

    public int getIntervalDays() {
        return intervalDays;
    }

    public void setIntervalDays(int intervalDays) {
        this.intervalDays = intervalDays;
    }

    public int getRank() {
        return rank;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }
}
