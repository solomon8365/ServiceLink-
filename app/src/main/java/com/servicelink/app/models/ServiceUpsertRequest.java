package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for POST /api/provider/services and PUT /api/provider/services/:id.
 */
public class ServiceUpsertRequest {

    @SerializedName("title")
    private final String title;

    @SerializedName("category_id")
    private final String categoryId;

    @SerializedName("description")
    private final String description;

    @SerializedName("price")
    private final double price;

    @SerializedName("price_unit")
    private final String priceUnit;

    @SerializedName("image_url")
    private final String imageUrl;

    @SerializedName("image_public_id")
    private final String imagePublicId;

    @SerializedName("availability_summary")
    private final String availabilitySummary;

    @SerializedName("is_active")
    private final boolean active;

    public ServiceUpsertRequest(
            String title,
            String categoryId,
            String description,
            double price,
            String priceUnit,
            String imageUrl,
            String availabilitySummary,
            boolean active
    ) {
        this(title, categoryId, description, price, priceUnit, imageUrl, null, availabilitySummary, active);
    }

    public ServiceUpsertRequest(
            String title,
            String categoryId,
            String description,
            double price,
            String priceUnit,
            String imageUrl,
            String imagePublicId,
            String availabilitySummary,
            boolean active
    ) {
        this.title = title;
        this.categoryId = categoryId;
        this.description = description;
        this.price = price;
        this.priceUnit = priceUnit;
        this.imageUrl = imageUrl;
        this.imagePublicId = imagePublicId;
        this.availabilitySummary = availabilitySummary;
        this.active = active;
    }
}
