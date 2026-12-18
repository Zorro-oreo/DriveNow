package com.drivenow.model.pricing;

import com.drivenow.model.Reservation;

public abstract class PricingRule {

    private final int id;
    private double multiplier;

    protected PricingRule(int id, double multiplier) {

        this.id = id;
        this.multiplier = multiplier;

    }

    public abstract boolean appliesTo(Reservation reservation);

    public abstract String describe();

    public int getId() {

        return id;

    }

    public double getMultiplier() {

        return multiplier;

    }

    public void setMultiplier(double multiplier) {

        this.multiplier = multiplier;

    }

}
