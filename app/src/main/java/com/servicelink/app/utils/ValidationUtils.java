package com.servicelink.app.utils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure Java input validation helpers for authentication, booking, review, service, and availability forms.
 */
public final class ValidationUtils {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private static final Pattern USERNAME_PATTERN = Pattern.compile(
            "^[a-z0-9][a-z0-9._-]{1,28}[a-z0-9]$"
    );

    private ValidationUtils() {
    }

    public static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.US);
    }

    public static boolean isValidUsername(String username) {
        String normalized = normalizeUsername(username);
        return USERNAME_PATTERN.matcher(normalized).matches() && !normalized.contains("..");
    }

    public static boolean isValidName(String name) {
        return name != null && name.trim().length() >= 2;
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return false;
        }
        String digitsOnly = phone.replaceAll("[^0-9]", "");
        return digitsOnly.length() >= 9 && digitsOnly.length() <= 15;
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    public static boolean doPasswordsMatch(String password, String confirmPassword) {
        return password != null && password.equals(confirmPassword);
    }

    public static boolean isNonEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * Validates an ISO date string (YYYY-MM-DD) is today or in the future.
     */
    public static boolean isValidBookingDate(String dateText) {
        return isValidBookingDate(dateText, LocalDate.now());
    }

    public static boolean isValidBookingDate(String dateText, LocalDate today) {
        if (dateText == null || dateText.trim().isEmpty() || today == null) {
            return false;
        }
        try {
            LocalDate parsed = LocalDate.parse(dateText.trim());
            return !parsed.isBefore(today);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static boolean isValidRating(int rating) {
        return rating >= 1 && rating <= 5;
    }

    public static boolean isValidPrice(String priceText) {
        if (priceText == null || priceText.trim().isEmpty()) {
            return false;
        }
        try {
            double value = Double.parseDouble(priceText.trim());
            return Double.isFinite(value) && value > 0.0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static double parsePriceOrDefault(String priceText, double fallback) {
        if (priceText == null || priceText.trim().isEmpty()) {
            return fallback;
        }
        try {
            double value = Double.parseDouble(priceText.trim());
            return Double.isFinite(value) ? value : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Validates 24-hour time range (HH:mm) where startTime is strictly before endTime.
     */
    public static boolean isValidTimeRange(String startTime, String endTime) {
        if (startTime == null || endTime == null) {
            return false;
        }
        try {
            LocalTime start = LocalTime.parse(startTime.trim());
            LocalTime end = LocalTime.parse(endTime.trim());
            return start.isBefore(end);
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static boolean isValidYearsOfExperience(String yearsText) {
        if (yearsText == null || yearsText.trim().isEmpty()) {
            return true;
        }
        try {
            int years = Integer.parseInt(yearsText.trim());
            return years >= 0 && years <= 80;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isAllowedImageMimeType(String mimeType) {
        if (mimeType == null) {
            return false;
        }
        String normalized = mimeType.trim().toLowerCase(Locale.ROOT);
        return "image/jpeg".equals(normalized)
                || "image/jpg".equals(normalized)
                || "image/png".equals(normalized)
                || "image/webp".equals(normalized);
    }

    public static boolean isValidCategoryName(String name) {
        return name != null && name.trim().length() >= 2 && name.trim().length() <= 60;
    }

    /**
     * Validates that optional ISO report dates form a valid range (startDate <= endDate).
     */
    public static boolean isValidDateRange(String startDate, String endDate) {
        String s = startDate != null ? startDate.trim() : "";
        String e = endDate != null ? endDate.trim() : "";
        if (s.isEmpty() && e.isEmpty()) {
            return true;
        }
        try {
            LocalDate start = s.isEmpty() ? null : LocalDate.parse(s);
            LocalDate end = e.isEmpty() ? null : LocalDate.parse(e);
            if (start != null && end != null) {
                return !start.isAfter(end);
            }
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
