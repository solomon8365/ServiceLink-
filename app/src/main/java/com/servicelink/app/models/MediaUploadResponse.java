package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Response DTO for POST /api/v1/media/images (Cloudinary secure_url and public_id).
 */
public class MediaUploadResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("message")
    private String message;

    @SerializedName(value = "image_url", alternate = {"secure_url", "url"})
    private String imageUrl;

    @SerializedName("public_id")
    private String publicId;

    @SerializedName("width")
    private Integer width;

    @SerializedName("height")
    private Integer height;

    @SerializedName("format")
    private String format;

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message != null ? message : "";
    }

    public String getImageUrl() {
        return imageUrl != null ? imageUrl : "";
    }

    public String getPublicId() {
        return publicId != null ? publicId : "";
    }

    public Integer getWidth() {
        return width;
    }

    public Integer getHeight() {
        return height;
    }

    public String getFormat() {
        return format != null ? format : "";
    }
}
