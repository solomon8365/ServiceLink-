package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.models.ApiError;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.SessionManager;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 3 role normalization, JWT expiration parsing, and API JSON models.
 */
public class AuthLogicTest {

    @Test
    public void normalizeRole_mapsKnownRolesSafely() {
        assertEquals(Constants.ROLE_CUSTOMER, Constants.normalizeRole("customer"));
        assertEquals(Constants.ROLE_CUSTOMER, Constants.normalizeRole(" CUSTOMER "));
        assertEquals(Constants.ROLE_PROVIDER, Constants.normalizeRole("provider"));
        assertEquals(Constants.ROLE_PROVIDER, Constants.normalizeRole("service_provider"));
        assertEquals(Constants.ROLE_PROVIDER, Constants.normalizeRole("Service Provider"));
        assertEquals(Constants.ROLE_ADMIN, Constants.normalizeRole("admin"));
        assertEquals(Constants.ROLE_ADMIN, Constants.normalizeRole("Administrator"));
        assertEquals("", Constants.normalizeRole(null));
        assertEquals("guest", Constants.normalizeRole("guest"));
    }

    @Test
    public void isJwtExpired_detectsExpiredValidAndMalformedTokens() {
        long nowSeconds = System.currentTimeMillis() / 1000L;
        String expiredJwt = buildUnsignedJwt("{\"sub\":\"12\",\"exp\":" + (nowSeconds - 60) + "}");
        String validJwt = buildUnsignedJwt("{\"sub\":\"12\",\"exp\":" + (nowSeconds + 3600) + "}");
        String noExpJwt = buildUnsignedJwt("{\"sub\":\"12\"}");

        assertTrue(SessionManager.isJwtExpired(null));
        assertTrue(SessionManager.isJwtExpired(""));
        assertTrue(SessionManager.isJwtExpired("not-a-jwt"));
        assertTrue(SessionManager.isJwtExpired(expiredJwt));
        assertFalse(SessionManager.isJwtExpired(validJwt));
        assertFalse(SessionManager.isJwtExpired(noExpJwt));
    }

    @Test
    public void authResponseAndApiError_deserializeContractJson() {
        Gson gson = new Gson();

        String loginJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Login successful\","
                + "\"token\":\"header.payload.sig\","
                + "\"user\":{"
                + "\"id\":\"42\","
                + "\"full_name\":\"Alex Morgan\","
                + "\"email\":\"alex@example.com\","
                + "\"phone\":\"+15551234567\","
                + "\"role\":\"provider\","
                + "\"is_verified\":true"
                + "}"
                + "}";

        AuthResponse auth = gson.fromJson(loginJson, AuthResponse.class);
        assertNotNull(auth);
        assertTrue(auth.isSuccess());
        assertEquals("header.payload.sig", auth.getToken());
        User user = auth.getUser();
        assertNotNull(user);
        assertEquals("42", user.getId());
        assertEquals("Alex Morgan", user.getFullName());
        assertEquals("provider", user.getRole());
        assertTrue(user.isVerified());

        String errorJson = "{\"success\":false,\"message\":\"Validation failed\",\"errors\":[{\"field\":\"email\",\"message\":\"Email already exists\"}]}";
        ApiError error = gson.fromJson(errorJson, ApiError.class);
        assertNotNull(error);
        assertEquals("Email already exists", error.getDisplayMessage("Fallback"));
    }

    private String buildUnsignedJwt(String payloadJson) {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + ".signature";
    }
}
