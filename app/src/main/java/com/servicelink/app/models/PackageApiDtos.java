package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;

/**
 * Request and response DTOs for Smart Service Packages & Bundles endpoints.
 */
public final class PackageApiDtos {

    private PackageApiDtos() {
    }

    public static class PackageListResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("packages")
        private List<ServicePackage> packages;

        @SerializedName("pagination")
        private CustomerApiResponses.PaginationInfo pagination;

        @SerializedName("message")
        private String message;

        public boolean isSuccess() {
            return success;
        }

        public List<ServicePackage> getPackages() {
            return packages == null ? new ArrayList<>() : packages;
        }

        public CustomerApiResponses.PaginationInfo getPagination() {
            return pagination;
        }

        public String getMessage() {
            return message == null ? "" : message;
        }
    }

    public static class PackageDetailResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("package")
        private ServicePackage servicePackage;

        @SerializedName("message")
        private String message;

        public boolean isSuccess() {
            return success;
        }

        public ServicePackage getServicePackage() {
            return servicePackage;
        }

        public String getMessage() {
            return message == null ? "" : message;
        }
    }

    public static class PackageUpsertRequest {
        @SerializedName("title")
        private final String title;

        @SerializedName("description")
        private final String description;

        @SerializedName("service_ids")
        private final List<String> serviceIds;

        @SerializedName("discount_percent")
        private final double discountPercent;

        @SerializedName("duration_minutes")
        private final int durationMinutes;

        @SerializedName("is_active")
        private final boolean isActive;

        public PackageUpsertRequest(
                String title,
                String description,
                List<String> serviceIds,
                double discountPercent,
                int durationMinutes,
                boolean isActive
        ) {
            this.title = title;
            this.description = description;
            this.serviceIds = serviceIds;
            this.discountPercent = discountPercent;
            this.durationMinutes = durationMinutes;
            this.isActive = isActive;
        }
    }

    public static class PackageStatusRequest {
        @SerializedName("is_active")
        private final boolean isActive;

        public PackageStatusRequest(boolean isActive) {
            this.isActive = isActive;
        }
    }

    public static class PackageModerateRequest {
        @SerializedName("moderation_status")
        private final String moderationStatus;

        @SerializedName("moderation_reason")
        private final String moderationReason;

        public PackageModerateRequest(String moderationStatus, String moderationReason) {
            this.moderationStatus = moderationStatus;
            this.moderationReason = moderationReason;
        }
    }
}
