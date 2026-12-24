package com.servicelink.app.models;

import androidx.annotation.DrawableRes;

import com.google.gson.annotations.SerializedName;
import com.servicelink.app.utils.IconMapper;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Represents a service listing returned by GET /api/services and GET /api/services/:id.
 */
public class Service implements Serializable {

    @SerializedName("id")
    private final String id;

    @SerializedName("title")
    private final String title;

    @SerializedName("category_id")
    private final String categoryId;

    @SerializedName("category_name")
    private final String categoryName;

    @SerializedName("description")
    private final String description;

    @SerializedName("price")
    private final double price;

    @SerializedName("currency")
    private final String currency;

    @SerializedName("price_unit")
    private final String priceUnit;

    @SerializedName("rating")
    private final double rating;

    @SerializedName("review_count")
    private final int reviewCount;

    @SerializedName("image_url")
    private final String imageUrl;

    @SerializedName("image_public_id")
    private final String imagePublicId;

    @SerializedName("gallery_urls")
    private final List<String> galleryUrls;

    @SerializedName("provider_id")
    private final String providerId;

    @SerializedName("provider_name")
    private final String providerName;

    @SerializedName("provider_avatar_url")
    private final String providerAvatarUrl;

    @SerializedName("provider_description")
    private final String providerDescription;

    @SerializedName("provider_specialty")
    private final String providerSpecialty;

    @SerializedName("provider_location")
    private final String providerLocation;

    @SerializedName("provider_verified")
    private final boolean providerVerified;

    @SerializedName("availability_summary")
    private final String availabilitySummary;

    @SerializedName("is_active")
    private final boolean active;

    @DrawableRes
    private transient int iconResId;

    public Service(
            String id,
            String title,
            String categoryName,
            String description,
            double price,
            String priceUnit,
            double rating,
            int reviewCount,
            String providerName,
            String providerSpecialty,
            String providerLocation,
            boolean providerVerified,
            String availabilitySummary,
            boolean active,
            @DrawableRes int iconResId
    ) {
        this.id = id;
        this.title = title;
        this.categoryId = "";
        this.categoryName = categoryName;
        this.description = description;
        this.price = price;
        this.currency = "ETB";
        this.priceUnit = priceUnit;
        this.rating = rating;
        this.reviewCount = reviewCount;
        this.imageUrl = null;
        this.imagePublicId = null;
        this.galleryUrls = null;
        this.providerId = "";
        this.providerName = providerName;
        this.providerAvatarUrl = null;
        this.providerDescription = "";
        this.providerSpecialty = providerSpecialty;
        this.providerLocation = providerLocation;
        this.providerVerified = providerVerified;
        this.availabilitySummary = availabilitySummary;
        this.active = active;
        this.iconResId = iconResId;
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public String getCategoryId() {
        return categoryId != null ? categoryId : "";
    }

    public String getCategoryName() {
        return categoryName != null ? categoryName : "";
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public double getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency != null && !currency.trim().isEmpty() ? currency : "ETB";
    }

    public String getPriceUnit() {
        return priceUnit != null ? priceUnit : "";
    }

    public double getRating() {
        return rating;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getImagePublicId() {
        return imagePublicId != null ? imagePublicId : "";
    }

    public List<String> getGalleryUrls() {
        return galleryUrls != null ? galleryUrls : Collections.emptyList();
    }

    public String getProviderId() {
        return providerId != null ? providerId : "";
    }

    public String getProviderName() {
        return providerName != null ? providerName : "";
    }

    public String getProviderAvatarUrl() {
        return providerAvatarUrl;
    }

    public String getProviderDescription() {
        return providerDescription != null ? providerDescription : "";
    }

    public String getProviderSpecialty() {
        return providerSpecialty != null ? providerSpecialty : "";
    }

    public String getProviderLocation() {
        return providerLocation != null ? providerLocation : "";
    }

    public boolean isProviderVerified() {
        return providerVerified;
    }

    public String getAvailabilitySummary() {
        return availabilitySummary != null ? availabilitySummary : "";
    }

    public boolean isActive() {
        return active;
    }

    @DrawableRes
    public int getIconResId() {
        if (iconResId != 0) {
            return iconResId;
        }
        return IconMapper.resolveCategoryIcon(null, categoryName);
    }
}
