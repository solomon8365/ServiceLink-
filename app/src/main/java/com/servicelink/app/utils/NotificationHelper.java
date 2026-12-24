package com.servicelink.app.utils;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.servicelink.app.R;
import com.servicelink.app.activities.BookingDetailsActivity;
import com.servicelink.app.activities.ComplaintDetailsActivity;
import com.servicelink.app.activities.LoginActivity;
import com.servicelink.app.activities.NotificationsActivity;
import com.servicelink.app.activities.ProviderBookingDetailsActivity;
import com.servicelink.app.activities.ProviderVerificationActivity;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.FcmTokenRequest;
import com.servicelink.app.network.ApiClient;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Manages FCM notification channels, Android 13+ permission checks, token sync,
 * unread badge indicators, and role-safe deep-link routing.
 */
public final class NotificationHelper {

    public static final String CHANNEL_BOOKINGS = "servicelink_bookings";
    public static final String CHANNEL_ACCOUNT = "servicelink_account";
    public static final String CHANNEL_GENERAL = "servicelink_general";
    public static final int REQUEST_CODE_POST_NOTIFICATIONS = 7101;

    private NotificationHelper() {
    }

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }

        NotificationChannel bookingsChannel = new NotificationChannel(
                CHANNEL_BOOKINGS,
                context.getString(R.string.notification_channel_bookings),
                NotificationManager.IMPORTANCE_HIGH
        );
        bookingsChannel.setDescription(context.getString(R.string.notification_channel_bookings_desc));
        manager.createNotificationChannel(bookingsChannel);

        NotificationChannel accountChannel = new NotificationChannel(
                CHANNEL_ACCOUNT,
                context.getString(R.string.notification_channel_account),
                NotificationManager.IMPORTANCE_HIGH
        );
        accountChannel.setDescription(context.getString(R.string.notification_channel_account_desc));
        manager.createNotificationChannel(accountChannel);

        NotificationChannel generalChannel = new NotificationChannel(
                CHANNEL_GENERAL,
                context.getString(R.string.notification_channel_general),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        generalChannel.setDescription(context.getString(R.string.notification_channel_general_desc));
        manager.createNotificationChannel(generalChannel);
    }

    public static String resolveChannelId(String type, String categoryTag) {
        String combined = ((type != null ? type : "") + " " + (categoryTag != null ? categoryTag : ""))
                .toLowerCase(Locale.ROOT);
        if (combined.contains("booking") || combined.contains("review")) {
            return CHANNEL_BOOKINGS;
        }
        if (combined.contains("account") || combined.contains("verif") || combined.contains("complaint")) {
            return CHANNEL_ACCOUNT;
        }
        return CHANNEL_GENERAL;
    }

    public static boolean canPostNotifications(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestNotificationPermissionIfNeeded(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (!canPostNotifications(activity)) {
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_CODE_POST_NOTIFICATIONS
            );
        }
    }

    public static void syncFcmTokenWithBackend(Context context) {
        if (context == null) {
            return;
        }
        Context appContext = context.getApplicationContext();
        SessionManager sessionManager = new SessionManager(appContext);
        if (!sessionManager.isLoggedIn()) {
            return;
        }

        try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return;
            }
            FirebaseMessaging.getInstance().getToken()
                    .addOnSuccessListener(token -> registerTokenNow(appContext, token));
        } catch (IllegalStateException ignored) {
            // FirebaseApp not configured (missing google-services.json during local pre-Firebase testing)
        }
    }

    public static void registerTokenNow(Context context, String token) {
        if (context == null || token == null || token.trim().isEmpty()) {
            return;
        }
        Context appContext = context.getApplicationContext();
        SessionManager sessionManager = new SessionManager(appContext);
        String cleanToken = token.trim();
        sessionManager.saveFcmToken(cleanToken);

        if (!sessionManager.isLoggedIn()) {
            return;
        }

        String deviceName = (Build.MANUFACTURER + " " + Build.MODEL).trim();
        FcmTokenRequest request = new FcmTokenRequest(cleanToken, "android", deviceName);
        ApiClient.getInstance(appContext).getApiService().registerFcmToken(request)
                .enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                            @NonNull Response<CustomerApiResponses.BasicApiResponse> response
                    ) {
                        // Registration is best-effort and non-blocking
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                            @NonNull Throwable t
                    ) {
                        // Best-effort sync
                    }
                });
    }

    public static void unregisterFcmToken(Context context, Runnable onDone) {
        if (context == null) {
            if (onDone != null) {
                onDone.run();
            }
            return;
        }
        Context appContext = context.getApplicationContext();
        SessionManager sessionManager = new SessionManager(appContext);
        String savedToken = sessionManager.getSavedFcmToken();
        if (!sessionManager.isLoggedIn() || savedToken.isEmpty()) {
            if (onDone != null) {
                onDone.run();
            }
            return;
        }

        ApiClient.getInstance(appContext).getApiService().unregisterFcmToken(savedToken)
                .enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                            @NonNull Response<CustomerApiResponses.BasicApiResponse> response
                    ) {
                        if (onDone != null) {
                            onDone.run();
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                            @NonNull Throwable t
                    ) {
                        if (onDone != null) {
                            onDone.run();
                        }
                    }
                });
    }

    public static Intent buildDeepLinkIntent(
            Context context,
            String role,
            String type,
            String categoryTag,
            String referenceId
    ) {
        SessionManager sessionManager = new SessionManager(context);
        if (!sessionManager.isLoggedIn()) {
            return new Intent(context, LoginActivity.class);
        }

        String safeRole = Constants.normalizeRole(
                role != null && !role.isEmpty() ? role : sessionManager.getRole()
        );
        String combined = ((type != null ? type : "") + " " + (categoryTag != null ? categoryTag : ""))
                .toLowerCase(Locale.ROOT);
        String ref = referenceId != null ? referenceId.trim() : "";

        if (!ref.isEmpty()) {
            if (Constants.ROLE_ADMIN.equals(safeRole)) {
                if (combined.contains("complaint")) {
                    Intent intent = new Intent(context, ComplaintDetailsActivity.class);
                    intent.putExtra(Constants.EXTRA_COMPLAINT_ID, ref);
                    return intent;
                }
                if (combined.contains("provider") || combined.contains("verif")) {
                    Intent intent = new Intent(context, ProviderVerificationActivity.class);
                    intent.putExtra(Constants.EXTRA_PROVIDER_ID, ref);
                    return intent;
                }
                if (combined.contains("booking")) {
                    Intent intent = new Intent(context, BookingDetailsActivity.class);
                    intent.putExtra(Constants.EXTRA_BOOKING_ID, ref);
                    intent.putExtra(Constants.EXTRA_READ_ONLY, true);
                    return intent;
                }
            } else if (Constants.ROLE_PROVIDER.equals(safeRole)) {
                if (combined.contains("booking") || combined.contains("review")) {
                    Intent intent = new Intent(context, ProviderBookingDetailsActivity.class);
                    intent.putExtra(Constants.EXTRA_BOOKING_ID, ref);
                    return intent;
                }
            } else if (Constants.ROLE_CUSTOMER.equals(safeRole)) {
                if (combined.contains("booking")) {
                    Intent intent = new Intent(context, BookingDetailsActivity.class);
                    intent.putExtra(Constants.EXTRA_BOOKING_ID, ref);
                    return intent;
                }
            }
        }

        return new Intent(context, NotificationsActivity.class);
    }

    public static void applyBottomNavBadge(BottomNavigationView bottomNav, int menuItemId, int unreadCount) {
        if (bottomNav == null) {
            return;
        }
        if (unreadCount > 0) {
            BadgeDrawable badge = bottomNav.getOrCreateBadge(menuItemId);
            badge.setVisible(true);
            badge.setNumber(Math.min(unreadCount, 99));
        } else {
            bottomNav.removeBadge(menuItemId);
        }
    }

    public static void applyToolbarBadge(TextView badgeView, int unreadCount) {
        if (badgeView == null) {
            return;
        }
        if (unreadCount > 0) {
            badgeView.setVisibility(View.VISIBLE);
            badgeView.setText(unreadCount > 99 ? "99+" : String.valueOf(unreadCount));
        } else {
            badgeView.setVisibility(View.GONE);
        }
    }
}
