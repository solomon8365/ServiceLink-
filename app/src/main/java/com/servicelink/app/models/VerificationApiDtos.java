package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * DTOs for Provider Verification submission, document upload, and status tracking.
 */
public class VerificationApiDtos {

    public static class VerificationStatusResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("verification")
        private VerificationDetails verification;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public VerificationDetails getVerification() {
            return verification;
        }
    }

    public static class VerificationDetails {
        @SerializedName("verification_status")
        private String verificationStatus;

        @SerializedName("is_verified")
        private boolean verified;

        @SerializedName("rejection_reason")
        private String rejectionReason;

        @SerializedName("verification_notes")
        private String verificationNotes;

        @SerializedName("verified_at")
        private String verifiedAt;

        @SerializedName("submitted_at")
        private String submittedAt;

        @SerializedName("resubmission_count")
        private int resubmissionCount;

        @SerializedName("documents")
        private List<VerificationDocumentItem> documents;

        @SerializedName("verification_history")
        private List<AdminApiResponses.VerificationDecisionItem> verificationHistory;

        public String getVerificationStatus() {
            return verificationStatus != null ? verificationStatus : "pending";
        }

        public boolean isVerified() {
            return verified;
        }

        public String getRejectionReason() {
            return rejectionReason != null ? rejectionReason : "";
        }

        public String getVerificationNotes() {
            return verificationNotes != null ? verificationNotes : "";
        }

        public String getVerifiedAt() {
            return verifiedAt != null ? verifiedAt : "";
        }

        public String getSubmittedAt() {
            return submittedAt != null ? submittedAt : "";
        }

        public int getResubmissionCount() {
            return resubmissionCount;
        }

        public List<VerificationDocumentItem> getDocuments() {
            return documents != null ? documents : Collections.emptyList();
        }

        public List<AdminApiResponses.VerificationDecisionItem> getVerificationHistory() {
            return verificationHistory != null ? verificationHistory : Collections.emptyList();
        }
    }

    public static class VerificationDocumentItem {
        @SerializedName("id")
        private String id;

        @SerializedName("document_type")
        private String documentType;

        @SerializedName("title")
        private String title;

        @SerializedName("url")
        private String url;

        @SerializedName("public_id")
        private String publicId;

        @SerializedName("resource_type")
        private String resourceType;

        @SerializedName("mime_type")
        private String mimeType;

        @SerializedName("status")
        private String status;

        @SerializedName("created_at")
        private String createdAt;

        public String getId() {
            return id != null ? id : "";
        }

        public String getDocumentType() {
            return documentType != null ? documentType : "";
        }

        public String getTitle() {
            return title != null ? title : "";
        }

        public String getUrl() {
            return url != null ? url : "";
        }

        public String getStatus() {
            return status != null ? status : "";
        }

        public String getCreatedAt() {
            return createdAt != null ? createdAt : "";
        }
    }

    public static class DocumentUploadResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("file_url")
        private String fileUrl;

        @SerializedName("public_id")
        private String publicId;

        @SerializedName("resource_type")
        private String resourceType;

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

        public String getResourceType() {
            return resourceType != null ? resourceType : "image";
        }

        public String getMimeType() {
            return mimeType != null ? mimeType : "";
        }
    }

    public static class AttachVerificationDocumentRequest {
        @SerializedName("document_type")
        private final String documentType;

        @SerializedName("title")
        private final String title;

        @SerializedName("file_url")
        private final String fileUrl;

        @SerializedName("public_id")
        private final String publicId;

        @SerializedName("resource_type")
        private final String resourceType;

        @SerializedName("mime_type")
        private final String mimeType;

        public AttachVerificationDocumentRequest(
                String documentType,
                String title,
                String fileUrl,
                String publicId,
                String resourceType,
                String mimeType
        ) {
            this.documentType = documentType;
            this.title = title;
            this.fileUrl = fileUrl;
            this.publicId = publicId;
            this.resourceType = resourceType;
            this.mimeType = mimeType;
        }
    }

    public static class AttachVerificationDocumentResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("document")
        private VerificationDocumentItem document;

        public VerificationDocumentItem getDocument() {
            return document;
        }

        public String getMessage() {
            return message != null ? message : "";
        }
    }

    public static class SubmitVerificationRequest {
        @SerializedName("note")
        private final String note;

        public SubmitVerificationRequest(String note) {
            this.note = note;
        }
    }

    public static class SubmitVerificationResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("verification_status")
        private String verificationStatus;

        public String getMessage() {
            return message != null ? message : "";
        }
    }

    public static class DocumentAccessResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("access_url")
        private String accessUrl;

        public String getAccessUrl() {
            return accessUrl != null ? accessUrl : "";
        }
    }
}
