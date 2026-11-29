package com.outliers.util;

public final class TextUtils {
    private static final String HIDDEN = "***";
    private static final String MASK_FORMAT = "%c***%s";

    private TextUtils() {
    }

    public static String maskEmail(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        return at <= 0 ? HIDDEN : MASK_FORMAT.formatted(email.charAt(0), email.substring(at - 1));
    }

    public static String clean(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
