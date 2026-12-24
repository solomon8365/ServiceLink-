package com.servicelink.app.activities;

import android.app.DatePickerDialog;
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
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AdminRepository;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Displays complete booking details, status history, cancellation flow, and review trigger.
 */
public class BookingDetailsActivity extends AppCompatActivity {

    private BookingRepository bookingRepository;
    private ServiceRepository serviceRepository;
    private AdminRepository adminRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvCategory;
    private TextView tvStatus;
    private TextView tvService;
    private TextView tvPrice;
    private TextView tvParty;
    private TextView tvDateTime;
    private TextView tvLocation;
    private TextView tvNotes;
    private MaterialButton btnViewProvider;
    private MaterialCardView cardHistory;
    private LinearLayout containerHistory;
    private MaterialButton btnWriteReview;
    private TextView tvReviewSubmitted;
    private MaterialButton btnCancelBooking;
    private TextView tvNonCancellable;

    private Booking currentBooking;
    private String bookingId = "";
    private boolean customerRole = true;
    private boolean adminRole = false;
    private Call<CustomerApiResponses.BookingDetailResponse> detailCall;
    private Call<CustomerApiResponses.BookingDetailResponse> adminDetailCall;
    private MaterialButton btnRescheduleBooking;
    private MaterialButton btnConfirmCompletion;
    private MaterialButton btnReportIssue;
    private Call<CustomerApiResponses.BookingDetailResponse> cancelCall;
    private Call<CustomerApiResponses.BookingDetailResponse> rescheduleCall;
    private Call<CustomerApiResponses.BookingDetailResponse> confirmCall;

    private final ActivityResultLauncher<Intent> reviewLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    if (currentBooking != null) {
                        currentBooking.setHasReview(true);
                        bindBooking(currentBooking);
                    }
                    loadBookingDetails();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(
                this,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER,
                Constants.ROLE_ADMIN
        );
        if (currentUser == null) {
            return;
        }
        String normalizedRole = Constants.normalizeRole(currentUser.getRole());
        customerRole = Constants.ROLE_CUSTOMER.equals(normalizedRole);
        adminRole = Constants.ROLE_ADMIN.equals(normalizedRole);

        setContentView(R.layout.activity_booking_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingRepository = new BookingRepository(this);
        serviceRepository = new ServiceRepository(this);
        adminRepository = new AdminRepository(this);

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

        ImageButton btnBack = findViewById(R.id.btnBookingDetailsBack);
        swipeRefreshLayout = findViewById(R.id.swipeBookingDetails);
        progressBar = findViewById(R.id.progressBookingDetails);
        cardError = findViewById(R.id.cardBookingDetailsError);
        tvError = findViewById(R.id.tvBookingDetailsError);
        MaterialButton btnRetry = findViewById(R.id.btnBookingDetailsRetry);

        tvCategory = findViewById(R.id.tvBookingDetailCategory);
        tvStatus = findViewById(R.id.tvBookingDetailStatus);
        tvService = findViewById(R.id.tvBookingDetailService);
        tvPrice = findViewById(R.id.tvBookingDetailPrice);
        tvParty = findViewById(R.id.tvBookingDetailParty);
        tvDateTime = findViewById(R.id.tvBookingDetailDateTime);
        tvLocation = findViewById(R.id.tvBookingDetailLocation);
        tvNotes = findViewById(R.id.tvBookingDetailNotes);
        btnViewProvider = findViewById(R.id.btnBookingDetailProvider);
        cardHistory = findViewById(R.id.cardStatusHistory);
        containerHistory = findViewById(R.id.containerStatusHistory);
        btnWriteReview = findViewById(R.id.btnWriteReview);
        tvReviewSubmitted = findViewById(R.id.tvReviewSubmittedBadge);
        btnRescheduleBooking = findViewById(R.id.btnRescheduleBooking);
        btnConfirmCompletion = findViewById(R.id.btnConfirmCompletion);
        btnReportIssue = findViewById(R.id.btnReportIssue);
        btnCancelBooking = findViewById(R.id.btnCancelBooking);
        tvNonCancellable = findViewById(R.id.tvNonCancellableNote);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadBookingDetails());
        swipeRefreshLayout.setOnRefreshListener(this::loadBookingDetails);

