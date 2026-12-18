package com.drivenow.model.pricing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Value object holding the priced lines shown to the customer before
 * confirming (FR-19). The total is the sum of all lines.
 */
public class PriceBreakdown {

    /**
     * One labelled line of the price breakdown.
     */
    public record Line(String label, double amount) {
    }

    private final List<Line> lines = new ArrayList<>();
    private double total;

    public void addLine(String label, double amount) {
        double rounded = roundMoney(amount);
        lines.add(new Line(label, rounded));
        total = roundMoney(total + rounded);
    }

    public double getTotal() {
        return total;
    }

    public List<Line> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public static double roundMoney(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Line line : lines) {
            sb.append(String.format("%s: %.2f EGP%n", line.label(), line.amount()));
        }
        sb.append(String.format("Total: %.2f EGP", total));
        return sb.toString();
    }
}
