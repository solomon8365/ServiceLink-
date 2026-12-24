package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.models.Availability;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.Review;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 5 provider validation, availability defaults, booking lifecycle transitions,
 * and Gson deserialization of Provider & Upload REST API DTOs.
 */
public class Stage5LogicTest {

    @Test
    public void isValidPrice_validatesPositiveNumbersOnly() {
        assertFalse(ValidationUtils.isValidPrice(null));
        assertFalse(ValidationUtils.isValidPrice(""));
        assertFalse(ValidationUtils.isValidPrice("abc"));
        assertFalse(ValidationUtils.isValidPrice("0"));
        assertFalse(ValidationUtils.isValidPrice("-15.0"));
        assertTrue(ValidationUtils.isValidPrice("0.50"));
        assertTrue(ValidationUtils.isValidPrice("49.99"));
        assertEquals(49.99, ValidationUtils.parsePriceOrDefault("49.99", 0.0), 0.001);
        assertEquals(12.0, ValidationUtils.parsePriceOrDefault("bad", 12.0), 0.001);
    }

    @Test
    public void isValidTimeRange_requiresStartStrictlyBeforeEnd() {
        assertFalse(ValidationUtils.isValidTimeRange(null, "17:00"));
        assertFalse(ValidationUtils.isValidTimeRange("09:00", null));
        assertFalse(ValidationUtils.isValidTimeRange("bad", "17:00"));
        assertFalse(ValidationUtils.isValidTimeRange("09:00", "09:00"));
        assertFalse(ValidationUtils.isValidTimeRange("18:00", "09:00"));
        assertTrue(ValidationUtils.isValidTimeRange("08:30", "17:00"));
    }

    @Test
    public void isValidYearsOfExperience_acceptsEmptyOrBoundedRange() {
        assertTrue(ValidationUtils.isValidYearsOfExperience(""));
        assertTrue(ValidationUtils.isValidYearsOfExperience("0"));
        assertTrue(ValidationUtils.isValidYearsOfExperience("15"));
        assertTrue(ValidationUtils.isValidYearsOfExperience("80"));
        assertFalse(ValidationUtils.isValidYearsOfExperience("-1"));
        assertFalse(ValidationUtils.isValidYearsOfExperience("81"));
        assertFalse(ValidationUtils.isValidYearsOfExperience("ten"));
    }

    @Test
    public void isAllowedImageMimeType_acceptsSupportedImageFormatsOnly() {
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/jpeg"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("IMAGE/JPG"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/png"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/webp"));
        assertFalse(ValidationUtils.isAllowedImageMimeType(null));
        assertFalse(ValidationUtils.isAllowedImageMimeType("image/gif"));
        assertFalse(ValidationUtils.isAllowedImageMimeType("application/pdf"));
    }

    @Test
    public void unconfiguredAvailability_defaultsAllDaysUnavailable() {
        List<Availability.DaySchedule> week = Availability.createDefaultUnconfiguredWeek();
        assertEquals(7, week.size());
        Availability availability = new Availability(true, week, null);
        assertFalse(availability.hasConfiguredAvailableDay());

        week.get(0).setAvailable(true);
        assertTrue(availability.hasConfiguredAvailableDay());
    }

    @Test
    public void providerBookingLifecycle_enforcesAllowedTransitions() {
        Booking pending = new Booking("b1", "Pipe Repair", "Plumbing", "Alex", "Sam",
                "2026-12-20", "10:00", "123 Main St", "Leak", 45.0, Constants.STATUS_PENDING);
        assertTrue(pending.canProviderAcceptOrReject());
        assertFalse(pending.canProviderAdvanceStatus());
        assertNull(pending.getNextProviderStatus());

        Booking accepted = new Booking("b2", "Pipe Repair", "Plumbing", "Alex", "Sam",
                "2026-12-20", "10:00", "123 Main St", "Leak", 45.0, Constants.STATUS_ACCEPTED);
        assertFalse(accepted.canProviderAcceptOrReject());
        assertTrue(accepted.canProviderAdvanceStatus());
        assertEquals(Constants.STATUS_IN_PROGRESS, accepted.getNextProviderStatus());

        Booking inProgress = new Booking("b3", "Pipe Repair", "Plumbing", "Alex", "Sam",
                "2026-12-20", "10:00", "123 Main St", "Leak", 45.0, Constants.STATUS_IN_PROGRESS);
        assertFalse(inProgress.canProviderAcceptOrReject());
        assertTrue(inProgress.canProviderAdvanceStatus());
        assertEquals(Constants.STATUS_COMPLETED, inProgress.getNextProviderStatus());

        for (String terminal : new String[]{
                Constants.STATUS_COMPLETED,
                Constants.STATUS_REJECTED,
                Constants.STATUS_CANCELLED
        }) {
            Booking done = new Booking("b4", "Pipe Repair", "Plumbing", "Alex", "Sam",
                    "2026-12-20", "10:00", "123 Main St", "Leak", 45.0, terminal);
            assertFalse(done.canProviderAcceptOrReject());
            assertFalse(done.canProviderAdvanceStatus());
            assertNull(done.getNextProviderStatus());
        }
    }

