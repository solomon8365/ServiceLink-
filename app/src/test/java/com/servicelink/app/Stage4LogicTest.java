package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Notification;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.Review;
import com.servicelink.app.models.Service;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 4 booking date/rating validation, booking eligibility flags,
 * and Gson deserialization of Customer REST API DTOs.
 */
public class Stage4LogicTest {

    @Test
    public void isValidBookingDate_rejectsPastAndInvalidDates() {
        LocalDate referenceToday = LocalDate.of(2026, 12, 15);

        assertFalse(ValidationUtils.isValidBookingDate(null, referenceToday));
        assertFalse(ValidationUtils.isValidBookingDate("", referenceToday));
        assertFalse(ValidationUtils.isValidBookingDate("15-12-2026", referenceToday));
        assertFalse(ValidationUtils.isValidBookingDate("2026-12-14", referenceToday));
        assertTrue(ValidationUtils.isValidBookingDate("2026-12-15", referenceToday));
        assertTrue(ValidationUtils.isValidBookingDate("2026-12-20", referenceToday));
    }

    @Test
    public void isValidRating_acceptsOneThroughFiveOnly() {
        assertFalse(ValidationUtils.isValidRating(-1));
        assertFalse(ValidationUtils.isValidRating(0));
        assertFalse(ValidationUtils.isValidRating(6));

        for (int star = 1; star <= 5; star++) {
            assertTrue(ValidationUtils.isValidRating(star));
        }
    }

    @Test
    public void bookingEligibility_behavesCorrectly() {
        Booking pending = new Booking("b1", "Pipe Repair", "Plumbing", "Alex", "Sam",
                "2026-12-20", "10:00 AM", "123 Main St", "Notes", 45.0, Constants.STATUS_PENDING);
        assertTrue(pending.isCanCancel());
        assertFalse(pending.isCanReview());

        Booking completed = new Booking("b2", "Pipe Repair", "Plumbing", "Alex", "Sam",
                "2026-12-10", "10:00 AM", "123 Main St", "Notes", 45.0, Constants.STATUS_COMPLETED);
        assertFalse(completed.isCanCancel());
        assertTrue(completed.isCanReview());
        assertFalse(completed.isHasReview());

        completed.setHasReview(true);
        assertTrue(completed.isHasReview());
        assertFalse(completed.isCanReview());
    }

