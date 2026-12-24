package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;

/**
 * Recommendation item returned by GET /api/recommendations.
 */
public class ServiceRecommendation implements Serializable {

    @SerializedName("recommendation_score")
    private double recommendationScore;

    @SerializedName("recommendation_reason")
    private String recommendationReason;

    @SerializedName("service")
    private Service service;

    @SerializedName("provider")
    private Provider provider;

    @SerializedName("category")
    private Category category;

    @SerializedName("price")
    private double price;

    @SerializedName("price_unit")
    private String priceUnit;

    @SerializedName("currency")
    private String currency;

    @SerializedName("provider_rating")
    private double providerRating;

    @SerializedName("provider_review_count")
    private int providerReviewCount;

    @SerializedName("verification_status")
    private String verificationStatus;

    @SerializedName("is_verified")
    private boolean verified;

    @SerializedName("availability_summary")
    private String availabilitySummary;

    @SerializedName("availability")
    private AvailabilityInfo availability;

    public double getRecommendationScore() {
        return recommendationScore;
    }

    public String getRecommendationReason() {
        return recommendationReason != null ? recommendationReason : "";
    }

    public Service getService() {
        return service;
    }

    public Provider getProvider() {
        return provider;
    }

    public Category getCategory() {
        return category;
    }

    public double getPrice() {
        if (price > 0) return price;
        return service != null ? service.getPrice() : 0.0;
    }

    public String getPriceUnit() {
        if (priceUnit != null && !priceUnit.isEmpty()) return priceUnit;
        return service != null ? service.getPriceUnit() : "";
    }

    public String getCurrency() {
        return currency != null ? currency.trim() : "";
    }

    public double getProviderRating() {
        if (providerRating > 0) return providerRating;
        if (provider != null && provider.getRating() > 0) return provider.getRating();
        return service != null ? service.getRating() : 0.0;
    }

    public int getProviderReviewCount() {
        if (providerReviewCount > 0) return providerReviewCount;
        if (provider != null && provider.getReviewCount() > 0) return provider.getReviewCount();
        return service != null ? service.getReviewCount() : 0;
    }

    public String getVerificationStatus() {
        return verificationStatus != null ? verificationStatus : "";
    }

    public boolean isVerified() {
        return verified || (provider != null && provider.isVerified()) || (service != null && service.isProviderVerified());
    }

    public String getAvailabilitySummary() {
        if (availabilitySummary != null && !availabilitySummary.isEmpty()) return availabilitySummary;
        return service != null ? service.getAvailabilitySummary() : "";
    }

    public AvailabilityInfo getAvailability() {
        return availability;
    }

    public String getServiceTitle() {
        return service != null ? service.getTitle() : "";
    }

    public String getServiceId() {
        return service != null ? service.getId() : "";
    }

    public String getProviderName() {
        if (provider != null && provider.getName() != null && !provider.getName().isEmpty()) {
            return provider.getName();
        }
        return service != null ? service.getProviderName() : "";
    }

    public String getCategoryName() {
        if (category != null && category.getName() != null) return category.getName();
        return service != null ? service.getCategoryName() : "";
    }

    public static class AvailabilityInfo implements Serializable {
        @SerializedName("is_accepting_bookings")
        private boolean acceptingBookings;

        @SerializedName("has_schedule")
        private boolean hasSchedule;

        @SerializedName("available_day_count")
        private int availableDayCount;

        @SerializedName("is_unavailable_today")
        private boolean unavailableToday;

        public boolean isAcceptingBookings() {
            return acceptingBookings;
        }

        public boolean isHasSchedule() {
            return hasSchedule;
        }

        public int getAvailableDayCount() {
            return availableDayCount;
        }

        public boolean isUnavailableToday() {
            return unavailableToday;
        }
    }
}
