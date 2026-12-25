package com.servicelink.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.servicelink.app.models.User;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Manages authenticated JWT sessions using KeyStore-encrypted token storage.
 * Never logs JWT tokens or user passwords.
 */
public class SessionManager {

    private static final String PREF_NAME = "servicelink_auth_session";
    private static final String KEY_ENCRYPTED_TOKEN = "encrypted_jwt_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_PHONE = "phone";
    private static final String KEY_ROLE = "role";
    private static final String KEY_VERIFIED = "is_verified";
    private static final String KEY_AVATAR_URL = "avatar_url";
    private static final String KEY_AVATAR_PUBLIC_ID = "avatar_public_id";
    private static final String KEY_FCM_TOKEN = "fcm_token";
    private static final String KEY_REMEMBER_ME = "remember_me";
    private static final String KEY_SAVED_USERNAME = "saved_username";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean saveAuthSession(String token, User user) {
        if (token == null || token.trim().isEmpty() || user == null) {
            return false;
        }
        String encryptedToken = CryptoUtils.encrypt(token.trim());
        if (encryptedToken == null) {
            return false;
        }
        String normalizedRole = Constants.normalizeRole(user.getRole());
        if (normalizedRole.isEmpty()) {
            return false;
        }

        prefs.edit()
                .putString(KEY_ENCRYPTED_TOKEN, encryptedToken)
                .putString(KEY_USER_ID, user.getId())
                .putString(KEY_FULL_NAME, user.getFullName())
                .putString(KEY_USERNAME, user.getUsername())
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_PHONE, user.getPhone())
                .putString(KEY_ROLE, normalizedRole)
                .putBoolean(KEY_VERIFIED, user.isVerified())
                .putString(KEY_AVATAR_URL, user.getAvatarUrl())
                .putString(KEY_AVATAR_PUBLIC_ID, user.getAvatarPublicId())
                .apply();
        return true;
    }

    public void updateUserProfile(User user) {
        if (user == null) {
            return;
        }
        String normalizedRole = Constants.normalizeRole(user.getRole());
        prefs.edit()
                .putString(KEY_USER_ID, user.getId())
                .putString(KEY_FULL_NAME, user.getFullName())
                .putString(KEY_USERNAME, user.getUsername())
                .putString(KEY_EMAIL, user.getEmail())
                .putString(KEY_PHONE, user.getPhone())
                .putString(KEY_ROLE, normalizedRole)
                .putBoolean(KEY_VERIFIED, user.isVerified())
                .putString(KEY_AVATAR_URL, user.getAvatarUrl())
                .putString(KEY_AVATAR_PUBLIC_ID, user.getAvatarPublicId())
                .apply();
    }

    public String getToken() {
        String encrypted = prefs.getString(KEY_ENCRYPTED_TOKEN, null);
        return CryptoUtils.decrypt(encrypted);
    }

    public boolean isTokenExpired() {
        String token = getToken();
        return isJwtExpired(token);
    }

    public static boolean isJwtExpired(String token) {
        if (token == null || token.trim().isEmpty()) {
            return true;
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length < 2) {
            return true;
        }
        try {
            byte[] decodedBytes = Base64.getUrlDecoder().decode(parts[1]);
            String payloadJson = new String(decodedBytes, StandardCharsets.UTF_8);
            JsonElement element = JsonParser.parseString(payloadJson);
            if (!element.isJsonObject()) {
                return true;
            }
            JsonObject payload = element.getAsJsonObject();
            if (!payload.has("exp") || payload.get("exp").isJsonNull()) {
                return false;
            }
            long expSeconds = payload.get("exp").getAsLong();
            return (expSeconds * 1000L) <= System.currentTimeMillis();
        } catch (Exception e) {
            return true;
        }
    }

    public boolean isLoggedIn() {
        String token = getToken();
        String role = getRole();
        return token != null && !token.isEmpty() && !isJwtExpired(token) && !role.isEmpty();
    }

    public String getRole() {
        return Constants.normalizeRole(prefs.getString(KEY_ROLE, ""));
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, "");
    }

    public User getCurrentUser() {
        if (!isLoggedIn()) {
            return null;
        }
        User user = new User(
                prefs.getString(KEY_USER_ID, ""),
                prefs.getString(KEY_FULL_NAME, ""),
                prefs.getString(KEY_EMAIL, ""),
                prefs.getString(KEY_PHONE, ""),
                getRole(),
                prefs.getBoolean(KEY_VERIFIED, false),
                prefs.getString(KEY_AVATAR_URL, ""),
                prefs.getString(KEY_AVATAR_PUBLIC_ID, "")
        );
        user.setUsername(prefs.getString(KEY_USERNAME, ""));
        return user;
    }

    public void saveFcmToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        prefs.edit().putString(KEY_FCM_TOKEN, token.trim()).apply();
    }

    public String getSavedFcmToken() {
        return prefs.getString(KEY_FCM_TOKEN, "");
    }

    public void setRememberedUsername(boolean remember, String username) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(KEY_REMEMBER_ME, remember);
        if (remember && username != null) {
            editor.putString(KEY_SAVED_USERNAME, ValidationUtils.normalizeUsername(username));
        } else {
            editor.remove(KEY_SAVED_USERNAME);
        }
        editor.apply();
    }

    public boolean isRememberMeEnabled() {
        return prefs.getBoolean(KEY_REMEMBER_ME, false);
    }

    public String getSavedUsername() {
        return prefs.getString(KEY_SAVED_USERNAME, "");
    }

    public void clearSession() {
        boolean remember = isRememberMeEnabled();
        String savedUsername = getSavedUsername();
        String savedFcmToken = getSavedFcmToken();
        prefs.edit().clear().apply();
        if (remember) {
            setRememberedUsername(true, savedUsername);
        }
        if (!savedFcmToken.isEmpty()) {
            saveFcmToken(savedFcmToken);
        }
    }
}
