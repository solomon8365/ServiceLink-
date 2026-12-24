package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Gson response DTOs matching the Stage 4 Customer REST API contract.
 */
public final class CustomerApiResponses {

    private CustomerApiResponses() {
    }

    public static class PaginationInfo {
        @SerializedName("page")
        private int page = 1;

        @SerializedName("limit")
        private int limit = 20;

        @SerializedName("total")
        private int total;

        @SerializedName("total_pages")
        private int totalPages = 1;

        public int getPage() {
            return page;
        }

        public int getLimit() {
            return limit;
        }

        public int getTotal() {
            return total;
        }

        public int getTotalPages() {
            return Math.max(1, totalPages);
        }

        public boolean hasMore() {
            return page < getTotalPages();
        }
    }

    public static class CategoriesResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("categories")
        private List<Category> categories;

        public boolean isSuccess() {
            return success;
        }

        public List<Category> getCategories() {
            return categories != null ? categories : Collections.emptyList();
        }
    }

    public static class ServicesResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("services")
        private List<Service> services;

        @SerializedName("pagination")
        private PaginationInfo pagination;

        public boolean isSuccess() {
            return success;
        }

        public List<Service> getServices() {
            return services != null ? services : Collections.emptyList();
        }

        public PaginationInfo getPagination() {
            return pagination;
        }
    }

    public static class ServiceDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("service")
        private Service service;

        @SerializedName("provider")
        private Provider provider;

        @SerializedName("reviews")
        private List<Review> reviews;

        public boolean isSuccess() {
            return success;
        }

        public Service getService() {
            return service;
        }

        public Provider getProvider() {
            return provider;
        }

        public List<Review> getReviews() {
            return reviews != null ? reviews : Collections.emptyList();
        }
    }

    public static class AvailabilityResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("date")
        private String date;

        @SerializedName("is_available")
        private boolean available;

        @SerializedName("availability_summary")
        private String availabilitySummary;

        @SerializedName("slots")
        private List<String> slots;

        @SerializedName("slot_duration_minutes")
        private int slotDurationMinutes = 120;

        public boolean isSuccess() {
            return success;
        }

        public String getDate() {
            return date != null ? date : "";
        }

        public boolean isAvailable() {
            return available;
        }

        public String getAvailabilitySummary() {
            return availabilitySummary != null ? availabilitySummary : "";
        }

        public int getSlotDurationMinutes() {
            return slotDurationMinutes > 0 ? slotDurationMinutes : 120;
        }

        public List<String> getSlots() {
            return slots != null ? slots : Collections.emptyList();
        }
    }

    public static class CalendarAvailabilityResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("month")
        private String month;

        @SerializedName("is_bookable")
        private boolean bookable;

        @SerializedName("days")
        private List<CalendarDay> days;

        public boolean isSuccess() {
            return success;
        }

        public String getMonth() {
            return month != null ? month : "";
        }

        public boolean isBookable() {
            return bookable;
        }

        public List<CalendarDay> getDays() {
            return days != null ? days : Collections.emptyList();
        }
    }

    public static class CalendarDay {
        @SerializedName("date")
        private String date;

        @SerializedName("status")
        private String status;

        @SerializedName("available_slots_count")
        private int availableSlotsCount;

        public String getDate() {
            return date != null ? date : "";
        }

        public String getStatus() {
            return status != null ? status : "unavailable";
        }

        public int getAvailableSlotsCount() {
            return availableSlotsCount;
        }
    }

    public static class ProvidersResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("providers")
        private List<Provider> providers;

        public boolean isSuccess() {
            return success;
        }

        public List<Provider> getProviders() {
            return providers != null ? providers : Collections.emptyList();
        }
    }

    public static class ProviderDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("provider")
        private Provider provider;

        @SerializedName("services")
        private List<Service> services;

        @SerializedName("reviews")
        private List<Review> reviews;

        public boolean isSuccess() {
            return success;
        }

        public Provider getProvider() {
            return provider;
        }

        public List<Service> getServices() {
            return services != null ? services : Collections.emptyList();
        }

        public List<Review> getReviews() {
            return reviews != null ? reviews : Collections.emptyList();
        }
    }

    public static class BookingsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("bookings")
        private List<Booking> bookings;

        @SerializedName("pagination")
        private PaginationInfo pagination;

        public boolean isSuccess() {
            return success;
        }

        public List<Booking> getBookings() {
            return bookings != null ? bookings : Collections.emptyList();
        }

        public PaginationInfo getPagination() {
            return pagination;
        }
    }

    public static class BookingDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("booking")
        private Booking booking;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Booking getBooking() {
            return booking;
        }
    }

    public static class ReviewsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("reviews")
        private List<Review> reviews;

        @SerializedName("average_rating")
        private double averageRating;

        @SerializedName("total_reviews")
        private int totalReviews;

        public boolean isSuccess() {
            return success;
        }

        public List<Review> getReviews() {
            return reviews != null ? reviews : Collections.emptyList();
        }

        public double getAverageRating() {
            return averageRating;
        }

        public int getTotalReviews() {
            return totalReviews;
        }
    }

    public static class ReviewResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("review")
        private Review review;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Review getReview() {
            return review;
        }
    }

    public static class NotificationsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("notifications")
        private List<Notification> notifications;

        @SerializedName("unread_count")
        private int unreadCount;

        public boolean isSuccess() {
            return success;
        }

        public List<Notification> getNotifications() {
            return notifications != null ? notifications : Collections.emptyList();
        }

        public int getUnreadCount() {
            return unreadCount;
        }
    }

    public static class UnreadCountResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("unread_count")
        private int unreadCount;

        public boolean isSuccess() {
            return success;
        }

        public int getUnreadCount() {
            return Math.max(0, unreadCount);
        }
    }

    public static class BasicApiResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("unread_count")
        private Integer unreadCount;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public Integer getUnreadCount() {
            return unreadCount;
        }
    }

    public static class RecommendationsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("recommendations")
        private List<ServiceRecommendation> recommendations;

        public boolean isSuccess() {
            return success;
        }

        public List<ServiceRecommendation> getRecommendations() {
            return recommendations != null ? recommendations : Collections.emptyList();
        }
    }
}
