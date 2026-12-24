package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * DTOs for Smart Service Moderation, Customer Reporting, Provider Appeals, and Admin Queue.
 */
public final class ModerationApiDtos {

    private ModerationApiDtos() {
    }

    public static class ReportServiceRequest {
        @SerializedName("reason")
        private final String reason;

        @SerializedName("details")
        private final String details;

        @SerializedName("evidence_url")
        private final String evidenceUrl;

        public ReportServiceRequest(String reason, String details, String evidenceUrl) {
            this.reason = reason;
            this.details = details;
            this.evidenceUrl = evidenceUrl;
        }
    }

    public static class ServiceReport {
        @SerializedName("id")
        private String id;
        @SerializedName("service_id")
        private String serviceId;
        @SerializedName("service_title")
        private String serviceTitle;
        @SerializedName("reason")
        private String reason;
        @SerializedName("details")
        private String details;
        @SerializedName("status")
        private String status;
        @SerializedName("created_at")
        private String createdAt;

        public String getId() { return id == null ? "" : id; }
        public String getServiceId() { return serviceId == null ? "" : serviceId; }
        public String getServiceTitle() { return serviceTitle == null ? "" : serviceTitle; }
        public String getReason() { return reason == null ? "" : reason; }
        public String getDetails() { return details == null ? "" : details; }
        public String getStatus() { return status == null ? "pending" : status; }
        public String getCreatedAt() { return createdAt == null ? "" : createdAt; }
    }

    public static class ReportResponse {
        @SerializedName("success")
        private boolean success;
        @SerializedName("message")
        private String message;
        @SerializedName("moderation_status")
        private String moderationStatus;

        public boolean isSuccess() { return success; }
        public String getMessage() { return message == null ? "" : message; }
        public String getModerationStatus() { return moderationStatus == null ? "" : moderationStatus; }
    }

    public static class ModerationEvent {
        @SerializedName("action")
        private String action;
        @SerializedName("actor_type")
        private String actorType;
        @SerializedName("reason")
        private String reason;
        @SerializedName("created_at")
        private String createdAt;

        public String getAction() { return action == null ? "" : action; }
        public String getActorType() { return actorType == null ? "" : actorType; }
        public String getReason() { return reason == null ? "" : reason; }
        public String getCreatedAt() { return createdAt == null ? "" : createdAt; }
    }

    public static class ModerationAppeal {
        @SerializedName("id")
        private String id;
        @SerializedName("message")
        private String message;
        @SerializedName("status")
        private String status;
        @SerializedName("admin_note")
        private String adminNote;
        @SerializedName("created_at")
        private String createdAt;

        public String getId() { return id == null ? "" : id; }
        public String getMessage() { return message == null ? "" : message; }
        public String getStatus() { return status == null ? "pending" : status; }
        public String getAdminNote() { return adminNote == null ? "" : adminNote; }
        public String getCreatedAt() { return createdAt == null ? "" : createdAt; }
    }

    public static class ModeratedServiceItem {
        @SerializedName("id")
        private String id;
        @SerializedName("title")
        private String title;
        @SerializedName("provider_name")
        private String providerName;
        @SerializedName("moderation_status")
        private String moderationStatus;
        @SerializedName("moderation_reason")
        private String moderationReason;
        @SerializedName("active_report_count")
        private int activeReportCount;
        @SerializedName("pending_appeal_count")
        private int pendingAppealCount;

        public String getId() { return id == null ? "" : id; }
        public String getTitle() { return title == null ? "" : title; }
        public String getProviderName() { return providerName == null ? "" : providerName; }
        public String getModerationStatus() { return moderationStatus == null ? "approved" : moderationStatus; }
        public String getModerationReason() { return moderationReason == null ? "" : moderationReason; }
        public int getActiveReportCount() { return activeReportCount; }
        public int getPendingAppealCount() { return pendingAppealCount; }
    }

    public static class ProviderModerationResponse {
        @SerializedName("success")
        private boolean success;
        @SerializedName("service")
        private ModeratedServiceItem service;
        @SerializedName("events")
        private List<ModerationEvent> events;
        @SerializedName("appeals")
        private List<ModerationAppeal> appeals;

        public boolean isSuccess() { return success; }
        public ModeratedServiceItem getService() { return service; }
        public List<ModerationEvent> getEvents() { return events == null ? new ArrayList<>() : events; }
        public List<ModerationAppeal> getAppeals() { return appeals == null ? new ArrayList<>() : appeals; }
    }

    public static class SubmitAppealRequest {
        @SerializedName("message")
        private final String message;

        public SubmitAppealRequest(String message) {
            this.message = message;
        }
    }

    public static class AdminQueueResponse {
        @SerializedName("success")
        private boolean success;
        @SerializedName("services")
        private List<ModeratedServiceItem> services;

        public boolean isSuccess() { return success; }
        public List<ModeratedServiceItem> getServices() { return services == null ? new ArrayList<>() : services; }
    }

    public static class AdminServiceDecisionRequest {
        @SerializedName("action")
        private final String action;
        @SerializedName("reason")
        private final String reason;

        public AdminServiceDecisionRequest(String action, String reason) {
            this.action = action;
            this.reason = reason;
        }
    }
}
