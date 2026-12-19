package com.drivenow.util;

/** Input format checks shared by the model, services and gateway. */
public final class Validator {

    private Validator() { }

    /** Egyptian mobile number: 11 digits starting with 01, e.g. 01012345678. */
    public static boolean isValidPhone(String phone) {
        return phone != null && phone.trim().matches("01\\d{9}");
    }

    /** Card number: 13 to 19 digits; spaces and dashes are allowed between groups. */
    public static boolean isValidCard(String card) {
        return card != null && cardDigits(card).matches("\\d{13,19}");
    }

    /** "4111 1111-1111 1111" becomes "4111111111111111". */
    public static String cardDigits(String card) {
        return card == null ? "" : card.replaceAll("[\\s-]", "");
    }
}
