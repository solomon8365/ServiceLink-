package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/**
 * Represents a ServiceLink user account across Customer, Provider, and Admin roles.
 */
public class User implements Serializable {

    @SerializedName("id")
    private final String id;

    @SerializedName("full_name")
    private final String fullName;

    @SerializedName("username")
    private String username;

    @SerializedName("email")
    private final String email;

    @SerializedName("phone")
    private final String phone;

    @SerializedName("role")
    private final String role;

    @SerializedName("is_verified")
    private final boolean verified;

    @SerializedName("is_active")
    private boolean active = true;

    @SerializedName("avatar_url")
    private String avatarUrl;

    @SerializedName("avatar_public_id")
    private String avatarPublicId;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("total_bookings")
    private int totalBookings;

    public User(String id, String fullName, String email, String phone, String role, boolean verified) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.verified = verified;
        this.active = true;
    }

    public User(
            String id,
            String fullName,
            String email,
            String phone,
            String role,
            boolean verified,
            String avatarUrl,
            String avatarPublicId
    ) {
        this(id, fullName, email, phone, role, verified);
        this.avatarUrl = avatarUrl;
        this.avatarPublicId = avatarPublicId;
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getFullName() {
        return fullName != null ? fullName : "";
    }

    public String getUsername() {
        return username != null ? username : "";
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email != null ? email : "";
    }

    public String getPhone() {
        return phone != null ? phone : "";
    }

    public String getRole() {
        return role != null ? role : "";
    }

    public boolean isVerified() {
        return verified;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getAvatarUrl() {
        return avatarUrl != null ? avatarUrl : "";
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getAvatarPublicId() {
        return avatarPublicId != null ? avatarPublicId : "";
    }

    public void setAvatarPublicId(String avatarPublicId) {
        this.avatarPublicId = avatarPublicId;
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }

    public int getTotalBookings() {
        return Math.max(0, totalBookings);
    }

    public String getInitials() {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "SL";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }
}
