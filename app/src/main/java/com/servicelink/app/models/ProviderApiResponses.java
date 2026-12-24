package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Gson response DTOs matching the Stage 5 Service Provider & Upload REST API contract.
 */
public final class ProviderApiResponses {

    private ProviderApiResponses() {
    }

    public static class DashboardStats {
        @SerializedName("total_services")
        private int totalServices;

        @SerializedName("pending_bookings")
        private int pendingBookings;

        @SerializedName("accepted_bookings")
        private int acceptedBookings;

        @SerializedName("completed_bookings")
        private int completedBookings;

        @SerializedName("total_reviews")
        private int totalReviews;

        @SerializedName("average_rating")
        private double averageRating;

        public int getTotalServices() {
            return totalServices;
        }

        public int getPendingBookings() {
            return pendingBookings;
        }

        public int getAcceptedBookings() {
            return acceptedBookings;
        }

        public int getCompletedBookings() {
            return completedBookings;
        }

        public int getTotalReviews() {
            return totalReviews;
        }

        public double getAverageRating() {
            return averageRating;
        }
    }

    public static class DashboardResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("provider")
        private Provider provider;

        @SerializedName("stats")
        private DashboardStats stats;

        @SerializedName("recent_bookings")
        private List<Booking> recentBookings;

        @SerializedName("unread_notifications")
        private int unreadNotifications;

        public boolean isSuccess() {
            return success;
        }

        public Provider getProvider() {
            return provider;
        }

        public DashboardStats getStats() {
            return stats;
        }

        public List<Booking> getRecentBookings() {
            return recentBookings != null ? recentBookings : Collections.emptyList();
        }

        public int getUnreadNotifications() {
            return unreadNotifications;
        }
    }

    public static class ProfileResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("provider")
        private Provider provider;

        @SerializedName("user")
        private User user;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Provider getProvider() {
            return provider;
        }

        public User getUser() {
            return user;
        }
    }

    public static class ImageUploadResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName(value = "image_url", alternate = {"url", "secure_url"})
        private String imageUrl;

        @SerializedName("public_id")
        private String publicId;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public String getImageUrl() {
            return imageUrl != null ? imageUrl : "";
        }

        public String getPublicId() {
            return publicId != null ? publicId : "";
        }
    }

    public static class ServiceResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("service")
        private Service service;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Service getService() {
            return service;
        }
    }

    public static class AvailabilityResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("availability")
        private Availability availability;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Availability getAvailability() {
            return availability;
        }
    }
}
