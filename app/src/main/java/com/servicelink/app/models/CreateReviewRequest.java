package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for POST /api/reviews.
 */
public class CreateReviewRequest {

    @SerializedName("booking_id")
    private final String bookingId;

    @SerializedName("rating")
    private final int rating;

    @SerializedName("comment")
    private final String comment;

    public CreateReviewRequest(String bookingId, int rating, String comment) {
        this.bookingId = bookingId;
        this.rating = rating;
        this.comment = comment;
    }

    public String getBookingId() {
        return bookingId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }
}
