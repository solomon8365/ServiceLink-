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

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ReviewAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.Review;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.ModerationRepository;
import com.servicelink.app.repositories.ReviewRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Displays service details, Glide images, provider summary, availability, and customer reviews
 * fetched from GET /api/services/:id and GET /api/reviews.
 */
public class ServiceDetailsActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private ReviewRepository reviewRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private ImageView ivHero;
    private TextView tvCategoryBadge;
    private TextView tvTitle;
    private TextView tvRating;
    private TextView tvPrice;
    private TextView tvDescription;
    private TextView tvAvailability;
    private ImageView ivProviderAvatar;
    private TextView tvProviderName;
    private ImageView ivVerified;
    private TextView tvProviderSpecialty;
    private TextView tvProviderDescription;
    private TextView tvProviderLocation;
    private MaterialButton btnViewProviderProfile;
    private TextView tvNoReviews;
    private MaterialButton btnBookNow;
    private LinearLayout footerBookNow;

    private ReviewAdapter reviewAdapter;
    private Service currentService;
    private Provider currentProvider;
    private String serviceId = "";

    private Call<CustomerApiResponses.ServiceDetailResponse> detailCall;
    private Call<CustomerApiResponses.ReviewsResponse> reviewsCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_service_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        reviewRepository = new ReviewRepository(this);

        currentService = (Service) getIntent().getSerializableExtra(Constants.EXTRA_SERVICE);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_SERVICE_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            serviceId = passedId.trim();
        } else if (currentService != null) {
            serviceId = currentService.getId();
        }

        if (serviceId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnDetailsBack);
        swipeRefreshLayout = findViewById(R.id.swipeServiceDetails);
        progressBar = findViewById(R.id.progressServiceDetails);
        cardError = findViewById(R.id.cardDetailsError);
        tvError = findViewById(R.id.tvDetailsError);
        MaterialButton btnRetry = findViewById(R.id.btnDetailsRetry);
        ivHero = findViewById(R.id.ivDetailsHero);
        tvCategoryBadge = findViewById(R.id.tvDetailsCategoryBadge);
        tvTitle = findViewById(R.id.tvDetailsTitle);
        tvRating = findViewById(R.id.tvDetailsRating);
        tvPrice = findViewById(R.id.tvDetailsPrice);
        tvDescription = findViewById(R.id.tvDetailsDescription);
        tvAvailability = findViewById(R.id.tvDetailsAvailability);
        ivProviderAvatar = findViewById(R.id.ivDetailsProviderAvatar);
        tvProviderName = findViewById(R.id.tvDetailsProviderName);
        ivVerified = findViewById(R.id.ivDetailsVerified);
        tvProviderSpecialty = findViewById(R.id.tvDetailsProviderSpecialty);
        tvProviderDescription = findViewById(R.id.tvDetailsProviderDescription);
        tvProviderLocation = findViewById(R.id.tvDetailsProviderLocation);
        btnViewProviderProfile = findViewById(R.id.btnViewProviderProfile);
        tvNoReviews = findViewById(R.id.tvNoServiceReviews);
        MaterialButton btnReportService = findViewById(R.id.btnReportService);
        if (btnReportService != null) {
            btnReportService.setOnClickListener(v -> showReportServiceDialog());
        }
        btnBookNow = findViewById(R.id.btnBookNow);
        footerBookNow = findViewById(R.id.footerBookNow);

        RecyclerView rvReviews = findViewById(R.id.rvServiceReviews);
        rvReviews.setLayoutManager(new LinearLayoutManager(this));
        reviewAdapter = new ReviewAdapter(new ArrayList<>());
        rvReviews.setAdapter(reviewAdapter);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadServiceDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadServiceDetails);

        if (Constants.ROLE_PROVIDER.equals(Constants.normalizeRole(currentUser.getRole()))) {
            footerBookNow.setVisibility(View.GONE);
        } else {
            btnBookNow.setOnClickListener(v -> {
                if (currentService == null) {
                    return;
                }
                Intent intent = new Intent(ServiceDetailsActivity.this, BookingActivity.class);
                intent.putExtra(Constants.EXTRA_SERVICE_ID, currentService.getId());
                intent.putExtra(Constants.EXTRA_SERVICE, currentService);
                startActivity(intent);
            });
        }

        btnViewProviderProfile.setOnClickListener(v -> {
            String provId = currentProvider != null && !currentProvider.getId().isEmpty()
                    ? currentProvider.getId()
                    : (currentService != null ? currentService.getProviderId() : "");
            if (provId.isEmpty()) {
                return;
            }
            Intent intent = new Intent(ServiceDetailsActivity.this, ProviderProfileActivity.class);
            intent.putExtra(Constants.EXTRA_PROVIDER_ID, provId);
            if (currentProvider != null) {
                intent.putExtra(Constants.EXTRA_PROVIDER, currentProvider);
            }
            startActivity(intent);
        });

        if (currentService != null) {
            bindService(currentService, null);
        }

        loadServiceDetails();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
    }

    private void showReportServiceDialog() {
        final String[] keys = {
                "misleading_info",
                "fake_or_suspicious",
                "inappropriate_content",
                "incorrect_pricing",
                "duplicate_listing",
                "provider_misconduct",
                "other"
        };
        final String[] labels = {
                "Misleading information",
                "Fake or suspicious service",
                "Inappropriate content",
                "Incorrect pricing",
                "Duplicate listing",
                "Provider misconduct",
                "Other"
        };
        final int[] selected = {0};
        android.widget.EditText detailsInput = new android.widget.EditText(this);
        detailsInput.setHint(R.string.moderation_report_details_hint);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.moderation_report_title)
                .setSingleChoiceItems(labels, 0, (d, which) -> selected[0] = which)
                .setView(detailsInput)
                .setPositiveButton(R.string.moderation_report_submit, (d, w) -> {
                    String reason = keys[selected[0]];
                    String details = detailsInput.getText().toString().trim();
                    new ModerationRepository(this).reportService(serviceId, reason, details, null, new ModerationRepository.BasicCallback() {
                        @Override
                        public void onSuccess(String message) {
                            Toast.makeText(ServiceDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            Toast.makeText(ServiceDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton(R.string.packages_cancel, null)
                .show();
    }

    private void loadServiceDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        detailCall = serviceRepository.getServiceDetails(serviceId, new ServiceRepository.ServiceDetailCallback() {
            @Override
            public void onSuccess(CustomerApiResponses.ServiceDetailResponse detail) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                currentService = detail.getService();
                currentProvider = detail.getProvider();
                bindService(currentService, currentProvider);

                List<Review> reviews = detail.getReviews();
                if (reviews != null && !reviews.isEmpty()) {
                    reviewAdapter.updateItems(reviews);
                    tvNoReviews.setVisibility(View.GONE);
                } else {
                    loadServiceReviewsFallback();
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

    private void loadServiceReviewsFallback() {
        if (reviewsCall != null) {
            reviewsCall.cancel();
        }
        reviewsCall = reviewRepository.getReviews(serviceId, null, 1, 10, new ReviewRepository.ReviewsCallback() {
            @Override
            public void onSuccess(List<Review> reviews, double averageRating, int totalReviews) {
                reviewsCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                reviewAdapter.updateItems(reviews);
                tvNoReviews.setVisibility(reviews.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                reviewsCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvNoReviews.setVisibility(reviewAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void bindService(Service service, Provider provider) {
        if (service == null) {
            return;
        }

        int fallbackIcon = service.getIconResId();
        String imageUrl = service.getImageUrl();
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            ivHero.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ImageViewCompat.setImageTintList(ivHero, null);
            Glide.with(this)
                    .load(imageUrl)
                    .placeholder(fallbackIcon)
                    .error(fallbackIcon)
                    .centerCrop()
                    .into(ivHero);
        } else {
            Glide.with(this).clear(ivHero);
            ivHero.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            ivHero.setImageResource(fallbackIcon);
            ImageViewCompat.setImageTintList(
                    ivHero,
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white))
            );
        }

        tvCategoryBadge.setText(service.getCategoryName());
        tvTitle.setText(service.getTitle());
        tvRating.setText(getString(R.string.rating_format, service.getRating(), service.getReviewCount()));
        String unit = service.getPriceUnit().isEmpty() ? "" : " " + service.getPriceUnit();
        tvPrice.setText(String.format(Locale.US, "$%.2f%s", service.getPrice(), unit));
        tvDescription.setText(service.getDescription());
        tvAvailability.setText(!service.getAvailabilitySummary().isEmpty()
                ? service.getAvailabilitySummary()
                : getString(R.string.availability_label));

        String providerName = provider != null && !provider.getName().isEmpty()
                ? provider.getName()
                : service.getProviderName();
        boolean verified = provider != null ? provider.isVerified() : service.isProviderVerified();
        String specialty = provider != null && !provider.getSpecialty().isEmpty()
                ? provider.getSpecialty()
                : service.getProviderSpecialty();
        String location = provider != null && !provider.getLocation().isEmpty()
                ? provider.getLocation()
                : service.getProviderLocation();
        String provDesc = provider != null && !provider.getDescription().isEmpty()
                ? provider.getDescription()
                : service.getProviderDescription();
        String avatarUrl = provider != null && provider.getAvatarUrl() != null
                ? provider.getAvatarUrl()
                : service.getProviderAvatarUrl();

        tvProviderName.setText(providerName);
        ivVerified.setVisibility(verified ? View.VISIBLE : View.GONE);
        tvProviderSpecialty.setText(specialty);
        tvProviderLocation.setText(location);
        if (!provDesc.isEmpty()) {
            tvProviderDescription.setText(provDesc);
            tvProviderDescription.setVisibility(View.VISIBLE);
        } else {
            tvProviderDescription.setVisibility(View.GONE);
        }

        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            ImageViewCompat.setImageTintList(ivProviderAvatar, null);
            ivProviderAvatar.setPadding(0, 0, 0, 0);
            Glide.with(this)
                    .load(avatarUrl)
                    .placeholder(R.drawable.ic_profile)
                    .error(R.drawable.ic_profile)
                    .circleCrop()
                    .into(ivProviderAvatar);
        }

        String provId = provider != null && !provider.getId().isEmpty()
                ? provider.getId()
                : service.getProviderId();
        btnViewProviderProfile.setVisibility(provId.isEmpty() ? View.GONE : View.VISIBLE);
        btnBookNow.setEnabled(true);
    }

    @Override
    protected void onDestroy() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (reviewsCall != null) {
            reviewsCall.cancel();
        }
        super.onDestroy();
    }
}
