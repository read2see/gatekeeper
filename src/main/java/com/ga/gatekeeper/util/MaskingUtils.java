package com.ga.gatekeeper.util;

public final class MaskingUtils {

    private MaskingUtils() {
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return email;
        }

        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return "***";
        }

        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
