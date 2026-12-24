package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Customer/provider dispute or support complaint managed by Administrators.
 */
public class Complaint implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("complaint_code")
    private String complaintCode;

    @SerializedName("customer_id")
    private String customerId;

    @SerializedName("customer_name")
    private String customerName;

    @SerializedName("customer_email")
    private String customerEmail;

    @SerializedName("provider_id")
    private String providerId;

    @SerializedName("provider_name")
    private String providerName;

    @SerializedName("booking_id")
    private String bookingId;

    @SerializedName("service_title")
    private String serviceTitle;

    @SerializedName("subject")
    private String subject;

    @SerializedName("category")
    private String category;

    @SerializedName("description")
    private String description;

    @SerializedName("evidence")
    private List<DisputeApiDtos.EvidenceItem> evidence;

    @SerializedName("history")
    private List<DisputeApiDtos.HistoryItem> history;

    @SerializedName("status")
    private String status;

    @SerializedName("admin_notes")
    private String adminNotes;

    @SerializedName("resolution_summary")
    private String resolutionSummary;

    @SerializedName("handled_by_name")
    private String handledByName;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("resolved_at")
    private String resolvedAt;

    public String getId() {
        return id != null ? id : "";
    }

    public String getComplaintCode() {
        if (complaintCode != null && !complaintCode.trim().isEmpty()) {
            return complaintCode.trim();
        }
        return getId();
    }

    public String getCustomerId() {
        return customerId != null ? customerId : "";
    }

    public String getCustomerName() {
        return customerName != null ? customerName : "";
    }

    public String getCustomerEmail() {
        return customerEmail != null ? customerEmail : "";
    }

    public String getProviderId() {
        return providerId != null ? providerId : "";
    }

    public String getProviderName() {
        return providerName != null ? providerName : "";
    }

    public String getBookingId() {
        return bookingId != null ? bookingId : "";
    }

    public String getServiceTitle() {
        return serviceTitle != null ? serviceTitle : "";
    }

    public String getSubject() {
        return subject != null ? subject : "";
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public String getStatus() {
        return status != null && !status.trim().isEmpty() ? status.trim() : "Open";
    }

    public String getAdminNotes() {
        return adminNotes != null ? adminNotes : "";
    }

    public String getResolutionSummary() {
        return resolutionSummary != null ? resolutionSummary : "";
    }

    public String getHandledByName() {
        return handledByName != null ? handledByName : "";
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }

    public String getResolvedAt() {
        return resolvedAt != null ? resolvedAt : "";
    }

    public String getCategory() {
        return category != null && !category.trim().isEmpty() ? category : "other";
    }

    public List<DisputeApiDtos.EvidenceItem> getEvidence() {
        return evidence != null ? evidence : Collections.emptyList();
    }

    public List<DisputeApiDtos.HistoryItem> getHistory() {
        return history != null ? history : Collections.emptyList();
    }
}