        btnViewProvider.setOnClickListener(v -> {
            if (currentBooking == null || currentBooking.getProviderId().isEmpty()) {
                return;
            }
            Intent intent = new Intent(this, ProviderProfileActivity.class);
            intent.putExtra(Constants.EXTRA_PROVIDER_ID, currentBooking.getProviderId());
            startActivity(intent);
        });

        btnWriteReview.setOnClickListener(v -> {
            if (currentBooking == null || !currentBooking.isCanReview()) {
                return;
            }
            Intent intent = new Intent(this, ReviewActivity.class);
            intent.putExtra(Constants.EXTRA_BOOKING_ID, currentBooking.getId());
            intent.putExtra(Constants.EXTRA_BOOKING, currentBooking);
            reviewLauncher.launch(intent);
        });

        if (btnConfirmCompletion != null) {
            btnConfirmCompletion.setOnClickListener(v -> confirmServiceCompletion());
        }
        if (btnReportIssue != null) {
            btnReportIssue.setOnClickListener(v -> {
                if (currentBooking == null) {
                    return;
                }
                Intent intent = new Intent(this, ReportIssueActivity.class);
                intent.putExtra(Constants.EXTRA_BOOKING_ID, currentBooking.getId());
                reviewLauncher.launch(intent);
            });
        }
        if (btnRescheduleBooking != null) {
            btnRescheduleBooking.setOnClickListener(v -> showRescheduleDialog());
        }
        btnCancelBooking.setOnClickListener(v -> confirmCancellation());

        if (currentBooking != null) {
            bindBooking(currentBooking);
        }

        if (customerRole || adminRole) {
            loadBookingDetails();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(
                this,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER,
                Constants.ROLE_ADMIN
        );
    }

