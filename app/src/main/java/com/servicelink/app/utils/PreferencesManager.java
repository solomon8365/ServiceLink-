package com.servicelink.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Persists and applies user personalization preferences (theme, language, date format, currency, notifications).
 */
public class PreferencesManager {

    private static final String PREF_NAME = "servicelink_user_preferences";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_DATE_FORMAT = "date_format";
    private static final String KEY_CURRENCY_DISPLAY = "currency_display";
    private static final String KEY_NOTIF_BOOKING = "notif_booking_updates";
    private static final String KEY_NOTIF_PROVIDER = "notif_provider_responses";
    private static final String KEY_NOTIF_MESSAGES = "notif_messages";
    private static final String KEY_NOTIF_REMINDERS = "notif_reminders";
    private static final String KEY_NOTIF_PROMOTIONS = "notif_promotions";

    private final SharedPreferences prefs;

    public PreferencesManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getThemeMode() {
        return prefs.getString(KEY_THEME, "system");
    }

    public void setThemeMode(String mode) {
        String safe = ("light".equals(mode) || "dark".equals(mode)) ? mode : "system";
        prefs.edit().putString(KEY_THEME, safe).apply();
        applyThemeMode(safe);
    }

    public static void applyThemeMode(String mode) {
        if ("light".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if ("dark".equals(mode)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public String getLanguage() {
        return prefs.getString(KEY_LANGUAGE, "en");
    }

    public void setLanguage(String language) {
        String safe = "am".equals(language) ? "am" : "en";
        prefs.edit().putString(KEY_LANGUAGE, safe).apply();
        applyLanguage(safe);
    }

    public static void applyLanguage(String language) {
        String tag = "am".equals(language) ? "am" : "en";
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
    }

    public String getDateFormat() {
        return prefs.getString(KEY_DATE_FORMAT, "yyyy-MM-dd");
    }

    public void setDateFormat(String format) {
        prefs.edit().putString(KEY_DATE_FORMAT, format != null ? format : "yyyy-MM-dd").apply();
    }

    public String getCurrencyDisplay() {
        return prefs.getString(KEY_CURRENCY_DISPLAY, "ETB");
    }

    public void setCurrencyDisplay(String currency) {
        String safe = "USD".equalsIgnoreCase(currency) ? "USD" : "ETB";
        prefs.edit().putString(KEY_CURRENCY_DISPLAY, safe).apply();
    }

    public boolean isNotifBookingUpdates() {
        return prefs.getBoolean(KEY_NOTIF_BOOKING, true);
    }

    public boolean isNotifProviderResponses() {
        return prefs.getBoolean(KEY_NOTIF_PROVIDER, true);
    }

    public boolean isNotifMessages() {
        return prefs.getBoolean(KEY_NOTIF_MESSAGES, true);
    }

    public boolean isNotifReminders() {
        return prefs.getBoolean(KEY_NOTIF_REMINDERS, true);
    }

    public boolean isNotifPromotions() {
        return prefs.getBoolean(KEY_NOTIF_PROMOTIONS, false);
    }

    public void saveNotificationPrefs(
            boolean bookingUpdates,
            boolean providerResponses,
            boolean messages,
            boolean reminders,
            boolean promotions
    ) {
        prefs.edit()
                .putBoolean(KEY_NOTIF_BOOKING, bookingUpdates)
                .putBoolean(KEY_NOTIF_PROVIDER, providerResponses)
                .putBoolean(KEY_NOTIF_MESSAGES, messages)
                .putBoolean(KEY_NOTIF_REMINDERS, reminders)
                .putBoolean(KEY_NOTIF_PROMOTIONS, promotions)
                .apply();
    }
}
