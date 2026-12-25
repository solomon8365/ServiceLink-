package com.servicelink.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.servicelink.app.adapters.ReviewAdapter;
import com.servicelink.app.adapters.ServiceAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AuthRepository;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.Locale;

import retrofit2.Call;

/**
 * Dual-purpose Provider Profile screen:
 * - Self-management mode (authenticated Provider): loads GET /api/provider/profile, exposes Edit Profile,
 *   Manage Availability, Customer Reviews, and Sign Out without exposing private fields to customers.
 * - Public customer view (Customer or external EXTRA_PROVIDER_ID): loads GET /api/providers/:id.
 */
public class ProviderProfileActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private ProviderRepository providerRepository;
    private AuthRepository authRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvName;
    private ImageView ivVerified;
    private TextView tvVerificationPill;
    private TextView tvSpecialty;
    private TextView tvStats;
    private TextView tvDescription;
    private TextView tvSelfDetails;
    private TextView tvContactLabel;
    private TextView tvContact;
    private TextView tvNoReviews;

    private ServiceAdapter serviceAdapter;
    private ReviewAdapter reviewAdapter;

    private boolean selfManagementMode = false;
    private String providerId = "";
    private Provider loadedProvider;
    private User currentUser;

    private Call<CustomerApiResponses.ProviderDetailResponse> publicProfileCall;
    private Call<ProviderApiResponses.ProfileResponse> myProfileCall;

    private final ActivityResultLauncher<Intent> editProfileLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadProfileData();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_provider_profile);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        providerRepository = new ProviderRepository(this);
        authRepository = new AuthRepository(this);

        Provider initialProvider = (Provider) getIntent().getSerializableExtra(Constants.EXTRA_PROVIDER);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_PROVIDER_ID);
        boolean explicitSelf = getIntent().getBooleanExtra(Constants.EXTRA_PROVIDER_SELF_MODE, false);
        String role = Constants.normalizeRole(currentUser.getRole());

        if (passedId != null && !passedId.trim().isEmpty()) {
            providerId = passedId.trim();
        } else if (initialProvider != null) {
            providerId = initialProvider.getId();
        }

        selfManagementMode = Constants.ROLE_PROVIDER.equals(role)
                && (explicitSelf || providerId.isEmpty() || providerId.equals(currentUser.getId()));

        if (!selfManagementMode && providerId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnProviderBack);
        MaterialButton btnEditTop = findViewById(R.id.btnProviderEditProfileTop);
        swipeRefreshLayout = findViewById(R.id.swipeProviderProfile);
        progressBar = findViewById(R.id.progressProviderProfile);
        cardError = findViewById(R.id.cardProviderError);
        tvError = findViewById(R.id.tvProviderError);
        MaterialButton btnRetry = findViewById(R.id.btnProviderRetry);

        tvInitials = findViewById(R.id.tvProviderProfileInitials);
        ivAvatar = findViewById(R.id.ivProviderProfileAvatar);
        tvName = findViewById(R.id.tvProviderProfileName);
        ivVerified = findViewById(R.id.ivProviderProfileVerified);
        tvVerificationPill = findViewById(R.id.tvProviderVerificationPill);
        tvSpecialty = findViewById(R.id.tvProviderProfileSpecialty);
        tvStats = findViewById(R.id.tvProviderProfileStats);
        tvDescription = findViewById(R.id.tvProviderProfileDescription);
        tvSelfDetails = findViewById(R.id.tvProviderSelfDetails);
        tvContactLabel = findViewById(R.id.tvProviderContactLabel);
        tvContact = findViewById(R.id.tvProviderProfileContact);
        tvNoReviews = findViewById(R.id.tvProviderNoReviews);

        LinearLayout layoutSelfActions = findViewById(R.id.layoutProviderSelfActions);
        LinearLayout layoutPublicSections = findViewById(R.id.layoutProviderPublicSections);
        MaterialButton btnEditMain = findViewById(R.id.btnProviderEditProfileMain);
        MaterialButton btnAvailability = findViewById(R.id.btnProviderProfileAvailability);
        MaterialButton btnReviews = findViewById(R.id.btnProviderProfileReviews);
        MaterialButton btnLogout = findViewById(R.id.btnProviderProfileLogout);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNavProviderProfile);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadProfileData());
        swipeRefreshLayout.setOnRefreshListener(this::loadProfileData);

        if (selfManagementMode) {
            btnEditTop.setVisibility(View.VISIBLE);
            layoutSelfActions.setVisibility(View.VISIBLE);
            layoutPublicSections.setVisibility(View.GONE);
            tvSelfDetails.setVisibility(View.VISIBLE);
            tvContactLabel.setVisibility(View.GONE);
            tvContact.setVisibility(View.GONE);
            bottomNav.setVisibility(View.VISIBLE);
            NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_PROVIDER, R.id.nav_provider_profile);

            View.OnClickListener openEdit = v -> {
                Intent intent = new Intent(this, EditProviderProfileActivity.class);
                if (loadedProvider != null) {
                    intent.putExtra(Constants.EXTRA_PROVIDER, loadedProvider);
                }
                editProfileLauncher.launch(intent);
            };
            btnEditTop.setOnClickListener(openEdit);
            btnEditMain.setOnClickListener(openEdit);
            btnAvailability.setOnClickListener(v -> startActivity(new Intent(this, ManageAvailabilityActivity.class)));
            btnReviews.setOnClickListener(v -> startActivity(new Intent(this, ProviderReviewsActivity.class)));
            MaterialButton btnSettings = findViewById(R.id.btnProviderOpenSettings);
            if (btnSettings != null) {
                btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
            }
            btnLogout.setOnClickListener(v -> confirmLogout(btnLogout));

            bindFallbackUser(currentUser);
        } else {
            RecyclerView rvServices = findViewById(R.id.rvProviderOfferedServices);
            rvServices.setLayoutManager(new LinearLayoutManager(this));
            serviceAdapter = new ServiceAdapter(new ArrayList<>(), service -> {
                Intent intent = new Intent(ProviderProfileActivity.this, ServiceDetailsActivity.class);
                intent.putExtra(Constants.EXTRA_SERVICE_ID, service.getId());
                intent.putExtra(Constants.EXTRA_SERVICE, service);
                startActivity(intent);
            });
            rvServices.setAdapter(serviceAdapter);

            RecyclerView rvReviews = findViewById(R.id.rvProviderReviews);
            rvReviews.setLayoutManager(new LinearLayoutManager(this));
            reviewAdapter = new ReviewAdapter(new ArrayList<>());
            rvReviews.setAdapter(reviewAdapter);

            if (initialProvider != null) {
                bindProvider(initialProvider);
            }
        }

        loadProfileData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
    }

    private void loadProfileData() {
        if (selfManagementMode) {
            loadOwnProviderProfile();
        } else {
            loadPublicProviderProfile();
        }
    }

    private void loadOwnProviderProfile() {
        if (myProfileCall != null) {
            myProfileCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        myProfileCall = providerRepository.getMyProfile(new ProviderRepository.ProfileCallback() {
            @Override
            public void onSuccess(Provider provider, String message) {
                myProfileCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadedProvider = provider;
                bindProvider(provider);
            }

            @Override
            public void onError(String message, int statusCode) {
                myProfileCall = null;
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

    private void loadPublicProviderProfile() {
        if (publicProfileCall != null) {
            publicProfileCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        publicProfileCall = serviceRepository.getProviderProfile(providerId, new ServiceRepository.ProviderDetailCallback() {
            @Override
            public void onSuccess(CustomerApiResponses.ProviderDetailResponse detail) {
                publicProfileCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadedProvider = detail.getProvider();
                bindProvider(detail.getProvider());
                if (serviceAdapter != null) {
                    serviceAdapter.updateItems(detail.getServices());
                }
                if (reviewAdapter != null) {
                    reviewAdapter.updateItems(detail.getReviews());
                }
                tvNoReviews.setVisibility(detail.getReviews().isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                publicProfileCall = null;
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

    private void bindFallbackUser(User user) {
        if (user == null) {
            return;
        }
        tvInitials.setText(user.getInitials());
        tvName.setText(user.getFullName());
        ivVerified.setVisibility(user.isVerified() ? View.VISIBLE : View.GONE);
        applyVerificationBadge(user.isVerified() ? Constants.VERIFICATION_VERIFIED : Constants.VERIFICATION_PENDING);
        tvSelfDetails.setText(getString(
                R.string.provider_self_details_format,
                user.getFullName(),
                user.getEmail(),
                user.getPhone()));
    }

    private void bindProvider(Provider provider) {
        if (provider == null) {
            return;
        }
        tvInitials.setText(provider.getInitials());
        tvName.setText(provider.getName());
        ivVerified.setVisibility(provider.isVerified() ? View.VISIBLE : View.GONE);
        applyVerificationBadge(provider.getVerificationStatus());

        String meta = provider.getSpecialty();
        if (!provider.getLocation().isEmpty()) {
            meta = meta.isEmpty() ? provider.getLocation() : (meta + " • " + provider.getLocation());
        }
        tvSpecialty.setText(meta);

        tvStats.setText(String.format(
                Locale.US,
                "%.1f (%d reviews) • %d jobs",
                provider.getRating(),
                provider.getReviewCount(),
                provider.getCompletedJobs()
        ));

        tvDescription.setText(!provider.getDescription().isEmpty()
                ? provider.getDescription()
                : provider.getSpecialty());

        if (selfManagementMode) {
            String fullName = !provider.getFullName().isEmpty() ? provider.getFullName() : (currentUser != null ? currentUser.getFullName() : "-");
            String email = !provider.getEmail().isEmpty() ? provider.getEmail() : (currentUser != null ? currentUser.getEmail() : "-");
            String phone = !provider.getPhone().isEmpty() ? provider.getPhone() : (currentUser != null ? currentUser.getPhone() : "-");
            String experience = provider.getYearsOfExperience() > 0
                    ? provider.getYearsOfExperience() + " years"
                    : "Not specified";
            String username = currentUser != null && !currentUser.getUsername().isEmpty() ? "@" + currentUser.getUsername() : "-";
            tvSelfDetails.setText(
                    "Full Name: " + fullName
                            + "\nUsername: " + username
                            + "\nBusiness Name: " + provider.getBusinessName()
                            + "\nEmail: " + email
                            + "\nPhone: " + phone
                            + "\nService Location: " + (provider.getLocation().isEmpty() ? "-" : provider.getLocation())
                            + "\nExperience: " + experience
            );
        } else {
            if (!provider.getPublicContact().isEmpty()) {
                tvContact.setText(provider.getPublicContact());
            } else {
                tvContact.setText(R.string.contact_hidden_notice);
            }
        }

        if (provider.getAvatarUrl() != null && !provider.getAvatarUrl().trim().isEmpty()) {
            ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(provider.getAvatarUrl())
                    .circleCrop()
                    .into(ivAvatar);
        } else {
            ivAvatar.setVisibility(View.GONE);
        }
    }

    private void applyVerificationBadge(String status) {
        if (!selfManagementMode) {
            tvVerificationPill.setVisibility(View.GONE);
            return;
        }
        tvVerificationPill.setVisibility(View.VISIBLE);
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
        tvVerificationPill.setText(labelRes);
        ViewCompat.setBackgroundTintList(
                tvVerificationPill,
                ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes))
        );
        tvVerificationPill.setTextColor(ContextCompat.getColor(this, textColorRes));
    }

    private void confirmLogout(MaterialButton btnLogout) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    btnLogout.setEnabled(false);
                    authRepository.logout((success, message) -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ProviderProfileActivity.this, message, Toast.LENGTH_SHORT).show();
                        NavigationHelper.logoutToLogin(ProviderProfileActivity.this);
                    });
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (publicProfileCall != null) {
            publicProfileCall.cancel();
        }
        if (myProfileCall != null) {
            myProfileCall.cancel();
        }
        super.onDestroy();
    }
}
