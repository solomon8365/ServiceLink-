package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.AdminDashboardStats;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.Complaint;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.Report;
import com.servicelink.app.models.User;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 6 administrator validation rules, role normalization,
 * and Gson deserialization of Admin REST API DTOs.
 */
public class Stage6LogicTest {

    @Test
    public void isValidCategoryName_enforcesMinAndMaxBounds() {
        assertFalse(ValidationUtils.isValidCategoryName(null));
        assertFalse(ValidationUtils.isValidCategoryName(""));
        assertFalse(ValidationUtils.isValidCategoryName("A"));
        assertFalse(ValidationUtils.isValidCategoryName("   A  "));
        assertTrue(ValidationUtils.isValidCategoryName("IT"));
        assertTrue(ValidationUtils.isValidCategoryName("Home Plumbing"));

        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < 61; i++) {
            tooLong.append('a');
        }
        assertFalse(ValidationUtils.isValidCategoryName(tooLong.toString()));
    }

    @Test
    public void isValidDateRange_validatesOptionalDatesAndOrder() {
        assertTrue(ValidationUtils.isValidDateRange("", ""));
        assertTrue(ValidationUtils.isValidDateRange(null, null));
        assertTrue(ValidationUtils.isValidDateRange("2026-12-01", ""));
        assertTrue(ValidationUtils.isValidDateRange("", "2026-12-31"));
        assertTrue(ValidationUtils.isValidDateRange("2026-12-01", "2026-12-01"));
        assertTrue(ValidationUtils.isValidDateRange("2026-12-01", "2026-12-31"));
        assertFalse(ValidationUtils.isValidDateRange("2026-12-31", "2026-12-01"));
        assertFalse(ValidationUtils.isValidDateRange("invalid-date", "2026-12-31"));
        assertFalse(ValidationUtils.isValidDateRange("2026-12-01", "2026/12/31"));
    }

    @Test
    public void normalizeRole_mapsAdminAndProviderAliasesWithoutElevation() {
        assertEquals(Constants.ROLE_ADMIN, Constants.normalizeRole("admin"));
        assertEquals(Constants.ROLE_ADMIN, Constants.normalizeRole("Administrator"));
        assertEquals(Constants.ROLE_PROVIDER, Constants.normalizeRole("service_provider"));
        assertEquals(Constants.ROLE_PROVIDER, Constants.normalizeRole("Service Provider"));
        assertEquals(Constants.ROLE_CUSTOMER, Constants.normalizeRole("customer"));
        assertEquals("", Constants.normalizeRole(null));
    }

    @Test
    public void adminApiResponses_deserializeStage6ContractJson() {
        Gson gson = new Gson();

        String dashboardJson = "{"
                + "\"success\":true,"
                + "\"stats\":{"
                + "\"total_users\":125,"
                + "\"total_customers\":92,"
                + "\"total_providers\":30,"
                + "\"verified_providers\":22,"
                + "\"pending_verifications\":5,"
                + "\"total_services\":84,"
                + "\"total_bookings\":210,"
                + "\"pending_bookings\":14,"
                + "\"completed_bookings\":160,"
                + "\"total_complaints\":7"
                + "},"
                + "\"recent_users\":[{\"id\":\"u-1\",\"full_name\":\"Alex Morgan\",\"email\":\"alex@example.com\",\"role\":\"customer\",\"is_active\":true,\"created_at\":\"2026-12-10\"}],"
                + "\"recent_bookings\":[{\"id\":\"b-1\",\"booking_code\":\"BK-1042\",\"service_title\":\"Leak Repair\",\"customer_name\":\"Alex\",\"provider_name\":\"Sam Plumbing\",\"status\":\"Cancelled\",\"cancellation_reason\":\"Rescheduled\",\"price\":45.0}],"
                + "\"recent_complaints\":[{\"id\":\"c-1\",\"complaint_code\":\"CMP-204\",\"subject\":\"Late arrival\",\"customer_name\":\"Alex\",\"provider_name\":\"Sam Plumbing\",\"status\":\"Open\",\"created_at\":\"2026-12-11\"}]"
                + "}";
        AdminApiResponses.DashboardResponse dashboard =
                gson.fromJson(dashboardJson, AdminApiResponses.DashboardResponse.class);
        assertNotNull(dashboard);
        assertTrue(dashboard.isSuccess());
        AdminDashboardStats stats = dashboard.getStats();
        assertNotNull(stats);
        assertEquals(125, stats.getTotalUsers());
        assertEquals(92, stats.getTotalCustomers());
        assertEquals(30, stats.getTotalProviders());
        assertEquals(22, stats.getVerifiedProviders());
        assertEquals(5, stats.getPendingVerifications());
        assertEquals(84, stats.getTotalServices());
        assertEquals(210, stats.getTotalBookings());
        assertEquals(14, stats.getPendingBookings());
        assertEquals(160, stats.getCompletedBookings());
        assertEquals(7, stats.getTotalComplaints());

        assertEquals(1, dashboard.getRecentUsers().size());
        User recentUser = dashboard.getRecentUsers().get(0);
        assertTrue(recentUser.isActive());
        assertEquals("2026-12-10", recentUser.getCreatedAt());

        assertEquals(1, dashboard.getRecentBookings().size());
        Booking recentBooking = dashboard.getRecentBookings().get(0);
        assertEquals("BK-1042", recentBooking.getDisplayBookingId());
        assertEquals("Rescheduled", recentBooking.getCancellationReason());

        assertEquals(1, dashboard.getRecentComplaints().size());
        Complaint recentComplaint = dashboard.getRecentComplaints().get(0);
        assertEquals("CMP-204", recentComplaint.getComplaintCode());
        assertEquals(Constants.COMPLAINT_OPEN, recentComplaint.getStatus());

        String providerDetailJson = "{"
                + "\"success\":true,"
                + "\"provider\":{"
                + "\"id\":\"p-1\","
                + "\"business_name\":\"OakLine Woodworks\","
                + "\"full_name\":\"Noah Reed\","
                + "\"verification_status\":\"rejected\","
                + "\"rejection_reason\":\"Expired trade license\","
                + "\"categories\":[\"Carpentry\"],"
                + "\"verification_documents\":[{\"title\":\"Trade License\",\"url\":\"https://example.com/doc.pdf\",\"document_type\":\"License\"}]"
                + "},"
                + "\"services\":[{\"id\":\"s-1\",\"title\":\"Custom Shelving\",\"price\":120.0,\"is_active\":true}],"
                + "\"verification_history\":[{\"decision\":\"rejected\",\"reason\":\"Expired trade license\",\"decided_by\":\"Admin\",\"decided_at\":\"2026-12-12\"}]"
                + "}";
        AdminApiResponses.AdminProviderDetailResponse providerDetail =
                gson.fromJson(providerDetailJson, AdminApiResponses.AdminProviderDetailResponse.class);
        assertNotNull(providerDetail);
        Provider p = providerDetail.getProvider();
        assertNotNull(p);
        assertEquals(Constants.VERIFICATION_REJECTED, p.getVerificationStatus());
        assertEquals("Expired trade license", p.getRejectionReason());
        assertEquals(1, p.getCategories().size());
        assertEquals(1, p.getVerificationDocuments().size());
        assertEquals("Trade License", p.getVerificationDocuments().get(0).getTitle());
        assertEquals(1, providerDetail.getServices().size());
        assertEquals(1, providerDetail.getVerificationHistory().size());

        String categoryJson = "{\"id\":\"cat-1\",\"name\":\"Plumbing\",\"description\":\"Pipes & drains\",\"icon_key\":\"plumbing\",\"service_count\":12,\"is_active\":false}";
        Category cat = gson.fromJson(categoryJson, Category.class);
        assertNotNull(cat);
        assertEquals("Pipes & drains", cat.getDescription());
        assertEquals("plumbing", cat.getIconKey());
        assertEquals(12, cat.getServiceCount());
        assertFalse(cat.isActive());

        String reportJson = "{"
                + "\"success\":true,"
                + "\"report\":{"
                + "\"start_date\":\"2026-12-01\","
                + "\"end_date\":\"2026-12-31\","
                + "\"total_customers\":92,"
                + "\"total_providers\":30,"
                + "\"new_registrations\":14,"
                + "\"total_bookings\":210,"
                + "\"completed_bookings\":160,"
                + "\"cancelled_bookings\":12,"
                + "\"rejected_bookings\":8,"
                + "\"category_popularity\":[{\"category_id\":\"cat-1\",\"category_name\":\"Plumbing\",\"booking_count\":74,\"service_count\":12}]"
                + "}"
                + "}";
        AdminApiResponses.ReportResponse reportResp =
                gson.fromJson(reportJson, AdminApiResponses.ReportResponse.class);
        assertNotNull(reportResp);
        Report report = reportResp.getReport();
        assertNotNull(report);
        assertEquals(14, report.getNewRegistrations());
        assertEquals(12, report.getCancelledBookings());
        assertEquals(8, report.getRejectedBookings());
        assertEquals(1, report.getCategoryPopularity().size());
        assertEquals("Plumbing", report.getCategoryPopularity().get(0).getCategoryName());
        assertEquals(74, report.getCategoryPopularity().get(0).getBookingCount());
    }
}