    private void loadBookingDetails() {
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (adminDetailCall != null) {
            adminDetailCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        if (adminRole) {
            adminDetailCall = adminRepository.getAdminBookingDetails(
                    bookingId,
                    new AdminRepository.BookingDetailCallback() {
                        @Override
                        public void onSuccess(Booking booking) {
                            adminDetailCall = null;
                            progressBar.setVisibility(View.GONE);
                            swipeRefreshLayout.setRefreshing(false);
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            currentBooking = booking;
                            bindBooking(booking);
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            adminDetailCall = null;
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
            return;
        }

        detailCall = bookingRepository.getBookingDetails(bookingId, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                currentBooking = booking;
                bindBooking(booking);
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

    private void confirmCancellation() {
        if (currentBooking == null || !currentBooking.isCanCancel() || cancelCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.booking_cancel_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_cancel_title)
                .setMessage(getString(R.string.confirm_cancel_message, currentBooking.getServiceTitle()))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString();
                    performCancellation(reason);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performCancellation(String reason) {
        if (cancelCall != null) {
            return;
        }
        btnCancelBooking.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        cancelCall = bookingRepository.cancelBooking(bookingId, reason, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                cancelCall = null;
                progressBar.setVisibility(View.GONE);
                btnCancelBooking.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(BookingDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                if (booking != null) {
                    currentBooking = booking;
                    bindBooking(booking);
                }
                loadBookingDetails();
            }

            @Override
            public void onError(String message, int statusCode) {
                cancelCall = null;
                progressBar.setVisibility(View.GONE);
                btnCancelBooking.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindBooking(Booking booking) {
        if (booking == null) {
            return;
        }
        tvCategory.setText(booking.getCategoryName().toUpperCase(Locale.ROOT));
        tvService.setText(booking.getServiceTitle());
        tvPrice.setText(com.servicelink.app.utils.CurrencyFormatter.format(booking.getPrice(), booking.getCurrency()));
        if (adminRole) {
            tvParty.setText(getString(R.string.label_booking_id_value, booking.getDisplayBookingId())
                    + "\nCustomer: " + (booking.getCustomerName().isEmpty() ? "-" : booking.getCustomerName())
                    + "\nProvider: " + (booking.getProviderName().isEmpty() ? "-" : booking.getProviderName()));
        } else {
            tvParty.setText(customerRole
                    ? "Provider: " + booking.getProviderName()
                    : "Customer: " + booking.getCustomerName());
        }
        String dateTimeText = booking.getBookingDate() + " • " + booking.getPreferredTime();
        if (!booking.getRescheduledFromDate().isEmpty()) {
            dateTimeText += "\n" + getString(
                    R.string.rescheduled_from_display,
                    booking.getRescheduledFromDate(),
                    booking.getRescheduledFromTime()
            );
        }
        tvDateTime.setText(dateTimeText);
        tvLocation.setText(getString(R.string.label_location_value, booking.getLocation()));

        StringBuilder notesBuilder = new StringBuilder("Notes: ");
        notesBuilder.append(booking.getNotes().isEmpty() ? "-" : booking.getNotes());
        if (!booking.getRejectionReason().isEmpty()) {
            notesBuilder.append("\nRejection Reason: ").append(booking.getRejectionReason());
        }
        if (!booking.getCancellationReason().isEmpty()) {
            notesBuilder.append("\nCancellation Reason: ").append(booking.getCancellationReason());
        }
        if (!booking.getCompletionNote().isEmpty()) {
            notesBuilder.append("\nCompletion Note: ").append(booking.getCompletionNote());
        }
        if (!"none".equalsIgnoreCase(booking.getQualityStatus())) {
            notesBuilder.append("\nQuality Status: ").append(booking.getQualityStatus().replace('_', ' '));
        }
        tvNotes.setText(notesBuilder.toString());

        tvStatus.setText(booking.getStatus());
        applyStatusStyle(tvStatus, booking.getStatus());

        btnViewProvider.setVisibility(customerRole && !booking.getProviderId().isEmpty() ? View.VISIBLE : View.GONE);

        MaterialButton btnMessage = findViewById(R.id.btnMessageProvider);
        if (btnMessage != null) {
            if (!adminRole && !booking.getId().isEmpty()) {
                btnMessage.setVisibility(View.VISIBLE);
                btnMessage.setOnClickListener(v -> {
                    Intent chatIntent = new Intent(this, ChatActivity.class);
                    chatIntent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                    String partyName = customerRole ? booking.getProviderName() : booking.getCustomerName();
                    chatIntent.putExtra(Constants.EXTRA_CONVERSATION_TITLE, partyName);
                    startActivity(chatIntent);
                });
            } else {
                btnMessage.setVisibility(View.GONE);
            }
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

        if (!customerRole) {
            if (btnConfirmCompletion != null) {
                btnConfirmCompletion.setVisibility(View.GONE);
            }
            if (btnReportIssue != null) {
                btnReportIssue.setVisibility(View.GONE);
            }
            if (btnRescheduleBooking != null) {
                btnRescheduleBooking.setVisibility(View.GONE);
            }
            btnCancelBooking.setVisibility(View.GONE);
            btnWriteReview.setVisibility(View.GONE);
            tvReviewSubmitted.setVisibility(View.GONE);
            tvNonCancellable.setVisibility(View.GONE);
            return;
        }

        if (btnConfirmCompletion != null) {
            btnConfirmCompletion.setVisibility(booking.isCanConfirmCompletion() ? View.VISIBLE : View.GONE);
        }
        if (btnReportIssue != null) {
            btnReportIssue.setVisibility(booking.isCanReportIssue() ? View.VISIBLE : View.GONE);
        }
        if (btnRescheduleBooking != null) {
            btnRescheduleBooking.setVisibility(booking.isCanReschedule() ? View.VISIBLE : View.GONE);
        }
        boolean cancellable = booking.isCanCancel();
        btnCancelBooking.setVisibility(cancellable ? View.VISIBLE : View.GONE);
        tvNonCancellable.setVisibility(!cancellable && !Constants.STATUS_COMPLETED.equalsIgnoreCase(booking.getStatus())
                && !Constants.STATUS_CANCELLED.equalsIgnoreCase(booking.getStatus())
                ? View.VISIBLE
                : View.GONE);

        if (booking.isHasReview()) {
            btnWriteReview.setVisibility(View.GONE);
            tvReviewSubmitted.setVisibility(View.VISIBLE);
        } else if (booking.isCanReview()) {
            btnWriteReview.setVisibility(View.VISIBLE);
            tvReviewSubmitted.setVisibility(View.GONE);
        } else {
            btnWriteReview.setVisibility(View.GONE);
            tvReviewSubmitted.setVisibility(View.GONE);
        }
    }

    private void showRescheduleDialog() {
        if (currentBooking == null || !currentBooking.isCanReschedule() || rescheduleCall != null) {
            return;
        }
        final Calendar cal = Calendar.getInstance();
        DatePickerDialog dateDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    String newDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    progressBar.setVisibility(View.VISIBLE);
                    serviceRepository.getServiceAvailability(
                            currentBooking.getServiceId(),
                            newDate,
                            new ServiceRepository.AvailabilityCallback() {
                                @Override
                                public void onSuccess(CustomerApiResponses.AvailabilityResponse availability) {
                                    progressBar.setVisibility(View.GONE);
                                    if (isFinishing() || isDestroyed()) {
                                        return;
                                    }
                                    List<String> slots = availability != null ? availability.getSlots() : null;
                                    if (slots == null || slots.isEmpty()) {
                                        Toast.makeText(BookingDetailsActivity.this, R.string.booking_no_slots, Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    CharSequence[] choices = slots.toArray(new CharSequence[0]);
                                    final int[] selectedIndex = {0};
                                    EditText reasonInput = new EditText(BookingDetailsActivity.this);
                                    reasonInput.setHint(R.string.reschedule_reason_hint);
                                    int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
                                    reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

                                    new MaterialAlertDialogBuilder(BookingDetailsActivity.this)
                                            .setTitle(getString(R.string.reschedule_title) + " (" + newDate + ")")
                                            .setSingleChoiceItems(choices, 0, (d, which) -> selectedIndex[0] = which)
                                            .setView(reasonInput)
                                            .setPositiveButton(R.string.action_reschedule, (d, which) -> {
                                                String slot = slots.get(Math.max(0, selectedIndex[0]));
                                                String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString();
                                                performReschedule(newDate, slot, reason);
                                            })
                                            .setNegativeButton(R.string.action_dismiss, null)
                                            .show();
                                }

                                @Override
                                public void onError(String message, int statusCode) {
                                    progressBar.setVisibility(View.GONE);
                                    Toast.makeText(BookingDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dateDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dateDialog.show();
    }

    private void performReschedule(String newDate, String newSlot, String reason) {
        if (rescheduleCall != null) {
            return;
        }
        if (btnRescheduleBooking != null) {
            btnRescheduleBooking.setEnabled(false);
        }
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        rescheduleCall = bookingRepository.rescheduleBooking(
                bookingId,
                newDate,
                newSlot,
                reason,
                new BookingRepository.BookingActionCallback() {
                    @Override
                    public void onSuccess(Booking booking, String message) {
                        rescheduleCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (btnRescheduleBooking != null) {
                            btnRescheduleBooking.setEnabled(true);
                        }
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(BookingDetailsActivity.this, message, Toast.LENGTH_LONG).show();
                        if (booking != null) {
                            currentBooking = booking;
                            bindBooking(booking);
                        }
                        loadBookingDetails();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        rescheduleCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (btnRescheduleBooking != null) {
                            btnRescheduleBooking.setEnabled(true);
                        }
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void confirmServiceCompletion() {
        if (currentBooking == null || !currentBooking.isCanConfirmCompletion() || confirmCall != null) {
            return;
        }
        if (btnConfirmCompletion != null) {
            btnConfirmCompletion.setEnabled(false);
        }
        progressBar.setVisibility(View.VISIBLE);
        confirmCall = bookingRepository.confirmBookingCompletion(bookingId, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                confirmCall = null;
                progressBar.setVisibility(View.GONE);
                if (btnConfirmCompletion != null) {
                    btnConfirmCompletion.setEnabled(true);
                }
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(BookingDetailsActivity.this, message, Toast.LENGTH_SHORT).show();
                if (booking != null) {
                    currentBooking = booking;
                    bindBooking(booking);
                }
                loadBookingDetails();
            }

            @Override
            public void onError(String message, int statusCode) {
                confirmCall = null;
                progressBar.setVisibility(View.GONE);
                if (btnConfirmCompletion != null) {
                    btnConfirmCompletion.setEnabled(true);
                }
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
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
        if (adminDetailCall != null) {
            adminDetailCall.cancel();
        }
        if (cancelCall != null) {
            cancelCall.cancel();
        }
        if (rescheduleCall != null) {
            rescheduleCall.cancel();
        }
        if (confirmCall != null) {
            confirmCall.cancel();
        }
        super.onDestroy();
    }
}
