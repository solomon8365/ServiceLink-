package com.servicelink.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.repositories.ComplaintRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Displays booking request details and allows the owning Service Provider to confirm
 * Accept / Reject (with required reason) and advance booking lifecycle (In Progress -> Completed).
 */
public class ProviderBookingDetailsActivity extends AppCompatActivity {

    private BookingRepository bookingRepository;
    private ComplaintRepository complaintRepository;
    private final java.util.List<DisputeApiDtos.EvidencePayload> pendingCompletionEvidence = new java.util.ArrayList<>();
    private final ActivityResultLauncher<String> pickCompletionEvidenceLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null && complaintRepository != null) {
                    setActionLoading(true);
                    complaintRepository.uploadEvidenceImage(uri, "Completion evidence", new ComplaintRepository.EvidenceUploadCallback() {
                        @Override
                        public void onSuccess(DisputeApiDtos.EvidencePayload payload) {
                            setActionLoading(false);
                            pendingCompletionEvidence.add(payload);
                            Toast.makeText(ProviderBookingDetailsActivity.this, R.string.provider_photo_evidence_attached, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            setActionLoading(false);
                            Toast.makeText(ProviderBookingDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
    );
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvCategory;
    private TextView tvStatus;
    private TextView tvService;
    private TextView tvPrice;
    private TextView tvCustomer;
    private TextView tvDateTime;
    private TextView tvLocation;
    private TextView tvNotes;
    private TextView tvRejectionReason;
    private MaterialCardView cardHistory;
    private LinearLayout containerHistory;
    private LinearLayout layoutPendingActions;
    private MaterialButton btnReject;
    private MaterialButton btnAccept;
    private MaterialButton btnAdvance;
    private MaterialButton btnCancel;

    private String bookingId = "";
    private Booking currentBooking;
    private Call<CustomerApiResponses.BookingDetailResponse> detailCall;
    private Call<CustomerApiResponses.BookingDetailResponse> actionCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_provider_booking_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingRepository = new BookingRepository(this);
        complaintRepository = new ComplaintRepository(this);

        currentBooking = (Booking) getIntent().getSerializableExtra(Constants.EXTRA_BOOKING);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_BOOKING_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            bookingId = passedId.trim();
        } else if (currentBooking != null) {
            bookingId = currentBooking.getId();
        }

        if (bookingId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnProviderBookingDetailsBack);
        swipeRefreshLayout = findViewById(R.id.swipeProviderBookingDetails);
        progressBar = findViewById(R.id.progressProviderBookingDetails);
        cardError = findViewById(R.id.cardProviderBookingDetailsError);
        tvError = findViewById(R.id.tvProviderBookingDetailsError);
        MaterialButton btnRetry = findViewById(R.id.btnProviderBookingDetailsRetry);

        tvCategory = findViewById(R.id.tvProviderDetailCategory);
        tvStatus = findViewById(R.id.tvProviderDetailStatus);
        tvService = findViewById(R.id.tvProviderDetailService);
        tvPrice = findViewById(R.id.tvProviderDetailPrice);
        tvCustomer = findViewById(R.id.tvProviderDetailCustomer);
        tvDateTime = findViewById(R.id.tvProviderDetailDateTime);
        tvLocation = findViewById(R.id.tvProviderDetailLocation);
        tvNotes = findViewById(R.id.tvProviderDetailNotes);
        tvRejectionReason = findViewById(R.id.tvProviderDetailRejectionReason);
        cardHistory = findViewById(R.id.cardProviderStatusHistory);
        containerHistory = findViewById(R.id.containerProviderStatusHistory);
        layoutPendingActions = findViewById(R.id.layoutProviderPendingActions);
        btnReject = findViewById(R.id.btnProviderDetailReject);
        btnAccept = findViewById(R.id.btnProviderDetailAccept);
        btnAdvance = findViewById(R.id.btnProviderDetailAdvance);
        btnCancel = findViewById(R.id.btnProviderDetailCancel);
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> showCancelDialog());
        }

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadDetails);

        btnAccept.setOnClickListener(v -> confirmAccept());
        btnReject.setOnClickListener(v -> confirmReject());
        btnAdvance.setOnClickListener(v -> confirmAdvanceStatus());

        if (currentBooking != null) {
            bindBooking(currentBooking);
        }
        loadDetails();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
    }

    private void loadDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        detailCall = bookingRepository.getProviderBookingDetails(bookingId, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (booking != null) {
                    currentBooking = booking;
                    bindBooking(booking);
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

    private void confirmAccept() {
        if (currentBooking == null || !currentBooking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_accept_title)
                .setMessage(getString(
                        R.string.confirm_accept_message,
                        currentBooking.getServiceTitle(),
                        currentBooking.getCustomerName()
                ))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performAccept())
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmReject() {
        if (currentBooking == null || !currentBooking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.reject_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_reject_title)
                .setMessage(getString(
                        R.string.confirm_reject_message,
                        currentBooking.getCustomerName(),
                        currentBooking.getServiceTitle()
                ))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString().trim();
                    if (!ValidationUtils.isNonEmpty(reason)) {
                        Toast.makeText(this, R.string.error_reject_reason_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    performReject(reason);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmAdvanceStatus() {
        if (currentBooking == null || actionCall != null) {
            return;
        }
        String nextStatus = currentBooking.getNextProviderStatus();
        if (nextStatus == null) {
            return;
        }
        if (Constants.STATUS_COMPLETED.equals(nextStatus)) {
            EditText noteInput = new EditText(this);
            noteInput.setHint(R.string.complete_service_note_hint);
            int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
            noteInput.setPadding(pad, pad / 2, pad, pad / 2);

            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.complete_service_title)
                    .setView(noteInput)
                    .setNeutralButton(R.string.complete_service_attach_photo, (dialog, which) ->
                            pickCompletionEvidenceLauncher.launch("image/*"))
                    .setPositiveButton(R.string.complete_service_confirm, (dialog, which) -> {
                        String note = noteInput.getText() == null ? "" : noteInput.getText().toString().trim();
                        setActionLoading(true);
                        actionCall = bookingRepository.completeBookingWithEvidence(
                                bookingId,
                                note,
                                new java.util.ArrayList<>(pendingCompletionEvidence),
                                createMutationCallback()
                        );
                        pendingCompletionEvidence.clear();
                    })
                    .setNegativeButton(R.string.action_dismiss, null)
                    .show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_status_title)
                .setMessage(getString(R.string.confirm_status_message, currentBooking.getServiceTitle(), nextStatus))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performStatusUpdate(nextStatus))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performAccept() {
        setActionLoading(true);
        actionCall = bookingRepository.acceptProviderBooking(bookingId, createMutationCallback());
    }

    private void performReject(String reason) {
        setActionLoading(true);
        actionCall = bookingRepository.rejectProviderBooking(bookingId, reason, createMutationCallback());
    }

    private void performStatusUpdate(String nextStatus) {
        setActionLoading(true);
        actionCall = bookingRepository.updateProviderBookingStatus(
                bookingId,
                nextStatus,
                "",
                createMutationCallback()
        );
    }

    private BookingRepository.BookingActionCallback createMutationCallback() {
        return new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                actionCall = null;
                setActionLoading(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderBookingDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                if (booking != null) {
                    currentBooking = booking;
                    bindBooking(booking);
                }
                loadDetails();
            }

            @Override
            public void onError(String message, int statusCode) {
                actionCall = null;
                setActionLoading(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        };
    }

    private void setActionLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            cardError.setVisibility(View.GONE);
        }
        btnAccept.setEnabled(!loading);
        btnReject.setEnabled(!loading);
        btnAdvance.setEnabled(!loading);
        if (btnCancel != null) {
            btnCancel.setEnabled(!loading);
        }
    }

    private void bindBooking(Booking booking) {
        if (booking == null) {
            return;
        }
        tvCategory.setText(booking.getCategoryName().toUpperCase(Locale.ROOT));
        tvService.setText(booking.getServiceTitle());
        tvPrice.setText(com.servicelink.app.utils.CurrencyFormatter.format(booking.getPrice(), booking.getCurrency()));
        String customerName = booking.getCustomerName().isEmpty() ? "-" : booking.getCustomerName();
        tvCustomer.setText(getString(R.string.customer_contact_note, customerName));
        String dateTimeText = booking.getBookingDate() + " • " + booking.getPreferredTime();
        if (!booking.getRescheduledFromDate().isEmpty()) {
            dateTimeText += "\n" + getString(
                    R.string.rescheduled_from_display,
                    booking.getRescheduledFromDate(),
                    booking.getRescheduledFromTime()
            );
        }
        tvDateTime.setText(dateTimeText);
        tvLocation.setText(getString(R.string.label_location_value, booking.getLocation().isEmpty() ? "-" : booking.getLocation()));
        tvNotes.setText(getString(R.string.label_notes_value, booking.getNotes().isEmpty() ? "-" : booking.getNotes()));

        if (booking.getRejectionReason().isEmpty()) {
            tvRejectionReason.setVisibility(View.GONE);
        } else {
            tvRejectionReason.setVisibility(View.VISIBLE);
            tvRejectionReason.setText(getString(R.string.rejection_reason_display, booking.getRejectionReason()));
        }

        tvStatus.setText(booking.getStatus());
        applyStatusStyle(tvStatus, booking.getStatus());

        MaterialButton btnMessage = findViewById(R.id.btnProviderDetailMessage);
        if (btnMessage != null && !booking.getId().isEmpty()) {
            btnMessage.setVisibility(View.VISIBLE);
            btnMessage.setOnClickListener(v -> {
                Intent chatIntent = new Intent(this, ChatActivity.class);
                chatIntent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                chatIntent.putExtra(Constants.EXTRA_CONVERSATION_TITLE, booking.getCustomerName());
                startActivity(chatIntent);
            });
        }

        // Status history timeline
        List<Booking.StatusHistoryItem> history = booking.getStatusHistory();
        if (history.isEmpty()) {
            cardHistory.setVisibility(View.GONE);
        } else {
            cardHistory.setVisibility(View.VISIBLE);
            containerHistory.removeAllViews();
            for (Booking.StatusHistoryItem item : history) {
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

                LinearLayout textCol = new LinearLayout(this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                String time = item.getCreatedAt().length() >= 10
                        ? item.getCreatedAt().substring(0, 10)
                        : item.getCreatedAt();
                TextView title = new TextView(this);
                title.setText(item.getStatus() + (time.isEmpty() ? "" : " • " + time));
                title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                title.setTextSize(13f);
                title.setTypeface(null, Typeface.BOLD);
                textCol.addView(title);

                if (!item.getNote().isEmpty()) {
                    TextView noteView = new TextView(this);
                    noteView.setText(item.getNote());
                    noteView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                    noteView.setTextSize(12f);
                    textCol.addView(noteView);
                }

                row.addView(dot);
                row.addView(textCol);
                containerHistory.addView(row);
            }
        }

        // Strict provider lifecycle transitions
        if (booking.canProviderAcceptOrReject()) {
            layoutPendingActions.setVisibility(View.VISIBLE);
            btnAdvance.setVisibility(View.GONE);
            if (btnCancel != null) {
                btnCancel.setVisibility(View.GONE);
            }
        } else {
            layoutPendingActions.setVisibility(View.GONE);
            String nextStatus = booking.getNextProviderStatus();
            if (Constants.STATUS_IN_PROGRESS.equals(nextStatus)) {
                btnAdvance.setVisibility(View.VISIBLE);
                btnAdvance.setText(R.string.action_start_service);
            } else if (Constants.STATUS_COMPLETED.equals(nextStatus)) {
                btnAdvance.setVisibility(View.VISIBLE);
                btnAdvance.setText(R.string.action_mark_completed);
            } else {
                btnAdvance.setVisibility(View.GONE);
            }
            if (btnCancel != null) {
                btnCancel.setVisibility(
                        Constants.STATUS_ACCEPTED.equalsIgnoreCase(booking.getStatus()) ? View.VISIBLE : View.GONE
                );
            }
        }
    }

    private void showCancelDialog() {
        if (currentBooking == null || actionCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.provider_cancel_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.provider_cancel_title)
                .setView(reasonInput)
                .setPositiveButton(R.string.provider_cancel_booking, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString().trim();
                    if (reason.isEmpty()) {
                        Toast.makeText(this, R.string.provider_cancel_reason_hint, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    setActionLoading(true);
                    actionCall = bookingRepository.cancelProviderBooking(bookingId, reason, createMutationCallback());
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void applyStatusStyle(TextView badge, String status) {
        int bgColorRes;
        int textColorRes;

        if (Constants.STATUS_ACCEPTED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_accepted_bg;
            textColorRes = R.color.status_accepted_text;
        } else if (Constants.STATUS_REJECTED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
        } else if (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_in_progress_bg;
            textColorRes = R.color.status_in_progress_text;
        } else if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_completed_bg;
            textColorRes = R.color.status_completed_text;
        } else if (Constants.STATUS_CANCELLED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_cancelled_bg;
            textColorRes = R.color.status_cancelled_text;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
        }

        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes)));
        badge.setTextColor(ContextCompat.getColor(this, textColorRes));
    }

    @Override
    protected void onDestroy() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (actionCall != null) {
            actionCall.cancel();
        }
        super.onDestroy();
    }
}
