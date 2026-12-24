package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Request and response DTOs for Stage 4 GPS nearby discovery and provider location updates.
 */
public final class LocationApiDtos {

    private LocationApiDtos() {
    }

    public static class NearbyProvidersResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("providers")
        private List<Provider> providers;

        public boolean isSuccess() {
            return success;
        }

        public List<Provider> getProviders() {
            return providers != null ? providers : Collections.emptyList();
        }
    }

    public static class UpdateLocationRequest {
        @SerializedName("latitude")
        private final double latitude;

        @SerializedName("longitude")
        private final double longitude;

        @SerializedName("location")
        private final String location;

        public UpdateLocationRequest(double latitude, double longitude, String location) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.location = location != null ? location : "";
        }
    }

    public static class UpdateLocationResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("location")
        private String location;

        @SerializedName("latitude")
        private Double latitude;

        @SerializedName("longitude")
        private Double longitude;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public String getLocation() {
            return location != null ? location : "";
        }

        public Double getLatitude() {
            return latitude;
        }

        public Double getLongitude() {
            return longitude;
        }
    }
}
