package com.servicelink.app;

import android.content.Intent;
import android.net.Uri;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.servicelink.app.activities.ProviderMapActivity;
import com.servicelink.app.models.LocationApiDtos;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.User;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.LocationUtils;
import com.servicelink.app.utils.SessionManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(sdk = {35}, shadows = {ShadowCryptoUtils.class})
public class Stage4LocationTest {

    private final Gson gson = new Gson();

    @Test
    public void coordinateValidation_enforcesGeographicBounds() {
        assertTrue(LocationUtils.isValidCoordinate(9.03, 38.74));
        assertTrue(LocationUtils.isValidCoordinate(-90.0, 180.0));
        assertFalse(LocationUtils.isValidCoordinate(90.1, 38.74));
        assertFalse(LocationUtils.isValidCoordinate(-90.1, 38.74));
        assertFalse(LocationUtils.isValidCoordinate(9.03, 180.1));
        assertFalse(LocationUtils.isValidCoordinate(9.03, -180.1));
        assertFalse(LocationUtils.isValidCoordinate(Double.NaN, 38.74));
    }

    @Test
    public void haversineKm_andDirectionsUri_computeAccurateValues() {
        assertEquals(0.0, LocationUtils.haversineKm(9.03, 38.74, 9.03, 38.74), 0.001);
        double dist = LocationUtils.haversineKm(9.03, 38.74, 9.04, 38.75);
        assertTrue(dist > 1.0 && dist < 2.0);

        Uri directionsUri = LocationUtils.buildGoogleMapsDirectionsUri(9.03, 38.74);
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=9.030000,38.740000", directionsUri.toString());
    }

    @Test
    public void nearbyProvidersResponse_parsesCoordinatesAndDistance() {
        String json = "{\n"
                + "  \"success\": true,\n"
                + "  \"providers\": [\n"
                + "    {\n"
                + "      \"id\": \"prov-1\",\n"
                + "      \"name\": \"Samuel K. Plumbing\",\n"
                + "      \"specialty\": \"Plumbing\",\n"
                + "      \"location\": \"Bole\",\n"
                + "      \"latitude\": 9.035,\n"
                + "      \"longitude\": 38.745,\n"
                + "      \"distance_km\": 1.25,\n"
                + "      \"is_verified\": true,\n"
                + "      \"primary_service_id\": \"svc-1\",\n"
                + "      \"primary_service_title\": \"Pipe Repair\"\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        LocationApiDtos.NearbyProvidersResponse response =
                gson.fromJson(json, LocationApiDtos.NearbyProvidersResponse.class);
        assertNotNull(response);
        assertTrue(response.isSuccess());
        assertEquals(1, response.getProviders().size());

        Provider p = response.getProviders().get(0);
        assertTrue(p.hasCoordinates());
        assertEquals(9.035, p.getLatitude(), 0.0001);
        assertEquals(38.745, p.getLongitude(), 0.0001);
        assertEquals(1.25, p.getDistanceKm(), 0.01);
        assertEquals("svc-1", p.getPrimaryServiceId());
    }

    @Test
    public void hasLocationPermission_returnsFalseWithoutGrant() {
        assertFalse(LocationUtils.hasLocationPermission(ApplicationProvider.getApplicationContext()));
    }

    private String makeTestJwt(String userId) {
        long exp = (System.currentTimeMillis() / 1000L) + 3600L;
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"" + userId + "\",\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".sig";
    }

    @Test
    public void providerMapActivity_pickerModeShowsPickerAndDisablesSaveInitially() {
        SessionManager sessionManager = new SessionManager(ApplicationProvider.getApplicationContext());
        User provider = new User("prov-1", "Test Provider", "p@example.com", "0911111111", Constants.ROLE_PROVIDER, true);
        assertTrue(sessionManager.saveAuthSession(makeTestJwt("prov-1"), provider));

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), ProviderMapActivity.class);
        intent.putExtra(Constants.EXTRA_MAP_MODE, Constants.MAP_MODE_PROVIDER_PICKER);
        ProviderMapActivity activity = Robolectric.buildActivity(ProviderMapActivity.class, intent).create().get();

        assertEquals(View.VISIBLE, activity.findViewById(R.id.cardMapPicker).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.layoutMapCustomerControls).getVisibility());
        assertFalse(activity.findViewById(R.id.btnMapSaveLocation).isEnabled());
        sessionManager.clearSession();
    }

    @Test
    public void providerMapActivity_customerModeTogglesMapAndListViews() {
        SessionManager sessionManager = new SessionManager(ApplicationProvider.getApplicationContext());
        User customer = new User("cust-1", "Test Customer", "c@example.com", "0922222222", Constants.ROLE_CUSTOMER, true);
        assertTrue(sessionManager.saveAuthSession(makeTestJwt("cust-1"), customer));

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), ProviderMapActivity.class);
        intent.putExtra(Constants.EXTRA_MAP_MODE, Constants.MAP_MODE_CUSTOMER_NEARBY);
        ProviderMapActivity activity = Robolectric.buildActivity(ProviderMapActivity.class, intent).create().get();

        MaterialButton btnToggle = activity.findViewById(R.id.btnMapViewToggle);
        View rvList = activity.findViewById(R.id.rvMapProvidersList);
        assertEquals(View.VISIBLE, btnToggle.getVisibility());
        assertEquals(View.GONE, rvList.getVisibility());

        btnToggle.performClick();
        assertEquals(View.VISIBLE, rvList.getVisibility());
        sessionManager.clearSession();
    }
}
