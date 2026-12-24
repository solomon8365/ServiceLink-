package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Real-time platform statistics returned by GET /api/admin/dashboard.
 */
public class AdminDashboardStats {

    @SerializedName("total_users")
    private int totalUsers;

    @SerializedName("total_customers")
    private int totalCustomers;

    @SerializedName("total_providers")
    private int totalProviders;

    @SerializedName("verified_providers")
    private int verifiedProviders;

    @SerializedName("pending_verifications")
    private int pendingVerifications;

    @SerializedName("total_services")
    private int totalServices;

    @SerializedName("total_bookings")
    private int totalBookings;

    @SerializedName("pending_bookings")
    private int pendingBookings;

    @SerializedName("completed_bookings")
    private int completedBookings;

    @SerializedName("total_complaints")
    private int totalComplaints;

    public int getTotalUsers() {
        return Math.max(0, totalUsers);
    }

    public int getTotalCustomers() {
        return Math.max(0, totalCustomers);
    }

    public int getTotalProviders() {
        return Math.max(0, totalProviders);
    }

    public int getVerifiedProviders() {
        return Math.max(0, verifiedProviders);
    }

    public int getPendingVerifications() {
        return Math.max(0, pendingVerifications);
    }

    public int getTotalServices() {
        return Math.max(0, totalServices);
    }

    public int getTotalBookings() {
        return Math.max(0, totalBookings);
    }

    public int getPendingBookings() {
        return Math.max(0, pendingBookings);
    }

    public int getCompletedBookings() {
        return Math.max(0, completedBookings);
    }

    public int getTotalComplaints() {
        return Math.max(0, totalComplaints);
    }
}
