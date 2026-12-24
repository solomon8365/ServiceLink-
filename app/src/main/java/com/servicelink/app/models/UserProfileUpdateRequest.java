package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request payload for PUT /api/v1/users/me/profile and PUT /api/v1/users/me/avatar.
 */
public class UserProfileUpdateRequest {

    @SerializedName("full_name")
    private final String fullName;

    @SerializedName("phone")
    private final String phone;

    @SerializedName("avatar_url")
    private final String avatarUrl;

    @SerializedName("avatar_public_id")
    private final String avatarPublicId;

    public UserProfileUpdateRequest(String fullName, String phone, String avatarUrl, String avatarPublicId) {
        this.fullName = fullName;
        this.phone = phone;
        this.avatarUrl = avatarUrl;
        this.avatarPublicId = avatarPublicId;
    }

    public static UserProfileUpdateRequest forAvatar(String avatarUrl, String avatarPublicId) {
        return new UserProfileUpdateRequest(null, null, avatarUrl, avatarPublicId);
    }
}
