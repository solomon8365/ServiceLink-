package com.servicelink.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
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
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Complaint;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.repositories.ComplaintRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import retrofit2.Call;

/**
 * Displays full complaint details and lets Administrators adjudicate status,
 * administrative notes, and resolution summaries with confirmation.
 */
public class ComplaintDetailsActivity extends AppCompatActivity {

    private static final String[] STATUS_OPTIONS = new String[]{
            Constants.COMPLAINT_OPEN,
            Constants.COMPLAINT_UNDER_REVIEW,
            Constants.COMPLAINT_RESOLVED,
            Constants.COMPLAINT_REJECTED
    };

    private ComplaintRepository complaintRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvCode;
    private TextView tvStatus;
    private TextView tvSubject;
    private TextView tvDate;
    private TextView tvDescription;
    private TextView tvCustomer;
    private TextView tvProvider;
    private TextView tvBooking;
    private TextView tvHandled;
    private MaterialButton btnViewBooking;

    private AutoCompleteTextView actvStatus;
    private TextInputEditText etAdminNotes;
    private TextInputLayout tilResolution;
    private TextInputEditText etResolution;
    private MaterialButton btnSave;
    private TextView tvClosedLocked;
    private MaterialCardView cardEvidence;
    private LinearLayout containerEvidence;
    private MaterialCardView cardHistory;
    private LinearLayout containerHistory;

    private Complaint currentComplaint;
    private String complaintId = "";
    private String selectedStatus = Constants.COMPLAINT_OPEN;

    private Call<AdminApiResponses.ComplaintDetailResponse> detailCall;
    private Call<AdminApiResponses.ComplaintDetailResponse> updateCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_complaint_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        complaintRepository = new ComplaintRepository(this);

