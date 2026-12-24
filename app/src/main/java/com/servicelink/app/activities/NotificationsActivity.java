package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.NotificationAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Notification;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.NotificationRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.NotificationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Displays authenticated user notifications from GET /api/v1/notifications with read/delete sync.
 */
public class NotificationsActivity extends AppCompatActivity {

    private NotificationRepository notificationRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private LinearLayout emptyState;
    private TextView tvMarkAllRead;
    private TextView tvUnreadCountHeader;
    private BottomNavigationView bottomNav;
    private NotificationAdapter adapter;

    private String currentRole = "";
    private Call<CustomerApiResponses.NotificationsResponse> listCall;
    private Call<CustomerApiResponses.BasicApiResponse> markReadCall;
    private Call<CustomerApiResponses.BasicApiResponse> markAllCall;
    private Call<CustomerApiResponses.BasicApiResponse> deleteCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(
                this,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER,
                Constants.ROLE_ADMIN
        );
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_notifications);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        currentRole = Constants.normalizeRole(currentUser.getRole());
        notificationRepository = new NotificationRepository(this);

        swipeRefreshLayout = findViewById(R.id.swipeNotifications);
        progressBar = findViewById(R.id.progressNotifications);
        cardError = findViewById(R.id.cardNotificationsError);
        tvError = findViewById(R.id.tvNotificationsError);
        MaterialButton btnRetry = findViewById(R.id.btnNotificationsRetry);
        RecyclerView rvNotifications = findViewById(R.id.rvNotifications);
        emptyState = findViewById(R.id.emptyStateContainer);
        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvMarkAllRead = findViewById(R.id.tvMarkAllRead);
        tvUnreadCountHeader = findViewById(R.id.tvNotificationsUnreadCount);

        tvEmptyTitle.setText(R.string.empty_notifications_title);
        tvEmptyMessage.setText(R.string.empty_notifications_message);
        emptyState.setVisibility(View.GONE);

        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationAdapter(Collections.emptyList(), new NotificationAdapter.OnNotificationClickListener() {
            @Override
            public void onNotificationClick(Notification notification, int position) {
                onNotificationClicked(notification, position);
            }

            @Override
            public void onNotificationDelete(Notification notification, int position) {
                onNotificationDeleteClicked(notification, position);
            }
        });
        rvNotifications.setAdapter(adapter);

        swipeRefreshLayout.setOnRefreshListener(this::loadNotifications);
        btnRetry.setOnClickListener(v -> loadNotifications());
        tvMarkAllRead.setOnClickListener(v -> markAllNotificationsRead());

        bottomNav = findViewById(R.id.bottomNavNotifications);
        int selectedMenu = resolveNotificationMenuId();
        NavigationHelper.setupBottomNavigation(this, bottomNav, currentRole, selectedMenu);
    }

    @Override
    protected void onResume() {
        super.onResume();
        User currentUser = NavigationHelper.requireAuthenticatedRole(
                this,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER,
                Constants.ROLE_ADMIN
        );
        if (currentUser != null) {
            currentRole = Constants.normalizeRole(currentUser.getRole());
            loadNotifications();
        }
    }

    private int resolveNotificationMenuId() {
        if (Constants.ROLE_PROVIDER.equals(currentRole)) {
            return R.id.nav_provider_notifications;
        }
        if (Constants.ROLE_ADMIN.equals(currentRole)) {
            return R.id.nav_admin_dashboard;
        }
        return R.id.nav_customer_notifications;
    }

    private void syncBadge(int unreadCount) {
        if (Constants.ROLE_CUSTOMER.equals(currentRole)) {
            NotificationHelper.applyBottomNavBadge(bottomNav, R.id.nav_customer_notifications, unreadCount);
        } else if (Constants.ROLE_PROVIDER.equals(currentRole)) {
            NotificationHelper.applyBottomNavBadge(bottomNav, R.id.nav_provider_notifications, unreadCount);
        }
        tvMarkAllRead.setEnabled(adapter.getItemCount() > 0 && unreadCount > 0);
        if (tvUnreadCountHeader != null) {
            if (unreadCount > 0) {
                tvUnreadCountHeader.setVisibility(View.VISIBLE);
                tvUnreadCountHeader.setText(getString(R.string.notifications_unread_count, unreadCount));
            } else {
                tvUnreadCountHeader.setVisibility(View.GONE);
            }
        }
    }

    private void loadNotifications() {
        if (listCall != null) {
            listCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        listCall = notificationRepository.getNotifications(new NotificationRepository.NotificationsCallback() {
            @Override
            public void onSuccess(List<Notification> notifications, int unreadCount) {
                listCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                adapter.updateItems(notifications);
                boolean empty = notifications == null || notifications.isEmpty();
                emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
                syncBadge(unreadCount);
            }

            @Override
            public void onError(String message, int statusCode) {
                listCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
                if (adapter.getItemCount() == 0) {
                    emptyState.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void onNotificationClicked(Notification notification, int position) {
        if (notification == null) {
            return;
        }
        if (!notification.isRead() && !notification.getId().isEmpty()) {
            if (markReadCall != null) {
                markReadCall.cancel();
            }
            markReadCall = notificationRepository.markAsRead(
                    notification.getId(),
                    new NotificationRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            markReadCall = null;
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            notification.setRead(true);
                            adapter.notifyItemChanged(position);
                            syncBadge(adapter.countUnread());
                            openNotificationTargetIfApplicable(notification);
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            markReadCall = null;
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            Toast.makeText(NotificationsActivity.this, message, Toast.LENGTH_SHORT).show();
                            openNotificationTargetIfApplicable(notification);
                        }
                    }
            );
        } else {
            openNotificationTargetIfApplicable(notification);
        }
    }

    private void onNotificationDeleteClicked(Notification notification, int position) {
        if (notification == null || notification.getId().isEmpty() || deleteCall != null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notification_delete_title)
                .setMessage(getString(R.string.notification_delete_message, notification.getTitle()))
                .setNegativeButton(R.string.action_dismiss, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> performNotificationDelete(notification, position))
                .show();
    }

    private void performNotificationDelete(Notification notification, int position) {
        if (notification == null || notification.getId().isEmpty() || deleteCall != null) {
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        deleteCall = notificationRepository.deleteNotification(
                notification.getId(),
                new NotificationRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String message) {
                        deleteCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        adapter.removeAt(position);
                        boolean empty = adapter.getItemCount() == 0;
                        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
                        syncBadge(adapter.countUnread());
                        Toast.makeText(NotificationsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        deleteCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void openNotificationTargetIfApplicable(Notification notification) {
        if (notification.getReferenceId().isEmpty()) {
            return;
        }
        Intent intent = NotificationHelper.buildDeepLinkIntent(
                this,
                currentRole,
                notification.getType(),
                notification.getCategoryTag(),
                notification.getReferenceId()
        );
        if (!NotificationsActivity.class.getName().equals(
                intent.getComponent() != null ? intent.getComponent().getClassName() : ""
        )) {
            startActivity(intent);
        }
    }

    private void markAllNotificationsRead() {
        if (markAllCall != null || adapter.getItemCount() == 0) {
            return;
        }
        tvMarkAllRead.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        markAllCall = notificationRepository.markAllRead(new NotificationRepository.ActionCallback() {
            @Override
            public void onSuccess(String message) {
                markAllCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                adapter.markAllRead();
                syncBadge(0);
                Toast.makeText(NotificationsActivity.this, message, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message, int statusCode) {
                markAllCall = null;
                progressBar.setVisibility(View.GONE);
                tvMarkAllRead.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) {
            listCall.cancel();
        }
        if (markReadCall != null) {
            markReadCall.cancel();
        }
        if (markAllCall != null) {
            markAllCall.cancel();
        }
        if (deleteCall != null) {
            deleteCall.cancel();
        }
        super.onDestroy();
    }
}
