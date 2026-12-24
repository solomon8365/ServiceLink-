package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.adapters.AdminBookingAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.repositories.AdminRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Read-only Administrator system booking monitoring screen with search, status filters, and pagination.
 */
public class AdminBookingsActivity extends AppCompatActivity {

    private AdminRepository adminRepository;
    private AdminBookingAdapter adapter;

    private TextInputEditText etSearch;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private MaterialButton btnLoadMore;
    private LinearLayout emptyStateContainer;

    private String selectedStatusFilter = null;
    private int currentPage = 1;
    private boolean hasMorePages = false;
    private Call<CustomerApiResponses.BookingsResponse> listCall;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_bookings);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        adminRepository = new AdminRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAdminBookingsBack);
        etSearch = findViewById(R.id.etAdminBookingsSearch);
        ChipGroup chipGroupStatus = findViewById(R.id.chipGroupAdminBookingStatus);
        swipeRefreshLayout = findViewById(R.id.swipeAdminBookings);
        progressBar = findViewById(R.id.progressAdminBookings);
        cardError = findViewById(R.id.cardAdminBookingsError);
        tvError = findViewById(R.id.tvAdminBookingsError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminBookingsRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreAdminBookings);
        RecyclerView rvBookings = findViewById(R.id.rvAdminBookings);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_admin_bookings_title);
        tvEmptyMessage.setText(R.string.empty_admin_bookings_message);

        rvBookings.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminBookingAdapter(Collections.emptyList(), booking -> {
            Intent intent = new Intent(AdminBookingsActivity.this, BookingDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
            intent.putExtra(Constants.EXTRA_BOOKING, booking);
            intent.putExtra(Constants.EXTRA_READ_ONLY, true);
            startActivity(intent);
        });
        rvBookings.setAdapter(adapter);

        populateStatusChips(chipGroupStatus);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                searchRunnable = () -> loadBookings(1, false);
                searchHandler.postDelayed(searchRunnable, Constants.SEARCH_DEBOUNCE_MS);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadBookings(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadBookings(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadBookings(currentPage + 1, true);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
            loadBookings(1, false);
        }
    }

    private void populateStatusChips(ChipGroup chipGroup) {
        String[] labels = new String[]{
                getString(R.string.status_all),
                getString(R.string.status_pending),
                getString(R.string.status_accepted),
                getString(R.string.status_in_progress),
                getString(R.string.status_completed),
                getString(R.string.status_rejected),
                getString(R.string.status_cancelled)
        };
        String[] values = new String[]{
                null,
                Constants.STATUS_PENDING,
                Constants.STATUS_ACCEPTED,
                Constants.STATUS_IN_PROGRESS,
                Constants.STATUS_COMPLETED,
                Constants.STATUS_REJECTED,
                Constants.STATUS_CANCELLED
        };

        for (int i = 0; i < labels.length; i++) {
            final String statusVal = values[i];
            Chip chip = new Chip(this);
            chip.setText(labels[i]);
            chip.setCheckable(true);
            chip.setClickable(true);
            if (i == 0) {
                chip.setChecked(true);
            }
            chip.setOnClickListener(v -> {
                selectedStatusFilter = statusVal;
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

        String query = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();

        listCall = adminRepository.getAdminBookings(
                query,
                selectedStatusFilter,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new AdminRepository.BookingsCallback() {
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

    @Override
    protected void onDestroy() {
        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
        if (listCall != null) {
            listCall.cancel();
        }
        super.onDestroy();
    }
}
