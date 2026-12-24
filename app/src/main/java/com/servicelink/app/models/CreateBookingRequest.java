package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for POST /api/bookings.
 * Customer identity is derived on the server from the JWT Bearer token.
 */
public class CreateBookingRequest {

    @SerializedName("service_id")
    private final String serviceId;

    @SerializedName("booking_date")
    private final String bookingDate;

    @SerializedName("preferred_time")
    private final String preferredTime;

    @SerializedName("location")
    private final String location;

    @SerializedName("notes")
    private final String notes;

    public CreateBookingRequest(
            String serviceId,
            String bookingDate,
            String preferredTime,
            String location,
            String notes
    ) {
        this.serviceId = serviceId;
        this.bookingDate = bookingDate;
        this.preferredTime = preferredTime;
        this.location = location;
        this.notes = notes;
    }

    public String getServiceId() {
        return serviceId;
    }

    public String getBookingDate() {
        return bookingDate;
    }

    public String getPreferredTime() {
        return preferredTime;
    }

    public String getLocation() {
        return location;
    }

    public String getNotes() {
        return notes;
    }
}
