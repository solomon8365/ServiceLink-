package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request payload for POST /api/auth/register.
 */
public class RegisterRequest {

    @SerializedName("full_name")
    private final String fullName;

    @SerializedName("username")
    private final String username;

    @SerializedName("email")
    private final String email;

    @SerializedName("phone")
    private final String phone;

    @SerializedName("password")
    private final String password;

    @SerializedName("confirm_password")
    private final String confirmPassword;

    @SerializedName("role")
    private final String role;

    public RegisterRequest(
            String fullName,
            String username,
            String email,
            String phone,
            String password,
            String confirmPassword,
            String role
    ) {
        this.fullName = fullName;
        this.username = username;
        this.email = email;
        this.phone = phone;
        this.password = password;
        this.confirmPassword = confirmPassword;
        this.role = role;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getRole() {
        return role;
    }
}
