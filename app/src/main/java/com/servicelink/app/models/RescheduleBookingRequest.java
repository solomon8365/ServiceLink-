package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request payload for rescheduling an existing booking to a new date and slot.
 */
public class RescheduleBookingRequest {

    @SerializedName("booking_date")
    private final String bookingDate;

    @SerializedName("preferred_time")
    private final String preferredTime;

    @SerializedName("reason")
    private final String reason;

    public RescheduleBookingRequest(String bookingDate, String preferredTime, String reason) {
        this.bookingDate = bookingDate;
        this.preferredTime = preferredTime;
        this.reason = reason;
    }
}
