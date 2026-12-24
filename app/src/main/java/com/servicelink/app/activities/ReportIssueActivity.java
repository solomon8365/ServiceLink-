package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.Complaint;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.repositories.ComplaintRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Customer issue reporting & dispute submission screen with category selection and photo evidence.
 */
public class ReportIssueActivity extends AppCompatActivity {

    private ComplaintRepository complaintRepository;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private ChipGroup chipGroupCategory;
    private TextInputEditText etSubject;
    private TextInputEditText etDescription;
    private TextView tvEvidenceCount;
    private MaterialButton btnAttachPhoto;
    private MaterialButton btnSubmit;

    private String bookingId = "";
    private final List<DisputeApiDtos.EvidencePayload> attachedEvidence = new ArrayList<>();
    private Call<?> activeCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadEvidence(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_report_issue);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingId = getIntent().getStringExtra(Constants.EXTRA_BOOKING_ID);
        if (bookingId == null) {
            bookingId = "";
        }

        complaintRepository = new ComplaintRepository(this);
        ImageButton btnBack = findViewById(R.id.btnReportIssueBack);
        progressBar = findViewById(R.id.progressReportIssue);
        cardError = findViewById(R.id.cardReportIssueError);
        tvError = findViewById(R.id.tvReportIssueError);
        chipGroupCategory = findViewById(R.id.chipGroupIssueCategory);
        etSubject = findViewById(R.id.etIssueSubject);
        etDescription = findViewById(R.id.etIssueDescription);
        tvEvidenceCount = findViewById(R.id.tvIssueEvidenceCount);
        btnAttachPhoto = findViewById(R.id.btnAttachIssuePhoto);
        btnSubmit = findViewById(R.id.btnSubmitIssue);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnAttachPhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSubmit.setOnClickListener(v -> submitDispute());
    }

    private void uploadEvidence(android.net.Uri uri) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        btnAttachPhoto.setEnabled(false);

        activeCall = complaintRepository.uploadEvidenceImage(uri, "Customer issue evidence", new ComplaintRepository.EvidenceUploadCallback() {
            @Override
            public void onSuccess(DisputeApiDtos.EvidencePayload payload) {
                activeCall = null;
                progressBar.setVisibility(View.GONE);
                btnAttachPhoto.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                attachedEvidence.add(payload);
                tvEvidenceCount.setText(attachedEvidence.size() + " photo(s) attached");
                tvEvidenceCount.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(String message, int statusCode) {
                activeCall = null;
                progressBar.setVisibility(View.GONE);
                btnAttachPhoto.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void submitDispute() {
        String subject = etSubject.getText() == null ? "" : etSubject.getText().toString().trim();
        String description = etDescription.getText() == null ? "" : etDescription.getText().toString().trim();
        if (subject.length() < 5) {
            etSubject.setError("Enter at least 5 characters");
            return;
        }
        if (description.length() < 10) {
            etDescription.setError("Describe the issue (min 10 characters)");
            return;
        }

        String category = getSelectedCategory();
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        btnSubmit.setEnabled(false);

        activeCall = complaintRepository.createDispute(
                bookingId.isEmpty() ? null : bookingId,
                category,
                subject,
                description,
                attachedEvidence,
                new ComplaintRepository.ComplaintDetailCallback() {
                    @Override
                    public void onSuccess(Complaint complaint, String message) {
                        activeCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSubmit.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ReportIssueActivity.this, message, Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        finish();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        activeCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSubmit.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private String getSelectedCategory() {
        int id = chipGroupCategory.getCheckedChipId();
        if (id == R.id.chipCatIncomplete) return "incomplete_work";
        if (id == R.id.chipCatNoShow) return "no_show";
        if (id == R.id.chipCatOvercharge) return "overcharge";
        if (id == R.id.chipCatDamage) return "damage";
        if (id == R.id.chipCatOther) return "other";
        return "poor_quality";
    }

    @Override
    protected void onDestroy() {
        if (activeCall != null) {
            activeCall.cancel();
        }
        super.onDestroy();
    }
}
