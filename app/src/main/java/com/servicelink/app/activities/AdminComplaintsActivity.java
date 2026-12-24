package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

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
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.adapters.AdminComplaintAdapter;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Complaint;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.repositories.ComplaintRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Administrator complaint & dispute queue with search, status filtering, and pagination.
 */
public class AdminComplaintsActivity extends AppCompatActivity {

    private ComplaintRepository complaintRepository;
    private AdminComplaintAdapter adapter;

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
    private Call<AdminApiResponses.ComplaintsResponse> listCall;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private final ActivityResultLauncher<Intent> detailsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadComplaints(1, false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_complaints);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        complaintRepository = new ComplaintRepository(this);

        etSearch = findViewById(R.id.etAdminComplaintsSearch);
        ChipGroup chipGroupStatus = findViewById(R.id.chipGroupComplaintStatus);
        swipeRefreshLayout = findViewById(R.id.swipeAdminComplaints);
        progressBar = findViewById(R.id.progressAdminComplaints);
        cardError = findViewById(R.id.cardAdminComplaintsError);
        tvError = findViewById(R.id.tvAdminComplaintsError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminComplaintsRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreAdminComplaints);
        RecyclerView rvComplaints = findViewById(R.id.rvAdminComplaints);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_complaints_title);
        tvEmptyMessage.setText(R.string.empty_complaints_message);

        rvComplaints.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminComplaintAdapter(Collections.emptyList(), complaint -> {
            Intent intent = new Intent(AdminComplaintsActivity.this, ComplaintDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_COMPLAINT_ID, complaint.getId());
            intent.putExtra(Constants.EXTRA_COMPLAINT, complaint);
            detailsLauncher.launch(intent);
        });
        rvComplaints.setAdapter(adapter);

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
                searchRunnable = () -> loadComplaints(1, false);
                searchHandler.postDelayed(searchRunnable, Constants.SEARCH_DEBOUNCE_MS);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnRetry.setOnClickListener(v -> loadComplaints(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadComplaints(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadComplaints(currentPage + 1, true);
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavAdminComplaints);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_ADMIN, R.id.nav_admin_complaints);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
            loadComplaints(1, false);
        }
    }

    private void populateStatusChips(ChipGroup chipGroup) {
        String[] labels = new String[]{
                getString(R.string.status_all),
                getString(R.string.complaint_status_open),
                getString(R.string.complaint_status_under_review),
                getString(R.string.complaint_status_resolved),
                getString(R.string.complaint_status_rejected)
        };
        String[] values = new String[]{
                null,
                Constants.COMPLAINT_OPEN,
                Constants.COMPLAINT_UNDER_REVIEW,
                Constants.COMPLAINT_RESOLVED,
                Constants.COMPLAINT_REJECTED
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
                loadComplaints(1, false);
            });
            chipGroup.addView(chip);
        }
    }

    private void loadComplaints(int page, boolean append) {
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

        listCall = complaintRepository.getComplaints(
                selectedStatusFilter,
                query,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new ComplaintRepository.ComplaintsCallback() {
                    @Override
                    public void onSuccess(List<Complaint> complaints, CustomerApiResponses.PaginationInfo pagination) {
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
                            adapter.appendItems(complaints);
                        } else {
                            adapter.updateItems(complaints);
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
