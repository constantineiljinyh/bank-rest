package com.paatom.bankrest.util;

public class CardNumberUtils {
    private CardNumberUtils() {}


    public static String mask(String plain16Digits) {
        if (plain16Digits == null || plain16Digits.length() < 4) return "****";
        String last4 = plain16Digits.substring(plain16Digits.length() - 4);
        return "**** **** **** " + last4;
    }
}
