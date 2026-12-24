package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.models.CreateBookingRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.BookingFormValidator;
import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Java unit tests for the Java/XML BookingActivity form rules, request construction,
 * availability response parsing, duplicate submission guard, and API error classification.
 */
public class BookingXmlLogicTest {

    private static final List<String> SERVER_SLOTS = Arrays.asList(
            "09:00 AM", "11:00 AM", "02:00 PM", "04:00 PM"
    );

    @Test
    public void bookingDateValidation_rejectsPastMalformedAndBlankDates() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        assertTrue(ValidationUtils.isValidBookingDate("2026-12-22", today));
        assertTrue(ValidationUtils.isValidBookingDate("2027-01-15", today));
        assertFalse(ValidationUtils.isValidBookingDate("", today));
        assertFalse(ValidationUtils.isValidBookingDate("2026-12-21", today));
        assertFalse(ValidationUtils.isValidBookingDate("22-12-2026", today));
        assertFalse(ValidationUtils.isValidBookingDate(null, today));
    }

    @Test
    public void locationValidation_enforcesBackendLengthBounds() {
        assertFalse(BookingFormValidator.isValidBookingLocation(null));
        assertFalse(BookingFormValidator.isValidBookingLocation("  "));
        assertFalse(BookingFormValidator.isValidBookingLocation("ab"));
        assertTrue(BookingFormValidator.isValidBookingLocation("123 Main Street"));
        assertTrue(BookingFormValidator.isValidBookingLocation(repeat("A", 255)));
        assertFalse(BookingFormValidator.isValidBookingLocation(repeat("A", 256)));
    }

    @Test
    public void notesValidation_enforcesBackendLimitAndAllowsOptionalNotes() {
        assertTrue(BookingFormValidator.isValidBookingNotes(null));
        assertTrue(BookingFormValidator.isValidBookingNotes(""));
        assertTrue(BookingFormValidator.isValidBookingNotes(repeat("N", 2000)));
        assertFalse(BookingFormValidator.isValidBookingNotes(repeat("N", 2001)));
    }

    @Test
    public void timeSlotSelection_acceptsOnlyServerProvidedSlots() {
        assertTrue(BookingFormValidator.isValidBookingSlot("09:00 AM", SERVER_SLOTS));
        assertTrue(BookingFormValidator.isValidBookingSlot("  11:00   AM ", SERVER_SLOTS));
        assertFalse(BookingFormValidator.isValidBookingSlot("10:30 AM", SERVER_SLOTS));
        assertFalse(BookingFormValidator.isValidBookingSlot("", SERVER_SLOTS));
        assertFalse(BookingFormValidator.isValidBookingSlot("09:00 AM", Collections.emptyList()));
        assertFalse(BookingFormValidator.isValidBookingSlot("09:00 AM", null));
    }

    @Test
    public void availabilityResponseDeserialization_readsBackendSlotsAndSummary() {
        String json = "{\"success\":true,\"date\":\"2026-12-22\",\"is_available\":true,"
                + "\"availability_summary\":\"09:00 AM - 06:00 PM\","
                + "\"slots\":[\"09:00 AM\",\"02:00 PM\"]}";
        CustomerApiResponses.AvailabilityResponse response =
                new Gson().fromJson(json, CustomerApiResponses.AvailabilityResponse.class);

        assertNotNull(response);
        assertTrue(response.isSuccess());
        assertTrue(response.isAvailable());
        assertEquals("2026-12-22", response.getDate());
        assertEquals("09:00 AM - 06:00 PM", response.getAvailabilitySummary());
        assertEquals(Arrays.asList("09:00 AM", "02:00 PM"), response.getSlots());
    }

    @Test
    public void submissionGuard_preventsDuplicateSubmissionUntilFinished() {
        BookingFormValidator.SubmissionGuard guard = new BookingFormValidator.SubmissionGuard();
        assertFalse(guard.isSubmitting());
        assertTrue(guard.tryStart());
        assertTrue(guard.isSubmitting());
        assertFalse(guard.tryStart());
        guard.finish();
        assertFalse(guard.isSubmitting());
        assertTrue(guard.tryStart());
        guard.finish();
    }

    @Test
    public void bookingRequestConstruction_trimsFieldsAndMatchesBackendContract() {
        CreateBookingRequest request = BookingFormValidator.buildCreateBookingRequest(
                "  srv-1  ",
                " 2026-12-22 ",
                " 09:00 AM ",
                " 221B Baker St ",
                " Ring bell twice "
        );
        String json = new Gson().toJson(request);

        assertEquals("srv-1", request.getServiceId());
        assertEquals("2026-12-22", request.getBookingDate());
        assertEquals("09:00 AM", request.getPreferredTime());
        assertEquals("221B Baker St", request.getLocation());
        assertEquals("Ring bell twice", request.getNotes());
        assertTrue(json.contains("\"service_id\":\"srv-1\""));
        assertTrue(json.contains("\"booking_date\":\"2026-12-22\""));
        assertTrue(json.contains("\"preferred_time\":\"09:00 AM\""));
        assertTrue(json.contains("\"location\":\"221B Baker St\""));
        assertTrue(json.contains("\"notes\":\"Ring bell twice\""));
    }

    @Test
    public void apiErrorHandling_mapsBackendBookingErrorsAndNetworkFailures() {
        assertEquals(
                "Selected time slot is invalid. Please choose an available slot.",
                ApiErrorParser.extractApiErrorMessage(
                        "{\"success\":false,\"message\":\"Selected time slot is invalid. Please choose an available slot.\"}"
                )
        );
        assertEquals(
                "This action cannot be completed due to a conflict with current record state.",
                ApiErrorParser.extractApiErrorMessage(
                        "{\"success\":false,\"message\":\"This action cannot be completed due to a conflict with current record state.\"}"
                )
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.CONNECTION_TIMEOUT,
                ApiErrorParser.classifyNetworkFailure(new java.net.SocketTimeoutException("timeout"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.CONNECTION_REFUSED,
                ApiErrorParser.classifyNetworkFailure(new java.net.ConnectException("refused"))
        );
    }

    private static String repeat(String text, int times) {
        StringBuilder sb = new StringBuilder(text.length() * times);
        for (int i = 0; i < times; i++) {
            sb.append(text);
        }
        return sb.toString();
    }
}
