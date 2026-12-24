package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for POST /api/v1/devices/fcm-token.
 */
public class FcmTokenRequest {

    @SerializedName("fcm_token")
    private final String fcmToken;

    @SerializedName("platform")
    private final String platform;

    @SerializedName("device_name")
    private final String deviceName;

    public FcmTokenRequest(String fcmToken, String platform, String deviceName) {
        this.fcmToken = fcmToken;
        this.platform = platform;
        this.deviceName = deviceName;
    }

    public String getFcmToken() {
        return fcmToken;
    }

    public String getPlatform() {
        return platform;
    }

    public String getDeviceName() {
        return deviceName;
    }
}
