package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/**
 * Customer review returned by GET /api/reviews, POST /api/reviews, and GET /api/provider/reviews.
 */
public class Review implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("booking_id")
    private String bookingId;

    @SerializedName("service_id")
    private String serviceId;

    @SerializedName("service_title")
    private String serviceTitle;

    @SerializedName("provider_id")
    private String providerId;

    @SerializedName("customer_name")
    private String customerName;

    @SerializedName("rating")
    private int rating;

    @SerializedName("comment")
    private String comment;

    @SerializedName("created_at")
    private String createdAt;

    public Review() {
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getBookingId() {
        return bookingId != null ? bookingId : "";
    }

    public String getServiceId() {
        return serviceId != null ? serviceId : "";
    }

    public String getServiceTitle() {
        return serviceTitle != null ? serviceTitle : "";
    }

    public String getProviderId() {
        return providerId != null ? providerId : "";
    }

    public String getCustomerName() {
        return customerName != null && !customerName.trim().isEmpty() ? customerName : "Customer";
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment != null ? comment : "";
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }
}
