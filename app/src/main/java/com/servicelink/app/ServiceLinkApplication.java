package com.servicelink.app;

import android.app.Application;

import com.servicelink.app.utils.PreferencesManager;

/**
 * Application entry point applying persisted Modern Forest theme and language settings.
 */
public class ServiceLinkApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        PreferencesManager pm = new PreferencesManager(this);
        PreferencesManager.applyThemeMode(pm.getThemeMode());
        PreferencesManager.applyLanguage(pm.getLanguage());
    }
}
