package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Aggregated platform analytics returned by GET /api/admin/reports.
 */
public class Report {

    @SerializedName("start_date")
    private String startDate;

    @SerializedName("end_date")
    private String endDate;

    @SerializedName("total_customers")
    private int totalCustomers;

    @SerializedName("total_providers")
    private int totalProviders;

    @SerializedName("new_registrations")
    private int newRegistrations;

    @SerializedName("total_bookings")
    private int totalBookings;

    @SerializedName("completed_bookings")
    private int completedBookings;

    @SerializedName("cancelled_bookings")
    private int cancelledBookings;

    @SerializedName("rejected_bookings")
    private int rejectedBookings;

    @SerializedName("category_popularity")
    private List<CategoryPopularity> categoryPopularity;

    public String getStartDate() {
        return startDate != null ? startDate : "";
    }

    public String getEndDate() {
        return endDate != null ? endDate : "";
    }

    public int getTotalCustomers() {
        return Math.max(0, totalCustomers);
    }

    public int getTotalProviders() {
        return Math.max(0, totalProviders);
    }

    public int getNewRegistrations() {
        return Math.max(0, newRegistrations);
    }

    public int getTotalBookings() {
        return Math.max(0, totalBookings);
    }

    public int getCompletedBookings() {
        return Math.max(0, completedBookings);
    }

    public int getCancelledBookings() {
        return Math.max(0, cancelledBookings);
    }

    public int getRejectedBookings() {
        return Math.max(0, rejectedBookings);
    }

    public List<CategoryPopularity> getCategoryPopularity() {
        return categoryPopularity != null ? categoryPopularity : Collections.emptyList();
    }

    public static class CategoryPopularity {
        @SerializedName("category_id")
        private String categoryId;

        @SerializedName("category_name")
        private String categoryName;

        @SerializedName("booking_count")
        private int bookingCount;

        @SerializedName("service_count")
        private int serviceCount;

        public String getCategoryId() {
            return categoryId != null ? categoryId : "";
        }

        public String getCategoryName() {
            return categoryName != null ? categoryName : "";
        }

        public int getBookingCount() {
            return Math.max(0, bookingCount);
        }

        public int getServiceCount() {
            return Math.max(0, serviceCount);
        }
    }
}
