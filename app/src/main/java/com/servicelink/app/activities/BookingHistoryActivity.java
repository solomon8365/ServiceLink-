package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.BookingAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Displays customer booking history from GET /api/bookings/my (with status filters and pagination).
 */
public class BookingHistoryActivity extends AppCompatActivity {

    private BookingAdapter bookingAdapter;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private MaterialButton btnLoadMore;
    private LinearLayout emptyStateContainer;

    private BookingRepository bookingRepository;
    private String selectedStatus = "All";
    private int currentPage = 1;
    private boolean hasMorePages = false;
    private Call<CustomerApiResponses.BookingsResponse> bookingsCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(
                this,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER
        );
        if (currentUser == null) {
            return;
        }
        if (Constants.ROLE_PROVIDER.equals(Constants.normalizeRole(currentUser.getRole()))) {
            startActivity(new Intent(this, ProviderBookingsActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_booking_history);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingRepository = new BookingRepository(this);

        TextView tvHeader = findViewById(R.id.tvBookingHistoryHeader);
        tvHeader.setText(R.string.booking_history_title);

        swipeRefreshLayout = findViewById(R.id.swipeBookingHistory);
        progressBar = findViewById(R.id.progressBookingHistory);
        cardError = findViewById(R.id.cardBookingHistoryError);
        tvError = findViewById(R.id.tvBookingHistoryError);
        MaterialButton btnRetry = findViewById(R.id.btnBookingHistoryRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreBookings);
        ChipGroup chipGroup = findViewById(R.id.chipGroupBookingStatus);
        RecyclerView rvBookings = findViewById(R.id.rvBookingHistory);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_bookings_title);
        tvEmptyMessage.setText(R.string.empty_bookings_message);

        rvBookings.setLayoutManager(new LinearLayoutManager(this));
        bookingAdapter = new BookingAdapter(new ArrayList<>(), false, new BookingAdapter.OnBookingActionListener() {
            @Override
            public void onViewDetails(Booking booking) {
                Intent intent = new Intent(BookingHistoryActivity.this, BookingDetailsActivity.class);
                intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                intent.putExtra(Constants.EXTRA_BOOKING, booking);
                startActivity(intent);
            }

            @Override
            public void onAcceptBooking(Booking booking) {
                // Provider actions are handled in ProviderBookingsActivity.
            }

            @Override
            public void onRejectBooking(Booking booking) {
                // Provider actions are handled in ProviderBookingsActivity.
            }
        });
        rvBookings.setAdapter(bookingAdapter);

        populateStatusChips(chipGroup);

        btnRetry.setOnClickListener(v -> loadCustomerBookings(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadCustomerBookings(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadCustomerBookings(currentPage + 1, true);
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavBookings);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_CUSTOMER, R.id.nav_customer_bookings);

        loadCustomerBookings(1, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        loadCustomerBookings(1, false);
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
                loadCustomerBookings(1, false);
            });
            chipGroup.addView(chip);
        }
    }

    private void loadCustomerBookings(int page, boolean append) {
        if (bookingsCall != null) {
            bookingsCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        if (!append) {
            btnLoadMore.setVisibility(View.GONE);
        }

        boolean showAll = selectedStatus.equalsIgnoreCase(getString(R.string.status_all));
        String statusQuery = showAll ? null : selectedStatus;

        bookingsCall = bookingRepository.getMyBookings(
                statusQuery,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new BookingRepository.BookingsCallback() {
                    @Override
                    public void onSuccess(List<Booking> bookings, CustomerApiResponses.PaginationInfo pagination) {
                        bookingsCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        currentPage = pagination != null ? pagination.getPage() : page;
                        hasMorePages = pagination != null && pagination.hasMore();
                        btnLoadMore.setVisibility(hasMorePages ? View.VISIBLE : View.GONE);

                        if (append) {
                            bookingAdapter.appendItems(bookings);
                        } else {
                            bookingAdapter.updateItems(bookings);
                        }
                        emptyStateContainer.setVisibility(bookingAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        bookingsCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                        if (bookingAdapter.getItemCount() == 0) {
                            emptyStateContainer.setVisibility(View.VISIBLE);
                        }
                    }
                }
        );
    }

    @Override
    protected void onDestroy() {
        if (bookingsCall != null) {
            bookingsCall.cancel();
        }
        super.onDestroy();
    }
}
