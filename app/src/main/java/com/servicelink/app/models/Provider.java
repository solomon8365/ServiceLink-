package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.Locale;

/**
 * Service Provider profile used for both public customer profiles and provider profile management.
 */
public class Provider implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("user_id")
    private String userId;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("business_name")
    private String businessName;

    @SerializedName("name")
    private String name;

    @SerializedName("avatar_url")
    private String avatarUrl;

    @SerializedName("avatar_public_id")
    private String avatarPublicId;

    @SerializedName("email")
    private String email;

    @SerializedName("phone")
    private String phone;

    @SerializedName(value = "description", alternate = {"bio"})
    private String description;

    @SerializedName("specialty")
    private String specialty;

    @SerializedName("location")
    private String location;

    @SerializedName("latitude")
    private Double latitude;

    @SerializedName("longitude")
    private Double longitude;

    @SerializedName("distance_km")
    private Double distanceKm;

    @SerializedName("primary_service_id")
    private String primaryServiceId;

    @SerializedName("primary_service_title")
    private String primaryServiceTitle;

    @SerializedName("public_contact")
    private String publicContact;

    @SerializedName("years_of_experience")
    private int yearsOfExperience;

    @SerializedName("verification_status")
    private String verificationStatus;

    @SerializedName(value = "rating", alternate = {"average_rating"})
    private double rating;

    @SerializedName("completed_jobs")
    private int completedJobs;

    @SerializedName(value = "review_count", alternate = {"total_reviews"})
    private int reviewCount;

    @SerializedName(value = "is_verified", alternate = {"verified"})
    private boolean verified;

    @SerializedName("is_accepting_bookings")
    private boolean acceptingBookings = true;

    @SerializedName("rejection_reason")
    private String rejectionReason;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("verified_at")
    private String verifiedAt;

    @SerializedName("verified_by_name")
    private String verifiedByName;

    @SerializedName("categories")
    private java.util.List<String> categories;

    @SerializedName("verification_documents")
    private java.util.List<VerificationDocument> verificationDocuments;

    public Provider() {
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getUserId() {
        return userId != null ? userId : "";
    }

    public String getFullName() {
        if (fullName != null && !fullName.trim().isEmpty()) {
            return fullName;
        }
        return name != null ? name : "";
    }

    public String getBusinessName() {
        if (businessName != null && !businessName.trim().isEmpty()) {
            return businessName;
        }
        if (name != null && !name.trim().isEmpty()) {
            return name;
        }
        return fullName != null ? fullName : "";
    }

    public String getName() {
        String business = getBusinessName();
        return !business.isEmpty() ? business : getFullName();
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getAvatarPublicId() {
        return avatarPublicId != null ? avatarPublicId : "";
    }

    public String getEmail() {
        return email != null ? email : "";
    }

    public String getPhone() {
        return phone != null ? phone : "";
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public String getSpecialty() {
        return specialty != null ? specialty : "";
    }

    public String getLocation() {
        return location != null ? location : "";
    }

    public String getPublicContact() {
        return publicContact != null ? publicContact : "";
    }

    public int getYearsOfExperience() {
        return Math.max(0, yearsOfExperience);
    }

    public String getVerificationStatus() {
        if (verificationStatus != null && !verificationStatus.trim().isEmpty()) {
            return verificationStatus.trim().toLowerCase(Locale.ROOT);
        }
        return verified ? "verified" : "pending";
    }

    public double getRating() {
        return rating;
    }

    public int getCompletedJobs() {
        return completedJobs;
    }

    public int getReviewCount() {
        return reviewCount;
    }

    public boolean isVerified() {
        return verified || "verified".equalsIgnoreCase(verificationStatus);
    }

    public boolean isAcceptingBookings() {
        return acceptingBookings;
    }

    public String getRejectionReason() {
        return rejectionReason != null ? rejectionReason : "";
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }

    public String getVerifiedAt() {
        return verifiedAt != null ? verifiedAt : "";
    }

    public String getVerifiedByName() {
        return verifiedByName != null ? verifiedByName : "";
    }

    public java.util.List<String> getCategories() {
        return categories != null ? categories : java.util.Collections.emptyList();
    }

    public java.util.List<VerificationDocument> getVerificationDocuments() {
        return verificationDocuments != null ? verificationDocuments : java.util.Collections.emptyList();
    }

    public String getInitials() {
        String safeName = getName().trim();
        if (safeName.isEmpty()) {
            return "SP";
        }
        String[] parts = safeName.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    public static class VerificationDocument implements Serializable {
        @SerializedName("id")
        private String id;

        @SerializedName("title")
        private String title;

        @SerializedName("url")
        private String url;

        @SerializedName("document_type")
        private String documentType;

        @SerializedName("status")
        private String status;

        public String getId() {
            return id != null ? id : "";
        }

        public String getTitle() {
            return title != null ? title : "";
        }

        public String getUrl() {
            return url != null ? url : "";
        }

        public String getDocumentType() {
            return documentType != null ? documentType : "";
        }

        public String getStatus() {
            return status != null ? status : "";
        }
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public boolean hasCoordinates() {
        return latitude != null && longitude != null
                && latitude >= -90.0 && latitude <= 90.0
                && longitude >= -180.0 && longitude <= 180.0;
    }

    public Double getDistanceKm() {
        return distanceKm;
    }

    public String getPrimaryServiceId() {
        return primaryServiceId != null ? primaryServiceId : "";
    }

    public String getPrimaryServiceTitle() {
        return primaryServiceTitle != null ? primaryServiceTitle : "";
    }
}
