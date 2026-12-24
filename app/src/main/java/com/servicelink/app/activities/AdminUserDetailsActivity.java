package com.servicelink.app.activities;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.UserRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import retrofit2.Call;

/**
 * Displays user account details and allows Administrators to activate/deactivate accounts
 * while preventing self-deactivation.
 */
public class AdminUserDetailsActivity extends AppCompatActivity {

    private UserRepository userRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvInitials;
    private TextView tvName;
    private TextView tvRole;
    private TextView tvStatus;
    private TextView tvEmail;
    private TextView tvPhone;
    private TextView tvJoined;
    private TextView tvBookings;
    private TextView tvSelfNotice;
    private MaterialButton btnToggleStatus;

    private User currentAdmin;
    private User targetUser;
    private String userId = "";

    private Call<AdminApiResponses.UserDetailResponse> detailCall;
    private Call<AdminApiResponses.UserDetailResponse> statusCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentAdmin = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
        if (currentAdmin == null) {
            return;
        }
        setContentView(R.layout.activity_admin_user_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        userRepository = new UserRepository(this);

        targetUser = (User) getIntent().getSerializableExtra(Constants.EXTRA_USER);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_USER_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            userId = passedId.trim();
        } else if (targetUser != null) {
            userId = targetUser.getId();
        }

        if (userId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnAdminUserDetailsBack);
        swipeRefreshLayout = findViewById(R.id.swipeAdminUserDetails);
        progressBar = findViewById(R.id.progressAdminUserDetails);
        cardError = findViewById(R.id.cardAdminUserDetailsError);
        tvError = findViewById(R.id.tvAdminUserDetailsError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminUserDetailsRetry);

        tvInitials = findViewById(R.id.tvAdminUserDetailInitials);
        tvName = findViewById(R.id.tvAdminUserDetailName);
        tvRole = findViewById(R.id.tvAdminUserDetailRole);
        tvStatus = findViewById(R.id.tvAdminUserDetailStatus);
        tvEmail = findViewById(R.id.tvAdminUserDetailEmail);
        tvPhone = findViewById(R.id.tvAdminUserDetailPhone);
        tvJoined = findViewById(R.id.tvAdminUserDetailJoined);
        tvBookings = findViewById(R.id.tvAdminUserDetailBookings);
        tvSelfNotice = findViewById(R.id.tvAdminSelfAccountNotice);
        btnToggleStatus = findViewById(R.id.btnAdminToggleUserStatus);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadDetails);
        btnToggleStatus.setOnClickListener(v -> confirmToggleStatus());

        if (targetUser != null) {
            bindUser(targetUser);
        }
        loadDetails();
    }

    @Override
    protected void onResume() {
        super.onResume();
        currentAdmin = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void loadDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        detailCall = userRepository.getUserDetails(userId, new UserRepository.UserDetailCallback() {
            @Override
            public void onSuccess(User user, String message) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (user != null) {
                    targetUser = user;
                    bindUser(user);
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                detailCall = null;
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

    private void confirmToggleStatus() {
        if (targetUser == null || statusCall != null) {
            return;
        }
        boolean currentlyActive = targetUser.isActive();
        boolean isSelf = currentAdmin != null && userId.equals(currentAdmin.getId());
        if (currentlyActive && isSelf) {
            Toast.makeText(this, R.string.error_self_deactivate_forbidden, Toast.LENGTH_LONG).show();
            return;
        }

        boolean nextActive = !currentlyActive;
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.admin_user_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(nextActive ? R.string.confirm_activate_user_title : R.string.confirm_deactivate_user_title)
                .setMessage(getString(
                        nextActive ? R.string.confirm_activate_user_message : R.string.confirm_deactivate_user_message,
                        targetUser.getFullName(),
                        targetUser.getEmail()
                ))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString();
                    performStatusUpdate(nextActive, reason);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performStatusUpdate(boolean nextActive, String reason) {
        btnToggleStatus.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        statusCall = userRepository.updateUserStatus(
                userId,
                nextActive,
                reason,
                new UserRepository.UserDetailCallback() {
                    @Override
                    public void onSuccess(User user, String message) {
                        statusCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnToggleStatus.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(AdminUserDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                        setResult(RESULT_OK);
                        if (user != null) {
                            targetUser = user;
                            bindUser(user);
                        } else {
                            loadDetails();
                        }
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        statusCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnToggleStatus.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void bindUser(User user) {
        tvInitials.setText(user.getInitials());
        tvName.setText(user.getFullName());
        tvRole.setText(formatRole(user.getRole()));
        tvEmail.setText(getString(R.string.label_email_value, user.getEmail().isEmpty() ? "-" : user.getEmail()));
        tvPhone.setText(getString(R.string.label_phone_value, user.getPhone().isEmpty() ? "-" : user.getPhone()));

        String joined = user.getCreatedAt();
        if (joined.length() >= 10) {
            joined = joined.substring(0, 10);
        }
        tvJoined.setText(getString(R.string.label_registered_value, joined.isEmpty() ? "-" : joined));
        tvBookings.setText(getString(R.string.label_total_bookings_value, user.getTotalBookings()));

        boolean active = user.isActive();
        tvStatus.setText(active ? R.string.user_status_active : R.string.user_status_inactive);
        int bgColor = active ? R.color.status_completed_bg : R.color.status_rejected_bg;
        int textColor = active ? R.color.status_completed_text : R.color.status_rejected_text;
        ViewCompat.setBackgroundTintList(tvStatus, ColorStateList.valueOf(ContextCompat.getColor(this, bgColor)));
        tvStatus.setTextColor(ContextCompat.getColor(this, textColor));

        boolean isSelf = currentAdmin != null && user.getId().equals(currentAdmin.getId());
        if (active && isSelf) {
            tvSelfNotice.setVisibility(View.VISIBLE);
            btnToggleStatus.setVisibility(View.GONE);
        } else {
            tvSelfNotice.setVisibility(View.GONE);
            btnToggleStatus.setVisibility(View.VISIBLE);
            btnToggleStatus.setText(active ? R.string.deactivate_account : R.string.activate_account);
            int actionColor = active ? R.color.status_rejected_text : R.color.brand_teal;
            btnToggleStatus.setTextColor(ContextCompat.getColor(this, actionColor));
            btnToggleStatus.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, actionColor)));
        }
    }

    private String formatRole(String rawRole) {
        String normalized = Constants.normalizeRole(rawRole);
        if (Constants.ROLE_PROVIDER.equals(normalized)) {
            return getString(R.string.role_provider);
        } else if (Constants.ROLE_ADMIN.equals(normalized)) {
            return getString(R.string.role_admin);
        }
        return getString(R.string.role_customer);
    }

    @Override
    protected void onDestroy() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (statusCall != null) {
            statusCall.cancel();
        }
        super.onDestroy();
    }
}
