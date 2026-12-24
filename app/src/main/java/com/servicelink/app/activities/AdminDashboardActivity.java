package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.AdminBookingAdapter;
import com.servicelink.app.adapters.AdminComplaintAdapter;
import com.servicelink.app.adapters.AdminUserAdapter;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.AdminDashboardStats;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AdminRepository;
import com.servicelink.app.repositories.NotificationRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.NotificationHelper;

import java.util.Collections;

import retrofit2.Call;

/**
 * Administrator control center dashboard backed by GET /api/admin/dashboard.
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private AdminRepository adminRepository;
    private NotificationRepository notificationRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvNotificationBadge;

    private TextView tvTotalUsers;
    private TextView tvTotalCustomers;
    private TextView tvTotalProviders;
    private TextView tvVerifiedProviders;
    private TextView tvPendingVerifications;
    private TextView tvTotalServices;
    private TextView tvTotalBookings;
    private TextView tvPendingBookings;
    private TextView tvCompletedBookings;
    private TextView tvTotalComplaints;

    private AdminUserAdapter recentUsersAdapter;
    private AdminBookingAdapter recentBookingsAdapter;
    private AdminComplaintAdapter recentComplaintsAdapter;

    private Call<AdminApiResponses.DashboardResponse> dashboardCall;
    private Call<CustomerApiResponses.UnreadCountResponse> unreadCountCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_admin_dashboard);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        adminRepository = new AdminRepository(this);
        notificationRepository = new NotificationRepository(this);

        NotificationHelper.ensureChannels(this);
        NotificationHelper.requestNotificationPermissionIfNeeded(this);
        NotificationHelper.syncFcmTokenWithBackend(this);

        swipeRefreshLayout = findViewById(R.id.swipeAdminDashboard);
        progressBar = findViewById(R.id.progressAdminDashboard);
        cardError = findViewById(R.id.cardAdminDashboardError);
        tvError = findViewById(R.id.tvAdminDashboardError);
        tvNotificationBadge = findViewById(R.id.tvAdminNotificationBadge);
        MaterialButton btnRetry = findViewById(R.id.btnAdminDashboardRetry);
        ImageButton btnNotifications = findViewById(R.id.btnAdminNotifications);

        tvTotalUsers = findViewById(R.id.tvAdminKpiTotalUsers);
        tvTotalCustomers = findViewById(R.id.tvAdminKpiTotalCustomers);
        tvTotalProviders = findViewById(R.id.tvAdminKpiTotalProviders);
        tvVerifiedProviders = findViewById(R.id.tvAdminKpiVerifiedProviders);
        tvPendingVerifications = findViewById(R.id.tvAdminKpiPendingVerifications);
        tvTotalServices = findViewById(R.id.tvAdminKpiTotalServices);
        tvTotalBookings = findViewById(R.id.tvAdminKpiTotalBookings);
        tvPendingBookings = findViewById(R.id.tvAdminKpiPendingBookings);
        tvCompletedBookings = findViewById(R.id.tvAdminKpiCompletedBookings);
        tvTotalComplaints = findViewById(R.id.tvAdminKpiTotalComplaints);

        MaterialCardView cardUsers = findViewById(R.id.cardAdminUsers);
        MaterialCardView cardProviders = findViewById(R.id.cardAdminProviders);
        MaterialCardView cardCategories = findViewById(R.id.cardAdminCategories);
        MaterialCardView cardComplaints = findViewById(R.id.cardAdminComplaints);
        MaterialCardView cardBookings = findViewById(R.id.cardAdminBookings);
        MaterialCardView cardModeration = findViewById(R.id.cardAdminModeration);
        if (cardModeration != null) {
            cardModeration.setOnClickListener(v -> startActivity(new Intent(this, AdminModerationActivity.class)));
        }
        MaterialCardView cardPackages = findViewById(R.id.cardAdminPackages);
        MaterialCardView cardReports = findViewById(R.id.cardAdminReports);
        if (cardPackages != null) {
            cardPackages.setOnClickListener(v -> startActivity(new Intent(this, AdminPackagesActivity.class)));
        }

        TextView tvViewAllUsers = findViewById(R.id.tvAdminViewAllUsers);
        TextView tvViewAllBookings = findViewById(R.id.tvAdminViewAllBookings);
        TextView tvViewAllComplaints = findViewById(R.id.tvAdminViewAllComplaints);

        btnNotifications.setOnClickListener(v -> startActivity(new Intent(this, NotificationsActivity.class)));
        btnRetry.setOnClickListener(v -> loadDashboard());
        swipeRefreshLayout.setOnRefreshListener(this::loadDashboard);

        View.OnClickListener openUsers = v -> startActivity(new Intent(this, AdminUsersActivity.class));
        cardUsers.setOnClickListener(openUsers);
        tvViewAllUsers.setOnClickListener(openUsers);

        cardProviders.setOnClickListener(v -> startActivity(new Intent(this, AdminProvidersActivity.class)));
        cardCategories.setOnClickListener(v -> startActivity(new Intent(this, AdminCategoriesActivity.class)));

        View.OnClickListener openComplaints = v -> startActivity(new Intent(this, AdminComplaintsActivity.class));
        cardComplaints.setOnClickListener(openComplaints);
        tvViewAllComplaints.setOnClickListener(openComplaints);

        View.OnClickListener openBookings = v -> startActivity(new Intent(this, AdminBookingsActivity.class));
        cardBookings.setOnClickListener(openBookings);
        tvViewAllBookings.setOnClickListener(openBookings);

        cardReports.setOnClickListener(v -> startActivity(new Intent(this, AdminReportsActivity.class)));

        RecyclerView rvRecentUsers = findViewById(R.id.rvAdminRecentUsers);
        rvRecentUsers.setLayoutManager(new LinearLayoutManager(this));
        recentUsersAdapter = new AdminUserAdapter(Collections.emptyList(), user -> {
            Intent intent = new Intent(this, AdminUserDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, user.getId());
            intent.putExtra(Constants.EXTRA_USER, user);
            startActivity(intent);
        });
        rvRecentUsers.setAdapter(recentUsersAdapter);

        RecyclerView rvRecentBookings = findViewById(R.id.rvAdminRecentBookings);
        rvRecentBookings.setLayoutManager(new LinearLayoutManager(this));
        recentBookingsAdapter = new AdminBookingAdapter(Collections.emptyList(), booking -> {
            Intent intent = new Intent(this, BookingDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
            intent.putExtra(Constants.EXTRA_BOOKING, booking);
            intent.putExtra(Constants.EXTRA_READ_ONLY, true);
            startActivity(intent);
        });
        rvRecentBookings.setAdapter(recentBookingsAdapter);

        RecyclerView rvRecentComplaints = findViewById(R.id.rvAdminRecentComplaints);
        rvRecentComplaints.setLayoutManager(new LinearLayoutManager(this));
        recentComplaintsAdapter = new AdminComplaintAdapter(Collections.emptyList(), complaint -> {
            Intent intent = new Intent(this, ComplaintDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_COMPLAINT_ID, complaint.getId());
            intent.putExtra(Constants.EXTRA_COMPLAINT, complaint);
            startActivity(intent);
        });
        rvRecentComplaints.setAdapter(recentComplaintsAdapter);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavAdmin);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_ADMIN, R.id.nav_admin_dashboard);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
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
            }

            @Override
            public void onError(String message, int statusCode) {
                unreadCountCall = null;
            }
        });
    }

    private void loadDashboard() {
        if (dashboardCall != null) {
            dashboardCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        dashboardCall = adminRepository.getDashboard(new AdminRepository.DashboardCallback() {
            @Override
            public void onSuccess(AdminApiResponses.DashboardResponse dashboard) {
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

    private void bindDashboard(AdminApiResponses.DashboardResponse dashboard) {
        AdminDashboardStats stats = dashboard.getStats();
        if (stats != null) {
            tvTotalUsers.setText(String.valueOf(stats.getTotalUsers()));
            tvTotalCustomers.setText(String.valueOf(stats.getTotalCustomers()));
            tvTotalProviders.setText(String.valueOf(stats.getTotalProviders()));
            tvVerifiedProviders.setText(String.valueOf(stats.getVerifiedProviders()));
            tvPendingVerifications.setText(String.valueOf(stats.getPendingVerifications()));
            tvTotalServices.setText(String.valueOf(stats.getTotalServices()));
            tvTotalBookings.setText(String.valueOf(stats.getTotalBookings()));
            tvPendingBookings.setText(String.valueOf(stats.getPendingBookings()));
            tvCompletedBookings.setText(String.valueOf(stats.getCompletedBookings()));
            tvTotalComplaints.setText(String.valueOf(stats.getTotalComplaints()));
        }

        recentUsersAdapter.updateItems(dashboard.getRecentUsers());
        recentBookingsAdapter.updateItems(dashboard.getRecentBookings());
        recentComplaintsAdapter.updateItems(dashboard.getRecentComplaints());
    }

    @Override
    protected void onDestroy() {
        if (dashboardCall != null) {
            dashboardCall.cancel();
        }
        if (unreadCountCall != null) {
            unreadCountCall.cancel();
        }
        super.onDestroy();
    }
}
