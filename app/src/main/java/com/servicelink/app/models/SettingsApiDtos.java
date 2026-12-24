package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * DTOs for User Settings, Personalization, Security, and Account Deletion APIs.
 */
public class SettingsApiDtos {

    public static class NotificationPreferences {
        @SerializedName("booking_updates")
        private boolean bookingUpdates = true;

        @SerializedName("provider_responses")
        private boolean providerResponses = true;

        @SerializedName("messages")
        private boolean messages = true;

        @SerializedName("reminders")
        private boolean reminders = true;

        @SerializedName("promotions")
        private boolean promotions = false;

        public NotificationPreferences() {
        }

        public NotificationPreferences(
                boolean bookingUpdates,
                boolean providerResponses,
                boolean messages,
                boolean reminders,
                boolean promotions
        ) {
            this.bookingUpdates = bookingUpdates;
            this.providerResponses = providerResponses;
            this.messages = messages;
            this.reminders = reminders;
            this.promotions = promotions;
        }

        public boolean isBookingUpdates() {
            return bookingUpdates;
        }

        public boolean isProviderResponses() {
            return providerResponses;
        }

        public boolean isMessages() {
            return messages;
        }

        public boolean isReminders() {
            return reminders;
        }

        public boolean isPromotions() {
            return promotions;
        }
    }

    public static class UserSettings {
        @SerializedName("notification_preferences")
        private NotificationPreferences notificationPreferences;

        @SerializedName("theme_mode")
        private String themeMode;

        @SerializedName("language")
        private String language;

        @SerializedName("date_format")
        private String dateFormat;

        @SerializedName("currency_display")
        private String currencyDisplay;

        @SerializedName("active_devices")
        private int activeDevices;

        @SerializedName("deletion_request_status")
        private String deletionRequestStatus;

        public NotificationPreferences getNotificationPreferences() {
            return notificationPreferences != null ? notificationPreferences : new NotificationPreferences();
        }

        public String getThemeMode() {
            return themeMode != null ? themeMode : "system";
        }

        public String getLanguage() {
            return language != null ? language : "en";
        }

        public String getDateFormat() {
            return dateFormat != null ? dateFormat : "yyyy-MM-dd";
        }

        public String getCurrencyDisplay() {
            return currencyDisplay != null ? currencyDisplay : "ETB";
        }

        public int getActiveDevices() {
            return activeDevices;
        }

        public String getDeletionRequestStatus() {
            return deletionRequestStatus != null ? deletionRequestStatus : "";
        }
    }

    public static class UserSettingsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("settings")
        private UserSettings settings;

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message != null ? message : "";
        }

        public UserSettings getSettings() {
            return settings;
        }
    }

    public static class UpdateSettingsRequest {
        @SerializedName("notification_preferences")
        private final NotificationPreferences notificationPreferences;

        @SerializedName("theme_mode")
        private final String themeMode;

        @SerializedName("language")
        private final String language;

        @SerializedName("date_format")
        private final String dateFormat;

        @SerializedName("currency_display")
        private final String currencyDisplay;

        public UpdateSettingsRequest(
                NotificationPreferences notificationPreferences,
                String themeMode,
                String language,
                String dateFormat,
                String currencyDisplay
        ) {
            this.notificationPreferences = notificationPreferences;
            this.themeMode = themeMode;
            this.language = language;
            this.dateFormat = dateFormat;
            this.currencyDisplay = currencyDisplay;
        }
    }

    public static class ChangeEmailRequest {
        @SerializedName("current_password")
        private final String currentPassword;

        @SerializedName("email")
        private final String email;

        public ChangeEmailRequest(String currentPassword, String email) {
            this.currentPassword = currentPassword;
            this.email = email;
        }
    }

    public static class DeletionRequestPayload {
        @SerializedName("current_password")
        private final String currentPassword;

        @SerializedName("reason")
        private final String reason;

        public DeletionRequestPayload(String currentPassword, String reason) {
            this.currentPassword = currentPassword;
            this.reason = reason;
        }
    }

    public static class DeletionRequestResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private String message;

        @SerializedName("deletion_request_status")
        private String deletionRequestStatus;

        public String getMessage() {
            return message != null ? message : "";
        }

        public String getDeletionRequestStatus() {
            return deletionRequestStatus != null ? deletionRequestStatus : "";
        }
    }
}
