package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for PUT /api/provider/profile.
 */
public class ProviderProfileUpdateRequest {

    @SerializedName("full_name")
    private final String fullName;

    @SerializedName("business_name")
    private final String businessName;

    @SerializedName("phone")
    private final String phone;

    @SerializedName("email")
    private final String email;

    @SerializedName("description")
    private final String description;

    @SerializedName("location")
    private final String location;

    @SerializedName("specialty")
    private final String specialty;

    @SerializedName("years_of_experience")
    private final int yearsOfExperience;

    @SerializedName("avatar_url")
    private final String avatarUrl;

    @SerializedName("avatar_public_id")
    private final String avatarPublicId;

    public ProviderProfileUpdateRequest(
            String fullName,
            String businessName,
            String phone,
            String email,
            String description,
            String location,
            String specialty,
            int yearsOfExperience,
            String avatarUrl
    ) {
        this(fullName, businessName, phone, email, description, location, specialty, yearsOfExperience, avatarUrl, null);
    }

    public ProviderProfileUpdateRequest(
            String fullName,
            String businessName,
            String phone,
            String email,
            String description,
            String location,
            String specialty,
            int yearsOfExperience,
            String avatarUrl,
            String avatarPublicId
    ) {
        this.fullName = fullName;
        this.businessName = businessName;
        this.phone = phone;
        this.email = email;
        this.description = description;
        this.location = location;
        this.specialty = specialty;
        this.yearsOfExperience = yearsOfExperience;
        this.avatarUrl = avatarUrl;
        this.avatarPublicId = avatarPublicId;
    }
}
