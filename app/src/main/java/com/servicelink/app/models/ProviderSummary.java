package com.servicelink.app.models;

import java.io.Serializable;

/**
 * Represents a recommended provider card on the customer dashboard.
 */
public class ProviderSummary implements Serializable {
    private final String id;
    private final String name;
    private final String specialty;
    private final String location;
    private final double rating;
    private final int completedJobs;
    private final boolean verified;

    public ProviderSummary(
            String id,
            String name,
            String specialty,
            String location,
            double rating,
            int completedJobs,
            boolean verified
    ) {
        this.id = id;
        this.name = name;
        this.specialty = specialty;
        this.location = location;
        this.rating = rating;
        this.completedJobs = completedJobs;
        this.verified = verified;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSpecialty() {
        return specialty;
    }

    public String getLocation() {
        return location;
    }

    public double getRating() {
        return rating;
    }

    public int getCompletedJobs() {
        return completedJobs;
    }

    public boolean isVerified() {
        return verified;
    }

    public String getInitials() {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}
