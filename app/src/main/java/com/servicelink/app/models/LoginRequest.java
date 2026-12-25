package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request payload for POST /api/auth/login.
 */
public class LoginRequest {

    @SerializedName("username")
    private final String username;

    @SerializedName("password")
    private final String password;

    public LoginRequest(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }
}
