package com.drivenow.util;

public final class Validator {
    private Validator() { }

    public static boolean isValidPhone(String phone) {
        return phone != null && phone.trim().matches("01\\d{9}");
    }

    public static boolean isValidCard(String card) {
        return card != null && cardDigits(card).matches("\\d{13,19}");
    }

    public static String cardDigits(String card) {
        return card == null ? "" : card.replaceAll("[\\s-]", "");
    }
}
