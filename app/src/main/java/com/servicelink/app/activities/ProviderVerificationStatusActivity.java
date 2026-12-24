package com.servicelink.app.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.VerificationApiDtos;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Provider Verification Center: upload documents, view rejection reasons, resubmit, and track history.
 */
public class ProviderVerificationStatusActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvBadge;
    private TextView tvRejection;
    private TextView tvNoDocs;
    private LinearLayout containerDocs;
    private MaterialButton btnAddDoc;
    private TextInputLayout tilNote;
    private TextInputEditText etNote;
    private MaterialButton btnSubmit;
    private MaterialCardView cardHistory;
    private LinearLayout containerHistory;

    private String currentStatus = Constants.VERIFICATION_PENDING;
    private Call<VerificationApiDtos.VerificationStatusResponse> loadCall;
    private Call<VerificationApiDtos.DocumentUploadResponse> uploadCall;
    private Call<VerificationApiDtos.SubmitVerificationResponse> submitCall;

    private final ActivityResultLauncher<String[]> documentPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    promptDocumentMetadata(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_provider_verification_status);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);

        ImageButton btnBack = findViewById(R.id.btnProvVerifBack);
        swipeRefreshLayout = findViewById(R.id.swipeProvVerif);
        progressBar = findViewById(R.id.progressProvVerif);
        cardError = findViewById(R.id.cardProvVerifError);
        tvError = findViewById(R.id.tvProvVerifError);
        MaterialButton btnRetry = findViewById(R.id.btnProvVerifRetry);
        tvBadge = findViewById(R.id.tvProvVerifBadge);
        tvRejection = findViewById(R.id.tvProvVerifRejection);
        tvNoDocs = findViewById(R.id.tvProvVerifNoDocs);
        containerDocs = findViewById(R.id.containerProvVerifDocs);
        btnAddDoc = findViewById(R.id.btnAddVerifDoc);
        tilNote = findViewById(R.id.tilProvVerifNote);
        etNote = findViewById(R.id.etProvVerifNote);
        btnSubmit = findViewById(R.id.btnSubmitProvVerif);
        cardHistory = findViewById(R.id.cardProvVerifHistory);
        containerHistory = findViewById(R.id.containerProvVerifHistory);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadVerification());
        swipeRefreshLayout.setOnRefreshListener(this::loadVerification);
        btnAddDoc.setOnClickListener(v -> documentPickerLauncher.launch(
                new String[]{"image/jpeg", "image/png", "image/webp", "application/pdf"}
        ));
        btnSubmit.setOnClickListener(v -> submitVerification());

        loadVerification();
    }

    private void loadVerification() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        loadCall = providerRepository.getProviderVerification(new ProviderRepository.VerificationStatusCallback() {
            @Override
            public void onSuccess(VerificationApiDtos.VerificationDetails details) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindDetails(details);
            }

            @Override
            public void onError(String message, int statusCode) {
                loadCall = null;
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

    private void bindDetails(VerificationApiDtos.VerificationDetails details) {
        if (details == null) {
            return;
        }
        currentStatus = details.getVerificationStatus();
        boolean isVerified = Constants.VERIFICATION_VERIFIED.equalsIgnoreCase(currentStatus) || details.isVerified();
        boolean isRejected = Constants.VERIFICATION_REJECTED.equalsIgnoreCase(currentStatus);

        int bgColor = isVerified
                ? R.color.status_completed_bg
                : (isRejected ? R.color.status_rejected_bg : R.color.status_pending_bg);
        int textColor = isVerified
                ? R.color.status_completed_text
                : (isRejected ? R.color.status_rejected_text : R.color.status_pending_text);
        int labelRes = isVerified
                ? R.string.verification_status_verified
                : (isRejected ? R.string.verification_status_rejected : R.string.verification_status_pending);

        tvBadge.setText(labelRes);
        ViewCompat.setBackgroundTintList(tvBadge, ColorStateList.valueOf(ContextCompat.getColor(this, bgColor)));
        tvBadge.setTextColor(ContextCompat.getColor(this, textColor));

        if (isRejected && !details.getRejectionReason().isEmpty()) {
            tvRejection.setVisibility(View.VISIBLE);
            tvRejection.setText(getString(R.string.rejection_reason_display, details.getRejectionReason()));
        } else {
            tvRejection.setVisibility(View.GONE);
        }

        btnAddDoc.setVisibility(isVerified ? View.GONE : View.VISIBLE);
        tilNote.setVisibility(isVerified ? View.GONE : View.VISIBLE);
        btnSubmit.setVisibility(isVerified ? View.GONE : View.VISIBLE);
        btnSubmit.setText(isRejected ? R.string.verification_resubmit_action : R.string.verification_submit_action);

        containerDocs.removeAllViews();
        List<VerificationApiDtos.VerificationDocumentItem> docs = details.getDocuments();
        if (docs.isEmpty()) {
            tvNoDocs.setVisibility(View.VISIBLE);
        } else {
            tvNoDocs.setVisibility(View.GONE);
            for (VerificationApiDtos.VerificationDocumentItem doc : docs) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, 8, 0, 8);

                TextView tvDoc = new TextView(this);
                tvDoc.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                String typeLabel = doc.getDocumentType().replace('_', ' ');
                tvDoc.setText(doc.getTitle() + (typeLabel.isEmpty() ? "" : " (" + typeLabel + ")"));
                tvDoc.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                tvDoc.setTextSize(13f);
                row.addView(tvDoc);

                MaterialButton btnOpen = new MaterialButton(this, null, android.R.attr.borderlessButtonStyle);
                btnOpen.setText(R.string.open_document);
                btnOpen.setTextSize(12f);
                btnOpen.setOnClickListener(v -> openSecureDocument(doc));
                row.addView(btnOpen);

                if (!isVerified && !doc.getId().isEmpty()) {
                    MaterialButton btnRemove = new MaterialButton(this, null, android.R.attr.borderlessButtonStyle);
                    btnRemove.setText(R.string.action_remove);
                    btnRemove.setTextColor(ContextCompat.getColor(this, R.color.status_rejected_text));
                    btnRemove.setTextSize(12f);
                    btnRemove.setOnClickListener(v -> deleteDocument(doc.getId()));
                    row.addView(btnRemove);
                }
                containerDocs.addView(row);
            }
        }

        containerHistory.removeAllViews();
        List<AdminApiResponses.VerificationDecisionItem> history = details.getVerificationHistory();
        if (history.isEmpty()) {
            cardHistory.setVisibility(View.GONE);
        } else {
            cardHistory.setVisibility(View.VISIBLE);
            for (AdminApiResponses.VerificationDecisionItem item : history) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.TOP);
                row.setPadding(0, 8, 0, 8);

                View dot = new View(this);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(16, 16);
                dotLp.topMargin = 10;
                dotLp.setMarginEnd(16);
                dot.setLayoutParams(dotLp);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(ContextCompat.getColor(this, R.color.brand_teal));
                dot.setBackground(dotBg);

                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                String when = item.getDecidedAt().length() >= 10
                        ? item.getDecidedAt().substring(0, 10)
                        : item.getDecidedAt();
                TextView title = new TextView(this);
                title.setText(item.getDecision().toUpperCase(Locale.ROOT) + (when.isEmpty() ? "" : " • " + when));
                title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                title.setTextSize(13f);
                title.setTypeface(null, Typeface.BOLD);
                col.addView(title);

                if (!item.getReason().isEmpty()) {
                    TextView reason = new TextView(this);
                    reason.setText(item.getReason());
                    reason.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                    reason.setTextSize(12f);
                    col.addView(reason);
                }

                row.addView(dot);
                row.addView(col);
                containerHistory.addView(row);
            }
        }
    }

    private void promptDocumentMetadata(Uri uri) {
        final String[] types = new String[]{"national_id", "business_license", "trade_permit", "certificate", "other"};
        final String[] labels = new String[]{"National ID", "Business License", "Trade Permit", "Certificate", "Other"};
        final int[] selected = {0};

        EditText titleInput = new EditText(this);
        titleInput.setHint(R.string.verification_doc_title_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        titleInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.verification_add_document)
                .setSingleChoiceItems(labels, 0, (dialog, which) -> selected[0] = which)
                .setView(titleInput)
                .setPositiveButton(R.string.verification_add_document, (dialog, which) -> {
                    String title = titleInput.getText() == null ? "" : titleInput.getText().toString().trim();
                    if (title.isEmpty()) {
                        title = labels[selected[0]];
                    }
                    uploadDocument(uri, types[selected[0]], title);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void uploadDocument(Uri uri, String docType, String title) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        btnAddDoc.setEnabled(false);

        uploadCall = providerRepository.uploadAndAttachVerificationDocument(
                uri,
                docType,
                title,
                new ProviderRepository.VerificationMutationCallback() {
                    @Override
                    public void onSuccess(String message) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnAddDoc.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ProviderVerificationStatusActivity.this, message, Toast.LENGTH_SHORT).show();
                        loadVerification();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnAddDoc.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void deleteDocument(String docId) {
        progressBar.setVisibility(View.VISIBLE);
        providerRepository.deleteVerificationDocument(docId, new ProviderRepository.VerificationMutationCallback() {
            @Override
            public void onSuccess(String message) {
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderVerificationStatusActivity.this, message, Toast.LENGTH_SHORT).show();
                loadVerification();
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void submitVerification() {
        if (submitCall != null) {
            return;
        }
        String note = etNote.getText() == null ? "" : etNote.getText().toString().trim();
        btnSubmit.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        submitCall = providerRepository.submitProviderVerification(note, new ProviderRepository.VerificationMutationCallback() {
            @Override
            public void onSuccess(String message) {
                submitCall = null;
                btnSubmit.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderVerificationStatusActivity.this, message, Toast.LENGTH_LONG).show();
                loadVerification();
            }

            @Override
            public void onError(String message, int statusCode) {
                submitCall = null;
                btnSubmit.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void openSecureDocument(VerificationApiDtos.VerificationDocumentItem doc) {
        if (!doc.getId().isEmpty()) {
            progressBar.setVisibility(View.VISIBLE);
            providerRepository.getVerificationDocumentAccess(doc.getId(), new ProviderRepository.DocumentAccessCallback() {
                @Override
                public void onSuccess(String accessUrl) {
                    progressBar.setVisibility(View.GONE);
                    launchExternalUrl(accessUrl);
                }

                @Override
                public void onError(String message, int statusCode) {
                    progressBar.setVisibility(View.GONE);
                    launchExternalUrl(doc.getUrl());
                }
            });
        } else {
            launchExternalUrl(doc.getUrl());
        }
    }

    private void launchExternalUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_open_document, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.error_open_document, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (submitCall != null) {
            submitCall.cancel();
        }
        super.onDestroy();
    }
}