    @Test
    public void customerApiResponses_deserializeContractJson() {
        Gson gson = new Gson();

        String servicesJson = "{"
                + "\"success\":true,"
                + "\"services\":[{"
                + "\"id\":\"svc-1\","
                + "\"title\":\"Emergency Pipe Repair\","
                + "\"category_id\":\"cat-1\","
                + "\"category_name\":\"Plumbing\","
                + "\"price\":45.5,"
                + "\"price_unit\":\"/ visit\","
                + "\"rating\":4.9,"
                + "\"review_count\":128,"
                + "\"provider_id\":\"prov-1\","
                + "\"provider_name\":\"Samuel K. Plumbing\","
                + "\"provider_verified\":true,"
                + "\"is_active\":true"
                + "}],"
                + "\"pagination\":{\"page\":1,\"limit\":20,\"total\":35,\"total_pages\":2}"
                + "}";
        CustomerApiResponses.ServicesResponse servicesResp =
                gson.fromJson(servicesJson, CustomerApiResponses.ServicesResponse.class);
        assertNotNull(servicesResp);
        assertTrue(servicesResp.isSuccess());
        assertEquals(1, servicesResp.getServices().size());
        Service svc = servicesResp.getServices().get(0);
        assertEquals("svc-1", svc.getId());
        assertEquals("prov-1", svc.getProviderId());
        assertTrue(svc.isProviderVerified());
        assertNotNull(servicesResp.getPagination());
        assertTrue(servicesResp.getPagination().hasMore());

        String providerDetailJson = "{"
                + "\"success\":true,"
                + "\"provider\":{"
                + "\"id\":\"prov-1\","
                + "\"name\":\"Samuel K. Plumbing\","
                + "\"specialty\":\"Plumbing\","
                + "\"location\":\"Central District\","
                + "\"public_contact\":\"+1 555 019 4820\","
                + "\"rating\":4.9,"
                + "\"completed_jobs\":214,"
                + "\"review_count\":128,"
                + "\"is_verified\":true"
                + "},"
                + "\"services\":[],"
                + "\"reviews\":[{\"id\":\"rev-1\",\"customer_name\":\"Alex\",\"rating\":5,\"comment\":\"Great\",\"created_at\":\"2026-12-12\"}]"
                + "}";
        CustomerApiResponses.ProviderDetailResponse provResp =
                gson.fromJson(providerDetailJson, CustomerApiResponses.ProviderDetailResponse.class);
        assertNotNull(provResp);
        Provider provider = provResp.getProvider();
        assertNotNull(provider);
        assertEquals("prov-1", provider.getId());
        assertEquals("+1 555 019 4820", provider.getPublicContact());
        assertTrue(provider.isVerified());
        assertEquals(1, provResp.getReviews().size());

        String bookingDetailJson = "{"
                + "\"success\":true,"
                + "\"booking\":{"
                + "\"id\":\"bk-101\","
                + "\"service_id\":\"svc-1\","
                + "\"service_title\":\"Emergency Pipe Repair\","
                + "\"category_name\":\"Plumbing\","
                + "\"provider_id\":\"prov-1\","
                + "\"provider_name\":\"Samuel K. Plumbing\","
                + "\"booking_date\":\"2026-12-20\","
                + "\"preferred_time\":\"10:00 AM\","
                + "\"location\":\"123 Main St\","
                + "\"price\":45.0,"
                + "\"status\":\"Completed\","
                + "\"can_cancel\":false,"
                + "\"can_review\":true,"
                + "\"has_review\":false,"
                + "\"status_history\":[{\"status\":\"Pending\",\"note\":\"Created\",\"created_at\":\"2026-12-15T10:00:00Z\"}]"
                + "}"
                + "}";
        CustomerApiResponses.BookingDetailResponse bookingDetailResp =
                gson.fromJson(bookingDetailJson, CustomerApiResponses.BookingDetailResponse.class);
        assertNotNull(bookingDetailResp);
        Booking booking = bookingDetailResp.getBooking();
        assertNotNull(booking);
        assertFalse(booking.isCanCancel());
        assertTrue(booking.isCanReview());
        assertEquals(1, booking.getStatusHistory().size());

        String bookingsListJson = "{\"success\":true,\"bookings\":[{\"id\":\"bk-101\",\"status\":\"Pending\"}],\"pagination\":{\"page\":1,\"limit\":20,\"total\":1,\"total_pages\":1}}";
        CustomerApiResponses.BookingsResponse bookingsResp =
                gson.fromJson(bookingsListJson, CustomerApiResponses.BookingsResponse.class);
        assertNotNull(bookingsResp);
        assertEquals(1, bookingsResp.getBookings().size());
        assertFalse(bookingsResp.getPagination().hasMore());

        String reviewsJson = "{\"success\":true,\"average_rating\":4.8,\"total_reviews\":12,\"reviews\":[{\"id\":\"r1\",\"rating\":5,\"comment\":\"Clean work\"}]}";
        CustomerApiResponses.ReviewsResponse reviewsResp =
                gson.fromJson(reviewsJson, CustomerApiResponses.ReviewsResponse.class);
        assertNotNull(reviewsResp);
        assertEquals(4.8, reviewsResp.getAverageRating(), 0.001);
        assertEquals(12, reviewsResp.getTotalReviews());
        Review review = reviewsResp.getReviews().get(0);
        assertEquals(5, review.getRating());

        String notificationsJson = "{\"success\":true,\"unread_count\":1,\"notifications\":[{\"id\":\"n1\",\"title\":\"Booking Accepted\",\"message\":\"Confirmed\",\"category_tag\":\"Booking\",\"reference_id\":\"bk-101\",\"is_read\":false,\"created_at\":\"2026-12-15T11:00:00Z\"}]}";
        CustomerApiResponses.NotificationsResponse notifResp =
                gson.fromJson(notificationsJson, CustomerApiResponses.NotificationsResponse.class);
        assertNotNull(notifResp);
        assertEquals(1, notifResp.getUnreadCount());
        Notification notif = notifResp.getNotifications().get(0);
        assertEquals("bk-101", notif.getReferenceId());
        assertFalse(notif.isRead());
    }
}
