package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Gson request payloads for Stage 6 Administrator REST endpoints.
 */
public final class AdminApiRequests {

    private AdminApiRequests() {
    }

    public static class UserStatusRequest {
        @SerializedName("is_active")
        private final boolean active;

        @SerializedName("reason")
        private final String reason;

        public UserStatusRequest(boolean active, String reason) {
            this.active = active;
            this.reason = reason;
        }
    }

    public static class ProviderVerifyRequest {
        @SerializedName("decision")
        private final String decision;

        @SerializedName("reason")
        private final String reason;

        @SerializedName("note")
        private final String note;

        public ProviderVerifyRequest(String decision, String reason, String note) {
            this.decision = decision;
            this.reason = reason;
            this.note = note;
        }
    }

    public static class CategoryUpsertRequest {
        @SerializedName("name")
        private final String name;

        @SerializedName("description")
        private final String description;

        @SerializedName("icon_key")
        private final String iconKey;

        @SerializedName("image_url")
        private final String imageUrl;

        @SerializedName("image_public_id")
        private final String imagePublicId;

        @SerializedName("is_active")
        private final boolean active;

        public CategoryUpsertRequest(
                String name,
                String description,
                String iconKey,
                String imageUrl,
                boolean active
        ) {
            this(name, description, iconKey, imageUrl, null, active);
        }

        public CategoryUpsertRequest(
                String name,
                String description,
                String iconKey,
                String imageUrl,
                String imagePublicId,
                boolean active
        ) {
            this.name = name;
            this.description = description;
            this.iconKey = iconKey;
            this.imageUrl = imageUrl;
            this.imagePublicId = imagePublicId;
            this.active = active;
        }
    }

    public static class ComplaintUpdateRequest {
        @SerializedName("status")
        private final String status;

        @SerializedName("admin_notes")
        private final String adminNotes;

        @SerializedName("resolution_summary")
        private final String resolutionSummary;

        public ComplaintUpdateRequest(String status, String adminNotes, String resolutionSummary) {
            this.status = status;
            this.adminNotes = adminNotes;
            this.resolutionSummary = resolutionSummary;
        }
    }

    public static class AdminProfileUpdateRequest {
        @SerializedName("full_name")
        private final String fullName;

        @SerializedName("phone")
        private final String phone;

        public AdminProfileUpdateRequest(String fullName, String phone) {
            this.fullName = fullName;
            this.phone = phone;
        }
    }

    public static class ChangePasswordRequest {
        @SerializedName("current_password")
        private final String currentPassword;

        @SerializedName("new_password")
        private final String newPassword;

        @SerializedName("confirm_password")
        private final String confirmPassword;

        public ChangePasswordRequest(String currentPassword, String newPassword, String confirmPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
            this.confirmPassword = confirmPassword;
        }
    }
}
