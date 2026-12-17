package com.carebridge.util;

/**
 * Formats per-category CareBridge booking and request codes (e.g., HS-001, TR-001, VE-001, CH-001, AI-001).
 */
public final class BookingCodeFormatter {

    private BookingCodeFormatter() {
    }

    public static String format(String prefix, Long sequenceNumber) {
        long n = (sequenceNumber != null && sequenceNumber > 0) ? sequenceNumber : 1L;
        return String.format("%s-%03d", prefix, n);
    }

    public static String resolveBookingCategoryKey(String serviceType) {
        String s = serviceType != null ? serviceType.toLowerCase() : "";
        if (s.contains("community") || s.contains("helper") || s.contains("elder")
                || s.contains("grocery") || s.contains("medicine") || s.contains("medical")
                || s.contains("volunteer") || s.contains("errand") || s.contains("household")) {
            return "COMMUNITY_HELPER";
        }
        if (s.contains("mechanic") || s.contains("vehicle") || s.contains("bike") || s.contains("car")
                || s.contains("tyre") || s.contains("tire") || s.contains("battery")
                || s.contains("towing") || s.contains("fuel") || s.contains("breakdown")
                || s.contains("emergency") || s.contains("roadside")) {
            return "VEHICLE_EMERGENCY";
        }
        return "HOME_SERVICE";
    }

    public static String prefixForBookingCategory(String categoryKey) {
        if ("COMMUNITY_HELPER".equals(categoryKey)) {
            return "CH";
        }
        if ("VEHICLE_EMERGENCY".equals(categoryKey)) {
            return "VE";
        }
        return "HS";
    }

    public static String prefixForServiceRequest(String serviceType, String category, String source) {
        if ("VOICE_AI".equalsIgnoreCase(source)) {
            return "AI";
        }
        String combined = ((serviceType != null ? serviceType : "") + " " + (category != null ? category : "")).trim();
        return prefixForBookingCategory(resolveBookingCategoryKey(combined));
    }
}
