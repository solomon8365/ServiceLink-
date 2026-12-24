package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for PATCH /api/bookings/:id/cancel.
 */
public class CancelBookingRequest {

    @SerializedName("reason")
    private final String reason;

    public CancelBookingRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
