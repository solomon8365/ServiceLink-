package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Gson response DTOs matching the Stage 6 Administrator REST API contract.
 */
public final class AdminApiResponses {

    private AdminApiResponses() {
    }

    public static class DashboardResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("stats")
        private AdminDashboardStats stats;

        @SerializedName("recent_users")
        private List<User> recentUsers;

        @SerializedName("recent_bookings")
        private List<Booking> recentBookings;

        @SerializedName("recent_complaints")
        private List<Complaint> recentComplaints;

        public boolean isSuccess() {
            return success;
        }

        public AdminDashboardStats getStats() {
            return stats;
        }

        public List<User> getRecentUsers() {
            return recentUsers != null ? recentUsers : Collections.emptyList();
        }

        public List<Booking> getRecentBookings() {
            return recentBookings != null ? recentBookings : Collections.emptyList();
        }

        public List<Complaint> getRecentComplaints() {
            return recentComplaints != null ? recentComplaints : Collections.emptyList();
        }
    }

    public static class UsersResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("users")
        private List<User> users;

        @SerializedName("pagination")
        private CustomerApiResponses.PaginationInfo pagination;

        public boolean isSuccess() {
            return success;
        }

        public List<User> getUsers() {
            return users != null ? users : Collections.emptyList();
        }

        public CustomerApiResponses.PaginationInfo getPagination() {
            return pagination;
        }
    }

    public static class UserDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("user")
        private User user;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public User getUser() {
            return user;
        }
    }

    public static class ProvidersListResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("providers")
        private List<Provider> providers;

        @SerializedName("pagination")
        private CustomerApiResponses.PaginationInfo pagination;

        public boolean isSuccess() {
            return success;
        }

        public List<Provider> getProviders() {
            return providers != null ? providers : Collections.emptyList();
        }

        public CustomerApiResponses.PaginationInfo getPagination() {
            return pagination;
        }
    }

    public static class VerificationDecisionItem {
        @SerializedName("decision")
        private String decision;

        @SerializedName("reason")
        private String reason;

        @SerializedName("decided_by")
        private String decidedBy;

        @SerializedName("decided_at")
        private String decidedAt;

        public String getDecision() {
            return decision != null ? decision : "";
        }

        public String getReason() {
            return reason != null ? reason : "";
        }

        public String getDecidedBy() {
            return decidedBy != null ? decidedBy : "";
        }

        public String getDecidedAt() {
            return decidedAt != null ? decidedAt : "";
        }
    }

    public static class AdminProviderDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("provider")
        private Provider provider;

        @SerializedName("services")
        private List<Service> services;

        @SerializedName("verification_history")
        private List<VerificationDecisionItem> verificationHistory;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Provider getProvider() {
            return provider;
        }

        public List<Service> getServices() {
            return services != null ? services : Collections.emptyList();
        }

        public List<VerificationDecisionItem> getVerificationHistory() {
            return verificationHistory != null ? verificationHistory : Collections.emptyList();
        }
    }

    public static class CategoryMutationResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("category")
        private Category category;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Category getCategory() {
            return category;
        }
    }

    public static class ComplaintsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("complaints")
        private List<Complaint> complaints;

        @SerializedName("pagination")
        private CustomerApiResponses.PaginationInfo pagination;

        public boolean isSuccess() {
            return success;
        }

        public List<Complaint> getComplaints() {
            return complaints != null ? complaints : Collections.emptyList();
        }

        public CustomerApiResponses.PaginationInfo getPagination() {
            return pagination;
        }
    }

    public static class ComplaintDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("complaint")
        private Complaint complaint;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Complaint getComplaint() {
            return complaint;
        }
    }

    public static class ReportResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("report")
        private Report report;

        public boolean isSuccess() {
            return success;
        }

        public Report getReport() {
            return report;
        }
    }
}
