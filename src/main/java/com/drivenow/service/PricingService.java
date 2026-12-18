package com.drivenow.service;

import com.drivenow.data.DataStore;
import com.drivenow.model.Car;
import com.drivenow.model.CarCategory;
import com.drivenow.model.Reservation;
import com.drivenow.model.pricing.DurationRule;
import com.drivenow.model.pricing.PriceBreakdown;
import com.drivenow.model.pricing.PricingRule;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class PricingService {

    public static final double ONE_WAY_FEE = 750.0;

    public static final double LATE_FEE_HOURLY_FACTOR = 2.0;

    private final DataStore store;

    public PricingService(DataStore store) {

        this.store = store;

    }

    public PriceBreakdown calculatePrice(Reservation reservation) {

        if (reservation == null) {

            throw new IllegalArgumentException("Reservation is required.");

        }
        Car car = reservation.getCar();
        if (car == null || car.getCategory() == null) {

            throw new IllegalArgumentException("Reservation has no car category.");

        }
        if (reservation.getPickupDate() == null || reservation.getReturnDate() == null) {

            throw new IllegalArgumentException("Pickup and return dates are required.");

        }
        if (reservation.getReturnDate().isBefore(reservation.getPickupDate())) {

            throw new IllegalArgumentException("Return date cannot be before pickup date.");

        }

        CarCategory category = car.getCategory();
        long days = Math.max(1, ChronoUnit.DAYS.between(
                reservation.getPickupDate(), reservation.getReturnDate()));

        PriceBreakdown breakdown = new PriceBreakdown();
        double base = round(category.getBaseDailyRate() * days);
        breakdown.addLine(String.format("Base: %s, %d day(s) x %.2f EGP",
                category.getName(), days, category.getBaseDailyRate()), base);

        double runningTotal = base;
        List<PricingRule> rules = store.getPricingRules();
        DurationRule selectedDurationRule = null;

        if (rules != null) {

            for (PricingRule rule : rules) {

                if (rule instanceof DurationRule durationRule) {

                    if (durationRule.appliesTo(reservation)
                            && (selectedDurationRule == null
                            || durationRule.getMinDays() > selectedDurationRule.getMinDays())) {

                        selectedDurationRule = durationRule;

                    }

                } else if (rule.appliesTo(reservation)) {

                    runningTotal = applyRule(breakdown, rule, runningTotal);

                }

            }

        }

        if (selectedDurationRule != null) {

            runningTotal = applyRule(breakdown, selectedDurationRule, runningTotal);

        }

        double oneWayFee = reservation.isOneWay() ? ONE_WAY_FEE : 0.0;
        if (oneWayFee > 0) {

            breakdown.addLine("One-way fee", oneWayFee);

        }

        reservation.setOneWayFee(oneWayFee);
        reservation.setTotalPrice(breakdown.getTotal());
        return breakdown;

    }

    private double applyRule(PriceBreakdown breakdown, PricingRule rule, double currentTotal) {

        double nextTotal = round(currentTotal * rule.getMultiplier());
        double delta = round(nextTotal - currentTotal);
        breakdown.addLine(rule.describe(), delta);
        return nextTotal;

    }

    public double calculateLateFee(Reservation reservation) {

        if (reservation == null) {

            throw new IllegalArgumentException("Reservation is required.");

        }
        if (reservation.getActualReturnTime() == null || !reservation.isLate()) {

            reservation.setLateFee(0.0);
            return 0.0;

        }
        LocalDateTime chargeableFrom = reservation.lateFeeStart();
        LocalDateTime actual = reservation.getActualReturnTime();
        long seconds = Duration.between(chargeableFrom, actual).getSeconds();
        if (seconds <= 0) {

            reservation.setLateFee(0.0);
            return 0.0;

        }
        long startedHours = (seconds + 3599) / 3600;

        Car car = reservation.getCar();
        if (car == null || car.getCategory() == null) {

            throw new IllegalArgumentException("Reservation has no car category.");

        }
        double baseDailyRate = car.getCategory().getBaseDailyRate();
        double fee = round((baseDailyRate / 24.0) * LATE_FEE_HOURLY_FACTOR * startedHours);
        reservation.setLateFee(fee);
        return fee;

    }

    private static double round(double value) {

        return PriceBreakdown.roundMoney(value);

    }

}
