package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ProviderBookingAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Displays incoming booking requests for the authenticated Service Provider with status filters,
 * pagination, Accept/Reject actions, and detail navigation.
 */
public class ProviderBookingsActivity extends AppCompatActivity {

    private BookingRepository bookingRepository;
    private ProviderBookingAdapter adapter;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private MaterialButton btnLoadMore;
    private LinearLayout emptyStateContainer;

    private String selectedStatus = "All";
    private int currentPage = 1;
    private boolean hasMorePages = false;

    private Call<CustomerApiResponses.BookingsResponse> listCall;
    private Call<CustomerApiResponses.BookingDetailResponse> actionCall;

    private final ActivityResultLauncher<Intent> detailsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadBookings(1, false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_provider_bookings);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingRepository = new BookingRepository(this);

        swipeRefreshLayout = findViewById(R.id.swipeProviderBookings);
        progressBar = findViewById(R.id.progressProviderBookings);
        cardError = findViewById(R.id.cardProviderBookingsError);
        tvError = findViewById(R.id.tvProviderBookingsError);
        MaterialButton btnRetry = findViewById(R.id.btnProviderBookingsRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreProviderBookings);
        ChipGroup chipGroup = findViewById(R.id.chipGroupProviderBookingStatus);
        RecyclerView rvBookings = findViewById(R.id.rvProviderBookings);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_bookings_title);
        tvEmptyMessage.setText(R.string.empty_bookings_message);

        rvBookings.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProviderBookingAdapter(Collections.emptyList(), new ProviderBookingAdapter.OnProviderBookingListener() {
            @Override
            public void onViewDetails(Booking booking) {
                Intent intent = new Intent(ProviderBookingsActivity.this, ProviderBookingDetailsActivity.class);
                intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                intent.putExtra(Constants.EXTRA_BOOKING, booking);
                detailsLauncher.launch(intent);
            }

            @Override
            public void onAcceptBooking(Booking booking) {
                confirmAcceptBooking(booking);
            }

            @Override
            public void onRejectBooking(Booking booking) {
                confirmRejectBooking(booking);
            }
        });
        rvBookings.setAdapter(adapter);

        populateStatusChips(chipGroup);

        btnRetry.setOnClickListener(v -> loadBookings(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadBookings(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadBookings(currentPage + 1, true);
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavProviderBookings);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_PROVIDER, R.id.nav_provider_bookings);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) != null) {
            loadBookings(1, false);
        }
    }

    private void populateStatusChips(ChipGroup chipGroup) {
        String[] statuses = new String[]{
                getString(R.string.status_all),
                Constants.STATUS_PENDING,
                Constants.STATUS_ACCEPTED,
                Constants.STATUS_IN_PROGRESS,
                Constants.STATUS_COMPLETED,
                Constants.STATUS_REJECTED,
                Constants.STATUS_CANCELLED
        };
        selectedStatus = statuses[0];

        for (int i = 0; i < statuses.length; i++) {
            String status = statuses[i];
            Chip chip = new Chip(this);
            chip.setText(status);
            chip.setCheckable(true);
            chip.setClickable(true);
            if (i == 0) {
                chip.setChecked(true);
            }
            chip.setOnClickListener(v -> {
                selectedStatus = status;
                loadBookings(1, false);
            });
            chipGroup.addView(chip);
        }
    }

    private void loadBookings(int page, boolean append) {
        if (listCall != null) {
            listCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }
        if (!append) {
            btnLoadMore.setVisibility(View.GONE);
        }

        boolean showAll = selectedStatus.equalsIgnoreCase(getString(R.string.status_all));
        String statusQuery = showAll ? null : selectedStatus;

        listCall = bookingRepository.getProviderBookings(
                statusQuery,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new BookingRepository.BookingsCallback() {
                    @Override
                    public void onSuccess(List<Booking> bookings, CustomerApiResponses.PaginationInfo pagination) {
                        listCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        currentPage = pagination != null ? pagination.getPage() : page;
                        hasMorePages = pagination != null && pagination.hasMore();
                        btnLoadMore.setVisibility(hasMorePages ? View.VISIBLE : View.GONE);

                        if (append) {
                            adapter.appendItems(bookings);
                        } else {
                            adapter.updateItems(bookings);
                        }
                        emptyStateContainer.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        listCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                        if (adapter.getItemCount() == 0) {
                            emptyStateContainer.setVisibility(View.VISIBLE);
                        }
                    }
                }
        );
    }

    private void confirmAcceptBooking(Booking booking) {
        if (booking == null || !booking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_accept_title)
                .setMessage(getString(R.string.confirm_accept_message, booking.getServiceTitle(), booking.getCustomerName()))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performAccept(booking.getId()))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmRejectBooking(Booking booking) {
        if (booking == null || !booking.canProviderAcceptOrReject() || actionCall != null) {
            return;
        }
        EditText reasonInput = new EditText(this);
        reasonInput.setHint(R.string.reject_reason_hint);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        reasonInput.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.confirm_reject_title)
                .setMessage(getString(R.string.confirm_reject_message, booking.getCustomerName(), booking.getServiceTitle()))
                .setView(reasonInput)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> {
                    String reason = reasonInput.getText() == null ? "" : reasonInput.getText().toString().trim();
                    if (!ValidationUtils.isNonEmpty(reason)) {
                        Toast.makeText(this, R.string.error_reject_reason_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    performReject(booking.getId(), reason);
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performAccept(String bookingId) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        actionCall = bookingRepository.acceptProviderBooking(bookingId, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderBookingsActivity.this, message, Toast.LENGTH_SHORT).show();
                loadBookings(1, false);
            }

            @Override
            public void onError(String message, int statusCode) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void performReject(String bookingId, String reason) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        actionCall = bookingRepository.rejectProviderBooking(bookingId, reason, new BookingRepository.BookingActionCallback() {
            @Override
            public void onSuccess(Booking booking, String message) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ProviderBookingsActivity.this, message, Toast.LENGTH_SHORT).show();
                loadBookings(1, false);
            }

            @Override
            public void onError(String message, int statusCode) {
                actionCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) {
            listCall.cancel();
        }
        if (actionCall != null) {
            actionCall.cancel();
        }
        super.onDestroy();
    }
}
