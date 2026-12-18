package com.drivenow.model.pricing;

import com.drivenow.model.Reservation;

/**
 * Discount multiplier that applies from a minimum rental length.
 * Only the matching rule with the largest minDays applies.
 */
public class DurationRule extends PricingRule {

    private final int minDays;

    public DurationRule(int id, double multiplier, int minDays) {
        super(id, multiplier);
        this.minDays = minDays;
    }

    @Override
    public boolean appliesTo(Reservation reservation) {
        return reservation != null && reservation.getDays() >= minDays;
    }

    @Override
    public String describe() {
        return String.format("Duration rule: %d+ days (x%.2f)", minDays, getMultiplier());
    }

    public int getMinDays() {
        return minDays;
    }
}
