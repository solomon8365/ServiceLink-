package com.servicelink.app;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import com.servicelink.app.utils.PreferencesManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Locale;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LocalizationTest {

    @Test
    public void preferencesManager_defaultsToEnglish_andPersistsSwitches() {
        Context context = ApplicationProvider.getApplicationContext();
        PreferencesManager pm = new PreferencesManager(context);

        assertEquals("en", pm.getLanguage());

        pm.setLanguage("am");
        assertEquals("am", new PreferencesManager(context).getLanguage());

        pm.setLanguage("en");
        assertEquals("en", new PreferencesManager(context).getLanguage());
    }

    @Test
    public void amharicResources_resolveAcrossCoreModules() {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration amConfig = new Configuration(base.getResources().getConfiguration());
        amConfig.setLocale(new Locale("am"));
        Context amContext = base.createConfigurationContext(amConfig);

        assertEquals("ግባ", amContext.getString(R.string.login_button));
        assertEquals("መነሻ", amContext.getString(R.string.nav_home));
        assertEquals("ቅንብሮች", amContext.getString(R.string.settings_title));
        assertEquals("ቦታ ማስያዣዎች", amContext.getString(R.string.booking_history_title));
        assertEquals("አቅራቢን አጽድቅ", amContext.getString(R.string.approve_provider));
        assertEquals("በአቅራቢያ", amContext.getString(R.string.map_nearby_title));
    }
}
