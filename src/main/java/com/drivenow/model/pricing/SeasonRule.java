package com.drivenow.model.pricing;

import com.drivenow.model.Reservation;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * Multiplier active during a date range (for example summer or winter
 * holidays). A range whose end month/day is before its start wraps over the
 * new year (20 Dec to 5 Jan).
 */
public class SeasonRule extends PricingRule {

    private final LocalDate startDate;
    private final LocalDate endDate;

    public SeasonRule(int id, double multiplier, LocalDate startDate, LocalDate endDate) {
        super(id, multiplier);
        this.startDate = startDate;
        this.endDate = endDate;
    }

    @Override
    public boolean appliesTo(Reservation reservation) {
        if (reservation == null || reservation.getPickupDate() == null
                || startDate == null || endDate == null) {
            return false;
        }
        MonthDay p = MonthDay.from(reservation.getPickupDate());
        MonthDay start = MonthDay.from(startDate);
        MonthDay end = MonthDay.from(endDate);
        if (!start.isAfter(end)) {
            return !p.isBefore(start) && !p.isAfter(end);
        }
        // Year-wrapping season (for example 20 Dec to 5 Jan)
        return !p.isBefore(start) || !p.isAfter(end);
    }

    @Override
    public String describe() {
        return String.format("Season rule: %s to %s (x%.2f)",
                startDate, endDate, getMultiplier());
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