        currentComplaint = (Complaint) getIntent().getSerializableExtra(Constants.EXTRA_COMPLAINT);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_COMPLAINT_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            complaintId = passedId.trim();
        } else if (currentComplaint != null) {
            complaintId = currentComplaint.getId();
        }

        if (complaintId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnComplaintDetailsBack);
        swipeRefreshLayout = findViewById(R.id.swipeComplaintDetails);
        progressBar = findViewById(R.id.progressComplaintDetails);
        cardError = findViewById(R.id.cardComplaintDetailsError);
        tvError = findViewById(R.id.tvComplaintDetailsError);
        MaterialButton btnRetry = findViewById(R.id.btnComplaintDetailsRetry);

        tvCode = findViewById(R.id.tvComplaintDetailCode);
        tvStatus = findViewById(R.id.tvComplaintDetailStatus);
        tvSubject = findViewById(R.id.tvComplaintDetailSubject);
        tvDate = findViewById(R.id.tvComplaintDetailDate);
        tvDescription = findViewById(R.id.tvComplaintDetailDescription);
        tvCustomer = findViewById(R.id.tvComplaintDetailCustomer);
        tvProvider = findViewById(R.id.tvComplaintDetailProvider);
        tvBooking = findViewById(R.id.tvComplaintDetailBooking);
        tvHandled = findViewById(R.id.tvComplaintDetailHandled);
        btnViewBooking = findViewById(R.id.btnComplaintViewBooking);

        actvStatus = findViewById(R.id.actvComplaintStatus);
        etAdminNotes = findViewById(R.id.etComplaintAdminNotes);
        tilResolution = findViewById(R.id.tilComplaintResolution);
        etResolution = findViewById(R.id.etComplaintResolution);
        btnSave = findViewById(R.id.btnSaveComplaintDecision);
        tvClosedLocked = findViewById(R.id.tvComplaintClosedLocked);
        cardEvidence = findViewById(R.id.cardComplaintEvidence);
        containerEvidence = findViewById(R.id.containerComplaintEvidence);
        cardHistory = findViewById(R.id.cardComplaintHistory);
        containerHistory = findViewById(R.id.containerComplaintHistory);

        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                STATUS_OPTIONS
        );
        actvStatus.setAdapter(statusAdapter);
        actvStatus.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < STATUS_OPTIONS.length) {
                selectedStatus = STATUS_OPTIONS[position];
                tilResolution.setError(null);
            }
        });

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadComplaintDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadComplaintDetails);
        btnViewBooking.setOnClickListener(v -> {
            if (currentComplaint == null || currentComplaint.getBookingId().isEmpty()) {
                return;
            }
            Intent intent = new Intent(this, BookingDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_BOOKING_ID, currentComplaint.getBookingId());
            intent.putExtra(Constants.EXTRA_READ_ONLY, true);
            startActivity(intent);
        });
        btnSave.setOnClickListener(v -> confirmSaveDecision());

        if (currentComplaint != null) {
            bindComplaint(currentComplaint);
        }
        loadComplaintDetails();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void loadComplaintDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        detailCall = complaintRepository.getComplaintDetails(
                complaintId,
                new ComplaintRepository.ComplaintDetailCallback() {
                    @Override
                    public void onSuccess(Complaint complaint, String message) {
                        detailCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        currentComplaint = complaint;
                        bindComplaint(complaint);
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

    private void confirmSaveDecision() {
        if (currentComplaint == null || updateCall != null) {
            return;
        }
        tilResolution.setError(null);
        cardError.setVisibility(View.GONE);

        String adminNotes = etAdminNotes.getText() == null ? "" : etAdminNotes.getText().toString().trim();
        String resolution = etResolution.getText() == null ? "" : etResolution.getText().toString().trim();

        boolean requiresResolution = Constants.COMPLAINT_RESOLVED.equalsIgnoreCase(selectedStatus)
                || Constants.COMPLAINT_REJECTED.equalsIgnoreCase(selectedStatus);
        if (requiresResolution && resolution.isEmpty()) {
            tilResolution.setError(getString(R.string.error_complaint_resolution_required));
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_update_complaint_title)
                .setMessage(getString(
                        R.string.confirm_update_complaint_message,
                        currentComplaint.getComplaintCode(),
                        selectedStatus
                ))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) ->
                        submitUpdate(selectedStatus, adminNotes, resolution))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void submitUpdate(String status, String adminNotes, String resolution) {
        btnSave.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        updateCall = complaintRepository.updateComplaint(
                complaintId,
                status,
                adminNotes,
                resolution,
                new ComplaintRepository.ComplaintDetailCallback() {
                    @Override
                    public void onSuccess(Complaint complaint, String message) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSave.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ComplaintDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        if (complaint != null) {
                            currentComplaint = complaint;
                            bindComplaint(complaint);
                        } else {
                            loadComplaintDetails();
                        }
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSave.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void bindComplaint(Complaint complaint) {
        tvCode.setText(complaint.getComplaintCode());
        tvSubject.setText(complaint.getSubject().isEmpty() ? "-" : complaint.getSubject());
        tvDescription.setText(complaint.getDescription().isEmpty() ? "-" : complaint.getDescription());

        String date = complaint.getCreatedAt();
        if (date.length() >= 10) {
            date = date.substring(0, 10);
        }
        tvDate.setText(date.isEmpty() ? "" : ("Submitted: " + date));

        String cust = complaint.getCustomerName();
        if (!complaint.getCustomerEmail().isEmpty()) {
            cust = cust.isEmpty() ? complaint.getCustomerEmail() : (cust + " (" + complaint.getCustomerEmail() + ")");
        }
        tvCustomer.setText(getString(R.string.label_customer_value, cust.isEmpty() ? "-" : cust));
        tvProvider.setText(getString(R.string.label_provider_value, complaint.getProviderName().isEmpty() ? "-" : complaint.getProviderName()));

        String bookingLabel = complaint.getServiceTitle();
        if (!complaint.getBookingId().isEmpty()) {
            bookingLabel = bookingLabel.isEmpty()
                    ? ("#" + complaint.getBookingId())
                    : (bookingLabel + " (#" + complaint.getBookingId() + ")");
        }
        tvBooking.setText(getString(R.string.label_related_booking_value, bookingLabel.isEmpty() ? "-" : bookingLabel));
        btnViewBooking.setVisibility(complaint.getBookingId().isEmpty() ? View.GONE : View.VISIBLE);

        if (!complaint.getHandledByName().isEmpty() || !complaint.getResolvedAt().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            if (!complaint.getHandledByName().isEmpty()) {
                sb.append("Handled by ").append(complaint.getHandledByName());
            }
            if (!complaint.getResolvedAt().isEmpty()) {
                String resolved = complaint.getResolvedAt().length() >= 10
                        ? complaint.getResolvedAt().substring(0, 10)
                        : complaint.getResolvedAt();
                if (sb.length() > 0) {
                    sb.append(" • ");
                }
                sb.append("Resolved: ").append(resolved);
            }
            tvHandled.setText(sb.toString());
            tvHandled.setVisibility(View.VISIBLE);
        } else {
            tvHandled.setVisibility(View.GONE);
        }

        String status = complaint.getStatus();
        tvStatus.setText(status);
        applyStatusStyle(tvStatus, status);

        selectedStatus = status;
        for (String option : STATUS_OPTIONS) {
            if (option.equalsIgnoreCase(status)) {
                selectedStatus = option;
                break;
            }
        }
        actvStatus.setText(selectedStatus, false);
        etAdminNotes.setText(complaint.getAdminNotes());
        etResolution.setText(complaint.getResolutionSummary());

        boolean isClosed = Constants.COMPLAINT_RESOLVED.equalsIgnoreCase(status)
                || Constants.COMPLAINT_REJECTED.equalsIgnoreCase(status);
        btnSave.setEnabled(!isClosed);
        actvStatus.setEnabled(!isClosed);
        etAdminNotes.setEnabled(!isClosed);
        etResolution.setEnabled(!isClosed);
        if (tvClosedLocked != null) {
            tvClosedLocked.setVisibility(isClosed ? View.VISIBLE : View.GONE);
        }

        if (containerEvidence != null && cardEvidence != null) {
            containerEvidence.removeAllViews();
            java.util.List<DisputeApiDtos.EvidenceItem> evList = complaint.getEvidence();
            cardEvidence.setVisibility(evList.isEmpty() ? View.GONE : View.VISIBLE);
            for (DisputeApiDtos.EvidenceItem ev : evList) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, 6, 0, 6);

                TextView label = new TextView(this);
                label.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                String roleTag = ev.getUploaderRole().replace('_', ' ');
                String cap = ev.getCaption().isEmpty() ? "Evidence" : ev.getCaption();
                label.setText(cap + (roleTag.isEmpty() ? "" : " (" + roleTag + ")"));
                label.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                label.setTextSize(13f);
                row.addView(label);

                if (!ev.getUrl().isEmpty()) {
                    MaterialButton btnOpen = new MaterialButton(this, null, android.R.attr.borderlessButtonStyle);
                    btnOpen.setText(R.string.open_document);
                    btnOpen.setTextSize(12f);
                    btnOpen.setOnClickListener(v -> {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ev.getUrl())));
                        } catch (Exception ignored) {
                        }
                    });
                    row.addView(btnOpen);
                }
                containerEvidence.addView(row);
            }
        }

        if (containerHistory != null && cardHistory != null) {
            containerHistory.removeAllViews();
            java.util.List<DisputeApiDtos.HistoryItem> histList = complaint.getHistory();
            cardHistory.setVisibility(histList.isEmpty() ? View.GONE : View.VISIBLE);
            for (DisputeApiDtos.HistoryItem item : histList) {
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

                String when = item.getCreatedAt().length() >= 10 ? item.getCreatedAt().substring(0, 10) : item.getCreatedAt();
                TextView title = new TextView(this);
                title.setText(item.getStatus() + (when.isEmpty() ? "" : " • " + when));
                title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                title.setTextSize(13f);
                title.setTypeface(null, Typeface.BOLD);
                col.addView(title);

                if (!item.getNote().isEmpty()) {
                    TextView note = new TextView(this);
                    note.setText(item.getNote());
                    note.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                    note.setTextSize(12f);
                    col.addView(note);
                }

                row.addView(dot);
                row.addView(col);
                containerHistory.addView(row);
            }
        }
    }

    private void applyStatusStyle(TextView badge, String status) {
        int bgColor;
        int textColor;
        if (Constants.COMPLAINT_RESOLVED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_completed_bg;
            textColor = R.color.status_completed_text;
        } else if (Constants.COMPLAINT_REJECTED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
        } else if (Constants.COMPLAINT_UNDER_REVIEW.equalsIgnoreCase(status)) {
            bgColor = R.color.status_in_progress_bg;
            textColor = R.color.status_in_progress_text;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
        }
        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(this, bgColor)));
        badge.setTextColor(ContextCompat.getColor(this, textColor));
    }

    @Override
    protected void onDestroy() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (updateCall != null) {
            updateCall.cancel();
        }
        super.onDestroy();
    }
}
