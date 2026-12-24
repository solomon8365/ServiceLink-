package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/**
 * Represents an in-app notification item returned by GET /api/notifications.
 */
public class Notification implements Serializable {

    @SerializedName("id")
    private final String id;

    @SerializedName("title")
    private final String title;

    @SerializedName("message")
    private final String message;

    @SerializedName(value = "created_at", alternate = {"timestamp"})
    private final String timestamp;

    @SerializedName("category_tag")
    private final String categoryTag;

    @SerializedName("type")
    private String type;

    @SerializedName("reference_id")
    private final String referenceId;

    @SerializedName(value = "is_read", alternate = {"read"})
    private boolean read;

    public Notification(String id, String title, String message, String timestamp, String categoryTag, boolean read) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.timestamp = timestamp;
        this.categoryTag = categoryTag;
        this.type = "general";
        this.referenceId = "";
        this.read = read;
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public String getMessage() {
        return message != null ? message : "";
    }

    public String getTimestamp() {
        return timestamp != null ? timestamp : "";
    }

    public String getCategoryTag() {
        return categoryTag != null && !categoryTag.isEmpty() ? categoryTag : "Update";
    }

    public String getType() {
        return type != null ? type : "";
    }

    public String getReferenceId() {
        return referenceId != null ? referenceId : "";
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }
}