    @Test
    public void providerApiResponses_deserializeStage5ContractJson() {
        Gson gson = new Gson();

        String dashboardJson = "{"
                + "\"success\":true,"
                + "\"provider\":{\"id\":\"prov-1\",\"user_id\":\"u-1\",\"full_name\":\"Samuel K\",\"business_name\":\"Samuel K. Plumbing\",\"verification_status\":\"verified\",\"is_verified\":true,\"specialty\":\"Plumbing\",\"location\":\"Central District\",\"is_accepting_bookings\":true},"
                + "\"stats\":{\"total_services\":4,\"pending_bookings\":2,\"accepted_bookings\":3,\"completed_bookings\":19,\"total_reviews\":12,\"average_rating\":4.85},"
                + "\"recent_bookings\":[{\"id\":\"bk-1\",\"service_title\":\"Leak Repair\",\"customer_name\":\"Alex\",\"booking_date\":\"2026-12-20\",\"preferred_time\":\"10:00\",\"location\":\"Oak Ave\",\"price\":55.0,\"status\":\"Pending\"}],"
                + "\"unread_notifications\":2"
                + "}";
        ProviderApiResponses.DashboardResponse dashboard =
                gson.fromJson(dashboardJson, ProviderApiResponses.DashboardResponse.class);
        assertNotNull(dashboard);
        assertTrue(dashboard.isSuccess());
        assertNotNull(dashboard.getProvider());
        assertEquals("Samuel K. Plumbing", dashboard.getProvider().getName());
        assertEquals(Constants.VERIFICATION_VERIFIED, dashboard.getProvider().getVerificationStatus());
        assertNotNull(dashboard.getStats());
        assertEquals(4, dashboard.getStats().getTotalServices());
        assertEquals(2, dashboard.getStats().getPendingBookings());
        assertEquals(3, dashboard.getStats().getAcceptedBookings());
        assertEquals(19, dashboard.getStats().getCompletedBookings());
        assertEquals(12, dashboard.getStats().getTotalReviews());
        assertEquals(4.85, dashboard.getStats().getAverageRating(), 0.001);
        assertEquals(1, dashboard.getRecentBookings().size());
        assertEquals(2, dashboard.getUnreadNotifications());

        String profileJson = "{"
                + "\"success\":true,"
                + "\"provider\":{\"id\":\"prov-1\",\"full_name\":\"Samuel K\",\"business_name\":\"Samuel K. Plumbing\",\"email\":\"sam@example.com\",\"phone\":\"+15551234567\",\"years_of_experience\":7,\"verification_status\":\"pending\",\"is_verified\":false}"
                + "}";
        ProviderApiResponses.ProfileResponse profileResp =
                gson.fromJson(profileJson, ProviderApiResponses.ProfileResponse.class);
        assertNotNull(profileResp);
        Provider p = profileResp.getProvider();
        assertNotNull(p);
        assertEquals("sam@example.com", p.getEmail());
        assertEquals("+15551234567", p.getPhone());
        assertEquals(7, p.getYearsOfExperience());
        assertEquals(Constants.VERIFICATION_PENDING, p.getVerificationStatus());

        String uploadJson = "{\"success\":true,\"image_url\":\"https://res.cloudinary.com/demo/image/upload/v1/sample.jpg\",\"public_id\":\"services/sample\"}";
        ProviderApiResponses.ImageUploadResponse uploadResp =
                gson.fromJson(uploadJson, ProviderApiResponses.ImageUploadResponse.class);
        assertNotNull(uploadResp);
        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/sample.jpg", uploadResp.getImageUrl());
        assertEquals("services/sample", uploadResp.getPublicId());

        String availabilityJson = "{"
                + "\"success\":true,"
                + "\"availability\":{"
                + "\"is_accepting_bookings\":true,"
                + "\"availability_summary\":\"Mon-Fri 09:00-17:00\","
                + "\"weekly_schedule\":[{\"day_of_week\":1,\"day_label\":\"Monday\",\"is_available\":true,\"start_time\":\"09:00\",\"end_time\":\"17:00\"}],"
                + "\"unavailable_dates\":[\"2026-12-25\"]"
                + "}"
                + "}";
        ProviderApiResponses.AvailabilityResponse availResp =
                gson.fromJson(availabilityJson, ProviderApiResponses.AvailabilityResponse.class);
        assertNotNull(availResp);
        assertNotNull(availResp.getAvailability());
        assertTrue(availResp.getAvailability().isAcceptingBookings());
        assertTrue(availResp.getAvailability().hasConfiguredAvailableDay());
        assertEquals(1, availResp.getAvailability().getUnavailableDates().size());

        String serviceRespJson = "{\"success\":true,\"message\":\"Created\",\"service\":{\"id\":\"svc-2\",\"title\":\"Boiler Inspection\",\"price\":75.0,\"is_active\":true}}";
        ProviderApiResponses.ServiceResponse serviceResp =
                gson.fromJson(serviceRespJson, ProviderApiResponses.ServiceResponse.class);
        assertNotNull(serviceResp);
        assertNotNull(serviceResp.getService());
        assertEquals("Boiler Inspection", serviceResp.getService().getTitle());

        String reviewJson = "{\"id\":\"r-1\",\"customer_name\":\"Alex\",\"service_title\":\"Leak Repair\",\"rating\":5,\"comment\":\"Fast service\",\"created_at\":\"2026-12-12\"}";
        Review review = gson.fromJson(reviewJson, Review.class);
        assertNotNull(review);
        assertEquals("Leak Repair", review.getServiceTitle());

        String rejectedBookingJson = "{\"id\":\"bk-2\",\"status\":\"Rejected\",\"rejection_reason\":\"Outside service area\"}";
        Booking rejectedBooking = gson.fromJson(rejectedBookingJson, Booking.class);
        assertNotNull(rejectedBooking);
        assertEquals("Outside service area", rejectedBooking.getRejectionReason());
    }
}
