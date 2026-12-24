package com.servicelink.app.models;

import androidx.annotation.DrawableRes;

import com.google.gson.annotations.SerializedName;
import com.servicelink.app.utils.IconMapper;

import java.io.Serializable;

/**
 * Represents a service marketplace category returned by GET /api/categories and /api/admin/categories.
 */
public class Category implements Serializable {

    @SerializedName("id")
    private final String id;

    @SerializedName("name")
    private final String name;

    @SerializedName("description")
    private String description;

    @SerializedName("icon_key")
    private final String iconKey;

    @SerializedName("image_url")
    private final String imageUrl;

    @SerializedName("image_public_id")
    private final String imagePublicId;

    @SerializedName("service_count")
    private final int serviceCount;

    @SerializedName("is_active")
    private boolean active = true;

    @SerializedName("created_at")
    private String createdAt;

    @DrawableRes
    private transient int iconResId;

    public Category(String id, String name, int serviceCount, @DrawableRes int iconResId) {
        this.id = id;
        this.name = name;
        this.description = "";
        this.iconKey = "";
        this.imageUrl = null;
        this.imagePublicId = null;
        this.serviceCount = serviceCount;
        this.active = true;
        this.iconResId = iconResId;
    }

    public String getId() {
        return id != null ? id : "";
    }

    public String getName() {
        return name != null ? name : "";
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public String getIconKey() {
        return iconKey != null ? iconKey : "";
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getImagePublicId() {
        return imagePublicId != null ? imagePublicId : "";
    }

    public int getServiceCount() {
        return Math.max(0, serviceCount);
    }

    public boolean isActive() {
        return active;
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }

    @DrawableRes
    public int getIconResId() {
        if (iconResId != 0) {
            return iconResId;
        }
        return IconMapper.resolveCategoryIcon(iconKey, name);
    }
}
