package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;

/**
 * DTOs for Service Quality completion evidence, customer confirmation, and categorized disputes.
 */
public class DisputeApiDtos {

    public static class EvidenceItem implements Serializable {
        @SerializedName("id")
        private String id;

        @SerializedName("uploader_role")
        private String uploaderRole;

        @SerializedName("url")
        private String url;

        @SerializedName("caption")
        private String caption;

        @SerializedName("created_at")
        private String createdAt;

        public String getId() {
            return id != null ? id : "";
        }

        public String getUploaderRole() {
            return uploaderRole != null ? uploaderRole : "";
        }

        public String getUrl() {
            return url != null ? url : "";
        }

        public String getCaption() {
            return caption != null ? caption : "";
        }

        public String getCreatedAt() {
            return createdAt != null ? createdAt : "";
        }
    }

    public static class HistoryItem implements Serializable {
        @SerializedName("status")
        private String status;

        @SerializedName("note")
        private String note;

        @SerializedName("actor_role")
        private String actorRole;

        @SerializedName("created_at")
        private String createdAt;

        public String getStatus() {
            return status != null ? status : "";
        }

        public String getNote() {
            return note != null ? note : "";
        }

        public String getActorRole() {
            return actorRole != null ? actorRole : "";
        }

        public String getCreatedAt() {
            return createdAt != null ? createdAt : "";
        }
    }

    public static class EvidenceUploadResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("file_url")
        private String fileUrl;

        @SerializedName("public_id")
        private String publicId;

        @SerializedName("mime_type")
        private String mimeType;

        public boolean isSuccess() {
            return success;
        }

        public String getFileUrl() {
            return fileUrl != null ? fileUrl : "";
        }

        public String getPublicId() {
            return publicId != null ? publicId : "";
        }

        public String getMimeType() {
            return mimeType != null ? mimeType : "image/jpeg";
        }
    }

    public static class EvidencePayload {
        @SerializedName("file_url")
        private final String fileUrl;

        @SerializedName("public_id")
        private final String publicId;

        @SerializedName("mime_type")
        private final String mimeType;

        @SerializedName("caption")
        private final String caption;

        public EvidencePayload(String fileUrl, String publicId, String mimeType, String caption) {
            this.fileUrl = fileUrl;
            this.publicId = publicId;
            this.mimeType = mimeType;
            this.caption = caption;
        }
    }

    public static class CreateDisputeRequest {
        @SerializedName("booking_id")
        private final String bookingId;

        @SerializedName("category")
        private final String category;

        @SerializedName("subject")
        private final String subject;

        @SerializedName("description")
        private final String description;

        @SerializedName("evidence")
        private final List<EvidencePayload> evidence;

        public CreateDisputeRequest(
                String bookingId,
                String category,
                String subject,
                String description,
                List<EvidencePayload> evidence
        ) {
            this.bookingId = bookingId;
            this.category = category;
            this.subject = subject;
            this.description = description;
            this.evidence = evidence;
        }
    }
}
