package com.servicelink.app.utils;

import com.servicelink.app.models.CreateBookingRequest;

import java.util.List;
import java.util.Locale;

/**
 * Pure Java booking form validation, request construction, and duplicate-submission guard.
 * Mirrors backend rules in backend/src/routes/customerRoutes.js and backend/src/utils/bookingValidation.js.
 */
public final class BookingFormValidator {

    public static final int MIN_LOCATION_LENGTH = 3;
    public static final int MAX_LOCATION_LENGTH = 255;
    public static final int MAX_NOTES_LENGTH = 2000;

    private BookingFormValidator() {
    }

    /**
     * Backend only accepts slot labels returned by GET /api/services/:id/availability.
     * Never hardcode or invent slot values; validate against the server-provided list.
     */
    public static String normalizeSlot(String slot) {
        if (slot == null) {
            return "";
        }
        return slot.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    public static boolean isValidBookingSlot(String slot, List<String> allowedSlots) {
        String normalized = normalizeSlot(slot);
        if (normalized.isEmpty() || allowedSlots == null || allowedSlots.isEmpty()) {
            return false;
        }
        for (String allowed : allowedSlots) {
            if (allowed != null && normalized.equals(normalizeSlot(allowed))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isValidBookingLocation(String location) {
        if (location == null) {
            return false;
        }
        int length = location.trim().length();
        return length >= MIN_LOCATION_LENGTH && length <= MAX_LOCATION_LENGTH;
    }

    public static boolean isValidBookingNotes(String notes) {
        return notes == null || notes.length() <= MAX_NOTES_LENGTH;
    }

    public static CreateBookingRequest buildCreateBookingRequest(
            String serviceId,
            String bookingDate,
            String preferredTime,
            String location,
            String notes
    ) {
        return new CreateBookingRequest(
                trimOrEmpty(serviceId),
                trimOrEmpty(bookingDate),
                trimOrEmpty(preferredTime),
                trimOrEmpty(location),
                trimOrEmpty(notes)
        );
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Serializes duplicate-submission prevention independent of Android framework classes.
     */
    public static final class SubmissionGuard {
        private boolean submitting;

        public synchronized boolean tryStart() {
            if (submitting) {
                return false;
            }
            submitting = true;
            return true;
        }

        public synchronized void finish() {
            submitting = false;
        }

        public synchronized boolean isSubmitting() {
            return submitting;
        }
    }
}
