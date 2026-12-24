package com.servicelink.app.services;

import android.app.PendingIntent;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.servicelink.app.R;
import com.servicelink.app.utils.NotificationHelper;
import com.servicelink.app.utils.SessionManager;

import java.util.Map;

/**
 * Handles Firebase Cloud Messaging token rotation and foreground/data push notifications.
 */
public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        NotificationHelper.registerTokenNow(getApplicationContext(), token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        NotificationHelper.ensureChannels(getApplicationContext());

        if (!NotificationHelper.canPostNotifications(getApplicationContext())) {
            return;
        }

        Map<String, String> data = remoteMessage.getData();
        String title = data.get("title");
        String body = data.get("body");
        if ((title == null || title.trim().isEmpty()) && remoteMessage.getNotification() != null) {
            title = remoteMessage.getNotification().getTitle();
        }
        if ((body == null || body.trim().isEmpty()) && remoteMessage.getNotification() != null) {
            body = remoteMessage.getNotification().getBody();
        }
        if (title == null || title.trim().isEmpty()) {
            title = getString(R.string.app_name);
        }
        if (body == null) {
            body = "";
        }

        String type = data.get("type");
        String categoryTag = data.get("category_tag");
        String referenceId = data.get("reference_id");

        SessionManager sessionManager = new SessionManager(getApplicationContext());
        Intent targetIntent = NotificationHelper.buildDeepLinkIntent(
                getApplicationContext(),
                sessionManager.getRole(),
                type,
                categoryTag,
                referenceId
        );
        targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int requestCode = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                getApplicationContext(),
                requestCode,
                targetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String channelId = NotificationHelper.resolveChannelId(type, categoryTag);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(getApplicationContext(), channelId)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        try {
            NotificationManagerCompat.from(getApplicationContext()).notify(requestCode, builder.build());
        } catch (SecurityException ignored) {
            // Permission revoked between check and notify
        }
    }
}
