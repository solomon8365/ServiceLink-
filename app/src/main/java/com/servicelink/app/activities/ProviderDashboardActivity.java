package com.servicelink.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ProviderBookingAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.repositories.NotificationRepository;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.NotificationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Service Provider dashboard backed by GET /api/provider/dashboard with KPI stats,
 * verification status, quick actions, and live recent booking requests.
 */
public class ProviderDashboardActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private BookingRepository bookingRepository;
    private NotificationRepository notificationRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvWelcome;
    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvBusinessName;
    private ImageView ivVerifiedIcon;
    private TextView tvMeta;
    private TextView tvVerificationStatus;
    private TextView tvTotalServices;
    private TextView tvPending;
    private TextView tvAccepted;
    private TextView tvCompleted;
    private TextView tvTotalReviews;
    private TextView tvAverageRating;
    private TextView tvNoRecentRequests;
    private TextView tvNotificationBadge;
    private BottomNavigationView bottomNav;

    private ProviderBookingAdapter requestsAdapter;
    private Call<ProviderApiResponses.DashboardResponse> dashboardCall;
    private Call<CustomerApiResponses.BookingDetailResponse> actionCall;
    private Call<CustomerApiResponses.UnreadCountResponse> unreadCountCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_provider_dashboard);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);
        bookingRepository = new BookingRepository(this);
        notificationRepository = new NotificationRepository(this);

        NotificationHelper.ensureChannels(this);
        NotificationHelper.requestNotificationPermissionIfNeeded(this);
        NotificationHelper.syncFcmTokenWithBackend(this);

        swipeRefreshLayout = findViewById(R.id.swipeProviderDashboard);
        progressBar = findViewById(R.id.progressProviderDashboard);
        cardError = findViewById(R.id.cardProviderDashboardError);
        tvError = findViewById(R.id.tvProviderDashboardError);
        MaterialButton btnRetry = findViewById(R.id.btnProviderDashboardRetry);

        tvWelcome = findViewById(R.id.tvProviderWelcome);
        tvInitials = findViewById(R.id.tvProviderInitials);
        ivAvatar = findViewById(R.id.ivProviderAvatar);
        tvBusinessName = findViewById(R.id.tvProviderBusinessName);
        ivVerifiedIcon = findViewById(R.id.ivProviderVerifiedIcon);
        tvMeta = findViewById(R.id.tvProviderMeta);
        tvVerificationStatus = findViewById(R.id.tvProviderVerificationStatus);
        tvTotalServices = findViewById(R.id.tvKpiTotalServices);
        tvPending = findViewById(R.id.tvKpiPendingBookings);
        tvAccepted = findViewById(R.id.tvKpiAcceptedBookings);
        tvCompleted = findViewById(R.id.tvKpiCompletedBookings);
        tvTotalReviews = findViewById(R.id.tvKpiTotalReviews);
        tvAverageRating = findViewById(R.id.tvKpiAverageRating);
        tvNoRecentRequests = findViewById(R.id.tvNoRecentRequests);
        tvNotificationBadge = findViewById(R.id.tvProviderNotificationBadge);

        ImageButton btnNotifications = findViewById(R.id.btnProviderNotifications);
        MaterialCardView cardSummary = findViewById(R.id.cardProviderSummary);
        MaterialCardView cardReviews = findViewById(R.id.cardKpiReviews);
        MaterialCardView cardRating = findViewById(R.id.cardKpiRating);
        MaterialButton btnAddService = findViewById(R.id.btnQuickAddService);
        MaterialButton btnManageServices = findViewById(R.id.btnManageServices);
        MaterialButton btnManageAvailability = findViewById(R.id.btnManageAvailability);
        MaterialButton btnViewBookings = findViewById(R.id.btnQuickViewBookings);
        MaterialButton btnViewProfile = findViewById(R.id.btnQuickViewProfile);
        TextView tvViewAllBookings = findViewById(R.id.tvProviderViewAllBookings);

        bindUserFallback(currentUser);

        btnRetry.setOnClickListener(v -> loadDashboard());
        swipeRefreshLayout.setOnRefreshListener(this::loadDashboard);
        btnNotifications.setOnClickListener(v -> startActivity(new Intent(this, NotificationsActivity.class)));

        View.OnClickListener openProfile = v -> {
            Intent intent = new Intent(this, ProviderProfileActivity.class);
            intent.putExtra(Constants.EXTRA_PROVIDER_SELF_MODE, true);
            startActivity(intent);
        };
        cardSummary.setOnClickListener(openProfile);
        btnViewProfile.setOnClickListener(openProfile);
        tvVerificationStatus.setOnClickListener(v ->
                startActivity(new Intent(this, ProviderVerificationStatusActivity.class)));

        View.OnClickListener openReviews = v -> startActivity(new Intent(this, ProviderReviewsActivity.class));
        cardReviews.setOnClickListener(openReviews);
        cardRating.setOnClickListener(openReviews);

        btnAddService.setOnClickListener(v -> startActivity(new Intent(this, AddServiceActivity.class)));
        btnManageServices.setOnClickListener(v -> startActivity(new Intent(this, ManageServicesActivity.class)));
        btnManageAvailability.setOnClickListener(v -> startActivity(new Intent(this, ManageAvailabilityActivity.class)));
        MaterialButton btnAnalytics = findViewById(R.id.btnQuickViewAnalytics);
        if (btnAnalytics != null) {
            btnAnalytics.setOnClickListener(v -> startActivity(new Intent(this, ProviderAnalyticsActivity.class)));
        }

        View.OnClickListener openBookings = v -> startActivity(new Intent(this, ProviderBookingsActivity.class));
        btnViewBookings.setOnClickListener(openBookings);
        tvViewAllBookings.setOnClickListener(openBookings);

        RecyclerView rvRequests = findViewById(R.id.rvProviderRequests);
        rvRequests.setLayoutManager(new LinearLayoutManager(this));
        requestsAdapter = new ProviderBookingAdapter(Collections.emptyList(), new ProviderBookingAdapter.OnProviderBookingListener() {
            @Override
            public void onViewDetails(Booking booking) {
                Intent intent = new Intent(ProviderDashboardActivity.this, ProviderBookingDetailsActivity.class);
                intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                intent.putExtra(Constants.EXTRA_BOOKING, booking);
                startActivity(intent);
            }

            @Override
            public void onAcceptBooking(Booking booking) {
                confirmAcceptBooking(booking);
            }

            @Override
            public void onRejectBooking(Booking booking) {
                confirmRejectBooking(booking);
            }
        });
        rvRequests.setAdapter(requestsAdapter);

        bottomNav = findViewById(R.id.bottomNavProvider);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_PROVIDER, R.id.nav_provider_dashboard);
    }

    @Override
    protected void onResume() {
        super.onResume();
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser != null) {
            bindUserFallback(currentUser);
            loadDashboard();
            loadUnreadNotificationCount();
        }
    }

    private void loadUnreadNotificationCount() {
        if (unreadCountCall != null) {
            unreadCountCall.cancel();
        }
        unreadCountCall = notificationRepository.getUnreadCount(new NotificationRepository.UnreadCountCallback() {
            @Override
            public void onSuccess(int unreadCount) {
                unreadCountCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                NotificationHelper.applyToolbarBadge(tvNotificationBadge, unreadCount);
                NotificationHelper.applyBottomNavBadge(bottomNav, R.id.nav_provider_notifications, unreadCount);
            }

            @Override
            public void onError(String message, int statusCode) {
                unreadCountCall = null;
            }
        });
    }

    private void bindUserFallback(User user) {
        String name = user.getFullName() != null ? user.getFullName() : "";
        String firstName = name.trim().isEmpty() ? getString(R.string.role_provider) : name.trim().split("\\s+")[0];
        tvWelcome.setText(getString(R.string.provider_dashboard_greeting, firstName));
        if (tvBusinessName.getText().length() == 0) {
            tvBusinessName.setText(name);
            tvInitials.setText(user.getInitials());
            applyVerificationBadge(user.isVerified() ? Constants.VERIFICATION_VERIFIED : Constants.VERIFICATION_PENDING);
        }
    }

    private void loadDashboard() {
        if (dashboardCall != null) {
            dashboardCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        dashboardCall = providerRepository.getDashboard(new ProviderRepository.DashboardCallback() {
            @Override
            public void onSuccess(ProviderApiResponses.DashboardResponse dashboard) {
                dashboardCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindDashboard(dashboard);
            }

            @Override
            public void onError(String message, int statusCode) {
                dashboardCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindDashboard(ProviderApiResponses.DashboardResponse dashboard) {
        Provider provider = dashboard.getProvider();
        if (provider != null) {
            tvInitials.setText(provider.getInitials());
            tvBusinessName.setText(provider.getName());
            ivVerifiedIcon.setVisibility(provider.isVerified() ? View.VISIBLE : View.GONE);
            applyVerificationBadge(provider.getVerificationStatus());

            String meta = provider.getSpecialty();
            if (!provider.getLocation().isEmpty()) {
                meta = meta.isEmpty() ? provider.getLocation() : (meta + " • " + provider.getLocation());
            }
            tvMeta.setText(meta);

            if (provider.getAvatarUrl() != null && !provider.getAvatarUrl().trim().isEmpty()) {
                ivAvatar.setVisibility(View.VISIBLE);
                Glide.with(this).load(provider.getAvatarUrl()).circleCrop().into(ivAvatar);
            } else {
                ivAvatar.setVisibility(View.GONE);
            }
        }

        ProviderApiResponses.DashboardStats stats = dashboard.getStats();
        if (stats != null) {
            tvTotalServices.setText(String.valueOf(stats.getTotalServices()));
            tvPending.setText(String.valueOf(stats.getPendingBookings()));
            tvAccepted.setText(String.valueOf(stats.getAcceptedBookings()));
            tvCompleted.setText(String.valueOf(stats.getCompletedBookings()));
            tvTotalReviews.setText(String.valueOf(stats.getTotalReviews()));
            tvAverageRating.setText(String.format(Locale.US, "%.1f★", stats.getAverageRating()));
        } else if (provider != null) {
            tvTotalReviews.setText(String.valueOf(provider.getReviewCount()));
            tvAverageRating.setText(String.format(Locale.US, "%.1f★", provider.getRating()));
            tvCompleted.setText(String.valueOf(provider.getCompletedJobs()));
        }

        List<Booking> recent = dashboard.getRecentBookings();
        requestsAdapter.updateItems(recent);
        tvNoRecentRequests.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);

        if (dashboard.getUnreadNotifications() >= 0) {
            NotificationHelper.applyToolbarBadge(tvNotificationBadge, dashboard.getUnreadNotifications());
            NotificationHelper.applyBottomNavBadge(bottomNav, R.id.nav_provider_notifications, dashboard.getUnreadNotifications());
        }
    }

    private void applyVerificationBadge(String status) {
        int bgColorRes;
        int textColorRes;
        int labelRes;
        if (Constants.VERIFICATION_VERIFIED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_completed_bg;
            textColorRes = R.color.status_completed_text;
            labelRes = R.string.verification_status_verified;
        } else if (Constants.VERIFICATION_REJECTED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
            labelRes = R.string.verification_status_rejected;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
            labelRes = R.string.verification_status_pending;
        }
        tvVerificationStatus.setText(labelRes);
        ViewCompat.setBackgroundTintList(
                tvVerificationStatus,
                ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes))
        );
        tvVerificationStatus.setTextColor(ContextCompat.getColor(this, textColorRes));
    }

    private void confirmAcceptBooking(Booking booking) {
        if (booking == null || !booking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_accept_title)
                .setMessage(getString(R.string.confirm_accept_message, booking.getServiceTitle(), booking.getCustomerName()))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performAccept(booking.getId()))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmRejectBooking(Booking booking) {
        if (booking == null || !booking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.reject_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_reject_title)
                .setMessage(getString(R.string.confirm_reject_message, booking.getCustomerName(), booking.getServiceTitle()))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString().trim();
                    if (!ValidationUtils.isNonEmpty(reason)) {
                        Toast.makeText(this, R.string.error_reject_reason_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    performReject(booking.getId(), reason);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performAccept(String bookingId) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        actionCall = bookingRepository.acceptProviderBooking(bookingId, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderDashboardActivity.this, message, Toast.LENGTH_SHORT).show();
                loadDashboard();
            }

            @Override
            public void onError(String message, int statusCode) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void performReject(String bookingId, String reason) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        actionCall = bookingRepository.rejectProviderBooking(bookingId, reason, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderDashboardActivity.this, message, Toast.LENGTH_SHORT).show();
                loadDashboard();
            }

            @Override
            public void onError(String message, int statusCode) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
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
        if (dashboardCall != null) {
            dashboardCall.cancel();
        }
        if (actionCall != null) {
            actionCall.cancel();
        }
        if (unreadCountCall != null) {
            unreadCountCall.cancel();
        }
        super.onDestroy();
    }
}
