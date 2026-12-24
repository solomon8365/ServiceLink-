package com.servicelink.app.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.Service;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Allows Administrators to inspect a provider's profile, services, documents, and verification
 * history, then explicitly approve or reject verification with confirmation and server auditing.
 */
public class ProviderVerificationActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvBusinessName;
    private TextView tvOwnerName;
    private TextView tvBadge;
    private TextView tvContact;
    private TextView tvMeta;
    private TextView tvCategories;
    private TextView tvBio;
    private TextView tvRejectionReason;

    private TextView tvNoDocuments;
    private LinearLayout containerDocuments;
    private TextView tvNoServices;
    private LinearLayout containerServices;
    private MaterialCardView cardHistory;
    private LinearLayout containerHistory;

    private MaterialButton btnApprove;
    private MaterialButton btnReject;

    private Provider currentProvider;
    private String providerId = "";
    private Call<AdminApiResponses.AdminProviderDetailResponse> detailCall;
    private Call<AdminApiResponses.AdminProviderDetailResponse> verifyCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_provider_verification);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);

        currentProvider = (Provider) getIntent().getSerializableExtra(Constants.EXTRA_PROVIDER);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_PROVIDER_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            providerId = passedId.trim();
        } else if (currentProvider != null) {
            providerId = currentProvider.getId();
        }

        if (providerId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnVerificationBack);
        swipeRefreshLayout = findViewById(R.id.swipeProviderVerification);
        progressBar = findViewById(R.id.progressProviderVerification);
        cardError = findViewById(R.id.cardVerificationError);
        tvError = findViewById(R.id.tvVerificationError);
        MaterialButton btnRetry = findViewById(R.id.btnVerificationRetry);

        tvInitials = findViewById(R.id.tvVerificationInitials);
        ivAvatar = findViewById(R.id.ivVerificationAvatar);
        tvBusinessName = findViewById(R.id.tvVerificationBusinessName);
        tvOwnerName = findViewById(R.id.tvVerificationOwnerName);
        tvBadge = findViewById(R.id.tvVerificationBadge);
        tvContact = findViewById(R.id.tvVerificationContact);
        tvMeta = findViewById(R.id.tvVerificationMeta);
        tvCategories = findViewById(R.id.tvVerificationCategories);
        tvBio = findViewById(R.id.tvVerificationBio);
        tvRejectionReason = findViewById(R.id.tvVerificationRejectionReason);

        tvNoDocuments = findViewById(R.id.tvNoVerificationDocuments);
        containerDocuments = findViewById(R.id.containerVerificationDocuments);
        tvNoServices = findViewById(R.id.tvNoVerificationServices);
        containerServices = findViewById(R.id.containerVerificationServices);
        cardHistory = findViewById(R.id.cardVerificationHistory);
        containerHistory = findViewById(R.id.containerVerificationHistory);

        btnApprove = findViewById(R.id.btnApproveProvider);
        btnReject = findViewById(R.id.btnRejectProvider);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadProviderDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadProviderDetails);
        btnApprove.setOnClickListener(v -> confirmApprove());
        btnReject.setOnClickListener(v -> confirmReject());

        if (currentProvider != null) {
            bindProvider(currentProvider, null, null);
        }
        loadProviderDetails();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void loadProviderDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        detailCall = providerRepository.getAdminProviderDetails(
                providerId,
                new ProviderRepository.AdminProviderDetailCallback() {
                    @Override
                    public void onSuccess(
                            Provider provider,
                            List<Service> services,
                            List<AdminApiResponses.VerificationDecisionItem> history,
                            String message
                    ) {
                        detailCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        currentProvider = provider;
                        bindProvider(provider, services, history);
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
                }
        );
    }

    private void confirmApprove() {
        if (currentProvider == null || verifyCall != null) {
            return;
        }
        EditText noteInput = new EditText(this);
        noteInput.setHint(R.string.verification_approval_note_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        noteInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_approve_provider_title)
                .setMessage(getString(R.string.confirm_approve_provider_message, currentProvider.getName()))
                .setView(noteInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String note = noteInput.getText() == null ? "" : noteInput.getText().toString();
                    submitVerificationDecision(Constants.VERIFICATION_VERIFIED, "", note);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmReject() {
        if (currentProvider == null || verifyCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.reject_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_reject_provider_title)
                .setMessage(getString(R.string.confirm_reject_provider_message, currentProvider.getName()))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, R.string.error_reject_reason_required, Toast.LENGTH_LONG).show();
                        return;
                    }
                    submitVerificationDecision(Constants.VERIFICATION_REJECTED, reason, "");
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void submitVerificationDecision(String decision, String reason, String note) {
        btnApprove.setEnabled(false);
        btnReject.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        verifyCall = providerRepository.verifyProvider(
                providerId,
                decision,
                reason,
                note,
                new ProviderRepository.AdminProviderDetailCallback() {
                    @Override
                    public void onSuccess(
                            Provider provider,
                            List<Service> services,
                            List<AdminApiResponses.VerificationDecisionItem> history,
                            String message
                    ) {
                        verifyCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnApprove.setEnabled(true);
                        btnReject.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ProviderVerificationActivity.this, message, Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        if (provider != null) {
                            currentProvider = provider;
                            bindProvider(provider, services, history);
                        } else {
                            loadProviderDetails();
                        }
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        verifyCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnApprove.setEnabled(true);
                        btnReject.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void bindProvider(
            Provider provider,
            List<Service> services,
            List<AdminApiResponses.VerificationDecisionItem> history
    ) {
        tvBusinessName.setText(provider.getName());
        tvOwnerName.setText(provider.getFullName().isEmpty() ? "-" : provider.getFullName());
        tvInitials.setText(provider.getInitials());

        String avatarUrl = provider.getAvatarUrl();
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(avatarUrl)
                    .circleCrop()
                    .into(ivAvatar);
        } else {
            ivAvatar.setVisibility(View.GONE);
        }

        String contact = "Email: " + (provider.getEmail().isEmpty() ? "-" : provider.getEmail())
                + " • Phone: " + (provider.getPhone().isEmpty() ? "-" : provider.getPhone());
        tvContact.setText(contact);

        String meta = "Specialty: " + (provider.getSpecialty().isEmpty() ? "-" : provider.getSpecialty())
                + " • Location: " + (provider.getLocation().isEmpty() ? "-" : provider.getLocation())
                + " • Exp: " + provider.getYearsOfExperience() + " yrs";
        tvMeta.setText(meta);

        String cats = provider.getCategories().isEmpty()
                ? "-"
                : String.join(", ", provider.getCategories());
        tvCategories.setText(getString(R.string.label_categories_value, cats));
        tvBio.setText(provider.getDescription().isEmpty() ? "-" : provider.getDescription());

        String status = provider.getVerificationStatus();
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.VERIFICATION_VERIFIED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_completed_bg;
            textColor = R.color.status_completed_text;
            labelRes = R.string.verification_status_verified;
        } else if (Constants.VERIFICATION_REJECTED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
            labelRes = R.string.verification_status_rejected;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
            labelRes = R.string.verification_status_pending;
        }
        tvBadge.setText(labelRes);
        ViewCompat.setBackgroundTintList(tvBadge, ColorStateList.valueOf(ContextCompat.getColor(this, bgColor)));
        tvBadge.setTextColor(ContextCompat.getColor(this, textColor));

        if (Constants.VERIFICATION_REJECTED.equalsIgnoreCase(status)
                && !provider.getRejectionReason().isEmpty()) {
            tvRejectionReason.setVisibility(View.VISIBLE);
            tvRejectionReason.setText(getString(R.string.rejection_reason_display, provider.getRejectionReason()));
        } else {
            tvRejectionReason.setVisibility(View.GONE);
        }

        // Verification Documents
        containerDocuments.removeAllViews();
        List<Provider.VerificationDocument> docs = provider.getVerificationDocuments();
        if (docs.isEmpty()) {
            tvNoDocuments.setVisibility(View.VISIBLE);
        } else {
            tvNoDocuments.setVisibility(View.GONE);
            for (Provider.VerificationDocument doc : docs) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, 8, 0, 8);

                TextView tvDoc = new TextView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                );
                tvDoc.setLayoutParams(lp);
                String docLabel = doc.getTitle().isEmpty() ? doc.getDocumentType() : doc.getTitle();
                if (!doc.getDocumentType().isEmpty() && !doc.getTitle().isEmpty()) {
                    docLabel = doc.getTitle() + " (" + doc.getDocumentType() + ")";
                }
                tvDoc.setText(docLabel.isEmpty() ? "Document" : docLabel);
                tvDoc.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                tvDoc.setTextSize(13f);
                row.addView(tvDoc);

                if (!doc.getUrl().isEmpty() || !doc.getId().isEmpty()) {
                    MaterialButton btnOpen = new MaterialButton(
                            this,
                            null,
                            android.R.attr.borderlessButtonStyle
                    );
                    btnOpen.setText(R.string.open_document);
                    btnOpen.setTextSize(12f);
                    btnOpen.setOnClickListener(v -> {
                        if (!doc.getId().isEmpty()) {
                            progressBar.setVisibility(View.VISIBLE);
                            providerRepository.getVerificationDocumentAccess(doc.getId(), new ProviderRepository.DocumentAccessCallback() {
                                @Override
                                public void onSuccess(String accessUrl) {
                                    progressBar.setVisibility(View.GONE);
                                    openDocumentUrl(accessUrl);
                                }

                                @Override
                                public void onError(String message, int statusCode) {
                                    progressBar.setVisibility(View.GONE);
                                    openDocumentUrl(doc.getUrl());
                                }
                            });
                        } else {
                            openDocumentUrl(doc.getUrl());
                        }
                    });
                    row.addView(btnOpen);
                }

                containerDocuments.addView(row);
            }
        }

        // Provider Services
        containerServices.removeAllViews();
        if (services == null || services.isEmpty()) {
            tvNoServices.setVisibility(View.VISIBLE);
        } else {
            tvNoServices.setVisibility(View.GONE);
            for (Service service : services) {
                TextView line = new TextView(this);
                String activeTag = service.isActive()
                        ? getString(R.string.status_active)
                        : getString(R.string.status_inactive);
                String unit = service.getPriceUnit().isEmpty() ? "" : " " + service.getPriceUnit();
                line.setText(String.format(
                        Locale.US,
                        "• %s (%s) — %s [%s]",
                        service.getTitle(),
                        service.getCategoryName(),
                        com.servicelink.app.utils.CurrencyFormatter.format(service.getPrice(), service.getCurrency(), service.getPriceUnit()),
                        activeTag
                ));
                line.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                line.setTextSize(13f);
                line.setPadding(0, 6, 0, 6);
                containerServices.addView(line);
            }
        }

        // Verification History
        containerHistory.removeAllViews();
        if (history == null || history.isEmpty()) {
            cardHistory.setVisibility(View.GONE);
        } else {
            cardHistory.setVisibility(View.VISIBLE);
            for (AdminApiResponses.VerificationDecisionItem item : history) {
                TextView line = new TextView(this);
                String when = item.getDecidedAt().length() >= 10
                        ? item.getDecidedAt().substring(0, 10)
                        : item.getDecidedAt();
                String by = item.getDecidedBy().isEmpty() ? "" : (" by " + item.getDecidedBy());
                String reasonText = item.getReason().isEmpty() ? "" : (" — " + item.getReason());
                line.setText("• " + item.getDecision().toUpperCase(Locale.ROOT)
                        + by
                        + (when.isEmpty() ? "" : " (" + when + ")")
                        + reasonText);
                line.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                line.setTextSize(13f);
                line.setPadding(0, 6, 0, 6);
                containerHistory.addView(line);
            }
        }
    }

    private void openDocumentUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return;
        }
        String trimmed = rawUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(trimmed));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (verifyCall != null) {
            verifyCall.cancel();
        }
        super.onDestroy();
    }
}
