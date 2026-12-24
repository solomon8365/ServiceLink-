package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Smart service package/bundle model matching backend formatPackageRow().
 */
public class ServicePackage implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("provider_id")
    private String providerId;

    @SerializedName("title")
    private String title;

    @SerializedName("description")
    private String description;

    @SerializedName("original_price")
    private double originalPrice;

    @SerializedName("discount_percent")
    private double discountPercent;

    @SerializedName("package_price")
    private double packagePrice;

    @SerializedName("currency")
    private String currency;

    @SerializedName("savings_amount")
    private double savingsAmount;

    @SerializedName("duration_minutes")
    private int durationMinutes;

    @SerializedName("image_url")
    private String imageUrl;

    @SerializedName("image_public_id")
    private String imagePublicId;

    @SerializedName("is_active")
    private boolean isActive;

    @SerializedName("moderation_status")
    private String moderationStatus;

    @SerializedName("moderation_reason")
    private String moderationReason;

    @SerializedName("provider_name")
    private String providerName;

    @SerializedName("provider_location")
    private String providerLocation;

    @SerializedName("provider_verified")
    private boolean providerVerified;

    @SerializedName("provider_rating")
    private double providerRating;

    @SerializedName("services")
    private List<PackageItem> services;

    public static class PackageItem implements Serializable {
        @SerializedName("service_id")
        private String serviceId;

        @SerializedName("title")
        private String title;

        @SerializedName("price")
        private double price;

        @SerializedName("currency")
        private String currency;

        @SerializedName("quantity")
        private int quantity = 1;

        @SerializedName("category_name")
        private String categoryName;

        @SerializedName("is_active")
        private boolean isActive;

        public String getServiceId() {
            return serviceId == null ? "" : serviceId;
        }

        public String getTitle() {
            return title == null ? "" : title;
        }

        public double getPrice() {
            return price;
        }

        public String getCurrency() {
            return currency != null && !currency.trim().isEmpty() ? currency : "ETB";
        }

        public int getQuantity() {
            return quantity > 0 ? quantity : 1;
        }

        public String getCategoryName() {
            return categoryName == null ? "" : categoryName;
        }

        public boolean isActive() {
            return isActive;
        }
    }

    public String getId() {
        return id == null ? "" : id;
    }

    public String getProviderId() {
        return providerId == null ? "" : providerId;
    }

    public String getTitle() {
        return title == null ? "" : title;
    }

    public String getDescription() {
        return description == null ? "" : description;
    }

    public double getOriginalPrice() {
        return originalPrice;
    }

    public double getDiscountPercent() {
        return discountPercent;
    }

    public double getPackagePrice() {
        return packagePrice;
    }

    public String getCurrency() {
        return currency != null && !currency.trim().isEmpty() ? currency : "ETB";
    }

    public double getSavingsAmount() {
        return savingsAmount;
    }

    public int getDurationMinutes() {
        return durationMinutes > 0 ? durationMinutes : 120;
    }

    public String getImageUrl() {
        return imageUrl == null ? "" : imageUrl;
    }

    public String getImagePublicId() {
        return imagePublicId == null ? "" : imagePublicId;
    }

    public boolean isActive() {
        return isActive;
    }

    public String getModerationStatus() {
        return moderationStatus == null ? "approved" : moderationStatus;
    }

    public String getModerationReason() {
        return moderationReason == null ? "" : moderationReason;
    }

    public String getProviderName() {
        return providerName == null ? "" : providerName;
    }

    public String getProviderLocation() {
        return providerLocation == null ? "" : providerLocation;
    }

    public boolean isProviderVerified() {
        return providerVerified;
    }

    public double getProviderRating() {
        return providerRating;
    }

    public List<PackageItem> getServices() {
        return services == null ? new ArrayList<>() : services;
    }
}
