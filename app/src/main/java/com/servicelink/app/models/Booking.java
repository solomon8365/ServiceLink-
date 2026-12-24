package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;
import com.servicelink.app.utils.Constants;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Represents a service booking between a customer and a provider.
 */
public class Booking implements Serializable {

    @SerializedName("id")
    private final String id;

    @SerializedName("booking_code")
    private String bookingCode;

    @SerializedName("service_id")
    private final String serviceId;

    @SerializedName("service_title")
    private final String serviceTitle;

    @SerializedName("category_name")
    private final String categoryName;

    @SerializedName("customer_id")
    private final String customerId;

    @SerializedName("customer_name")
    private final String customerName;

    @SerializedName("provider_id")
    private final String providerId;

    @SerializedName("provider_name")
    private final String providerName;

    @SerializedName("booking_date")
    private final String bookingDate;

    @SerializedName("preferred_time")
    private final String preferredTime;

    @SerializedName("rescheduled_from_date")
    private String rescheduledFromDate;

    @SerializedName("rescheduled_from_time")
    private String rescheduledFromTime;

    @SerializedName("location")
    private final String location;

    @SerializedName("notes")
    private final String notes;

    @SerializedName("rejection_reason")
    private String rejectionReason;

    @SerializedName("cancellation_reason")
    private String cancellationReason;

    @SerializedName("price")
    private final double price;

    @SerializedName("currency")
    private String currency;

    @SerializedName("status")
    private String status;

    @SerializedName("quality_status")
    private String qualityStatus;

    @SerializedName("completion_note")
    private String completionNote;

    @SerializedName("active_complaint_id")
    private String activeComplaintId;

    @SerializedName("can_cancel")
    private Boolean canCancel;

    @SerializedName("can_reschedule")
    private Boolean canReschedule;

    @SerializedName("can_confirm_completion")
    private Boolean canConfirmCompletion;

    @SerializedName("can_report_issue")
    private Boolean canReportIssue;

    @SerializedName("can_review")
    private Boolean canReview;

    @SerializedName("has_review")
    private Boolean hasReview;

    @SerializedName("completion_evidence")
    private List<DisputeApiDtos.EvidenceItem> completionEvidence;

    @SerializedName("status_history")
    private List<StatusHistoryItem> statusHistory;

    public Booking(
            String id,
            String serviceTitle,
            String categoryName,
            String customerName,
            String providerName,
            String bookingDate,
            String preferredTime,
            String location,
            String notes,
            double price,
            String status
    ) {
        this.id = id;
        this.serviceId = "";
        this.serviceTitle = serviceTitle;
        this.categoryName = categoryName;
        this.customerId = "";
        this.customerName = customerName;
        this.providerId = "";
        this.providerName = providerName;
        this.bookingDate = bookingDate;
        this.preferredTime = preferredTime;
        this.location = location;
        this.notes = notes;
        this.price = price;
        this.status = status;
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getServiceId() {
        return serviceId != null ? serviceId : "";
    }

    public String getServiceTitle() {
        return serviceTitle != null ? serviceTitle : "";
    }

    public String getCategoryName() {
        return categoryName != null ? categoryName : "";
    }

    public String getCustomerId() {
        return customerId != null ? customerId : "";
    }

    public String getCustomerName() {
        return customerName != null ? customerName : "";
    }

    public String getProviderId() {
        return providerId != null ? providerId : "";
    }

    public String getProviderName() {
        return providerName != null ? providerName : "";
    }

    public String getBookingDate() {
        return bookingDate != null ? bookingDate : "";
    }

    public String getPreferredTime() {
        return preferredTime != null ? preferredTime : "";
    }

    public String getRescheduledFromDate() {
        return rescheduledFromDate != null ? rescheduledFromDate : "";
    }

    public String getRescheduledFromTime() {
        return rescheduledFromTime != null ? rescheduledFromTime : "";
    }

    public String getLocation() {
        return location != null ? location : "";
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public String getRejectionReason() {
        return rejectionReason != null ? rejectionReason : "";
    }

    public String getCancellationReason() {
        return cancellationReason != null ? cancellationReason : "";
    }

    public String getDisplayBookingId() {
        if (bookingCode != null && !bookingCode.trim().isEmpty()) {
            return bookingCode.trim();
        }
        return getId();
    }

    public double getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency != null && !currency.trim().isEmpty() ? currency : "ETB";
    }

    public String getStatus() {
        return status != null ? status : "";
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isCanCancel() {
        if (canCancel != null) {
            return canCancel;
        }
        return Constants.STATUS_PENDING.equalsIgnoreCase(status)
                || Constants.STATUS_ACCEPTED.equalsIgnoreCase(status);
    }

    public boolean isCanReschedule() {
        if (canReschedule != null) {
            return canReschedule;
        }
        return Constants.STATUS_PENDING.equalsIgnoreCase(status)
                || Constants.STATUS_ACCEPTED.equalsIgnoreCase(status);
    }

    public boolean isCanReview() {
        if (canReview != null) {
            return canReview && !isHasReview();
        }
        return Constants.STATUS_COMPLETED.equalsIgnoreCase(status) && !isHasReview();
    }

    public boolean isHasReview() {
        return Boolean.TRUE.equals(hasReview);
    }

    public void setHasReview(boolean reviewed) {
        this.hasReview = reviewed;
        if (reviewed) {
            this.canReview = false;
        }
    }

    public boolean canProviderAcceptOrReject() {
        return Constants.STATUS_PENDING.equalsIgnoreCase(getStatus());
    }

    /**
     * Returns the next allowed lifecycle status for a provider after acceptance:
     * Accepted -> In Progress -> Completed.
     */
    public String getNextProviderStatus() {
        if (Constants.STATUS_ACCEPTED.equalsIgnoreCase(getStatus())) {
            return Constants.STATUS_IN_PROGRESS;
        }
        if (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(getStatus())) {
            return Constants.STATUS_COMPLETED;
        }
        return null;
    }

    public boolean canProviderAdvanceStatus() {
        return getNextProviderStatus() != null;
    }

    public List<StatusHistoryItem> getStatusHistory() {
        return statusHistory != null ? statusHistory : Collections.emptyList();
    }

    public String getQualityStatus() {
        return qualityStatus != null ? qualityStatus : "none";
    }

    public String getCompletionNote() {
        return completionNote != null ? completionNote : "";
    }

    public String getActiveComplaintId() {
        return activeComplaintId != null ? activeComplaintId : "";
    }

    public boolean isCanConfirmCompletion() {
        return Boolean.TRUE.equals(canConfirmCompletion)
                || (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)
                && "awaiting_confirmation".equalsIgnoreCase(getQualityStatus()));
    }

    public boolean isCanReportIssue() {
        if (canReportIssue != null) {
            return canReportIssue;
        }
        return (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)
                || Constants.STATUS_COMPLETED.equalsIgnoreCase(status))
                && !"disputed".equalsIgnoreCase(getQualityStatus());
    }

    public List<DisputeApiDtos.EvidenceItem> getCompletionEvidence() {
        return completionEvidence != null ? completionEvidence : Collections.emptyList();
    }

    public static class StatusHistoryItem implements Serializable {
        @SerializedName("status")
        private String status;

        @SerializedName("note")
        private String note;

        @SerializedName("created_at")
        private String createdAt;

        public String getStatus() {
            return status != null ? status : "";
        }

        public String getNote() {
            return note != null ? note : "";
        }

        public String getCreatedAt() {
            return createdAt != null ? createdAt : "";
        }
    }
}
