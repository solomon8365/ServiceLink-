package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/**
 * Conversation summary between a customer and a provider.
 */
public class Conversation implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("customer_id")
    private String customerId;

    @SerializedName("provider_id")
    private String providerId;

    @SerializedName("booking_id")
    private String bookingId;

    @SerializedName("booking_code")
    private String bookingCode;

    @SerializedName("other_participant_id")
    private String otherParticipantId;

    @SerializedName("other_participant_name")
    private String otherParticipantName;

    @SerializedName("other_participant_role")
    private String otherParticipantRole;

    @SerializedName("last_message_preview")
    private String lastMessagePreview;

    @SerializedName("last_message_at")
    private String lastMessageAt;

    @SerializedName("unread_count")
    private int unreadCount;

    public String getId() {
        return id != null ? id : "";
    }

    public String getCustomerId() {
        return customerId != null ? customerId : "";
    }

    public String getProviderId() {
        return providerId != null ? providerId : "";
    }

    public String getBookingId() {
        return bookingId != null ? bookingId : "";
    }

    public String getBookingCode() {
        return bookingCode != null ? bookingCode : "";
    }

    public String getOtherParticipantId() {
        return otherParticipantId != null ? otherParticipantId : "";
    }

    public String getOtherParticipantName() {
        return otherParticipantName != null ? otherParticipantName : "";
    }

    public String getOtherParticipantRole() {
        return otherParticipantRole != null ? otherParticipantRole : "";
    }

    public String getLastMessagePreview() {
        return lastMessagePreview != null ? lastMessagePreview : "";
    }

    public String getLastMessageAt() {
        return lastMessageAt != null ? lastMessageAt : "";
    }

    public int getUnreadCount() {
        return Math.max(0, unreadCount);
    }
}
