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
import com.servicelink.app.adapters.AdminProviderAdapter;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Administrator service provider directory and verification review queue.
 */
public class AdminProvidersActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private AdminProviderAdapter adapter;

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
    private Call<AdminApiResponses.ProvidersListResponse> listCall;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private final ActivityResultLauncher<Intent> verifyLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadProviders(1, false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_providers);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);

        etSearch = findViewById(R.id.etAdminProvidersSearch);
        ChipGroup chipGroupStatus = findViewById(R.id.chipGroupProviderStatus);
        swipeRefreshLayout = findViewById(R.id.swipeAdminProviders);
        progressBar = findViewById(R.id.progressAdminProviders);
        cardError = findViewById(R.id.cardAdminProvidersError);
        tvError = findViewById(R.id.tvAdminProvidersError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminProvidersRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreAdminProviders);
        RecyclerView rvProviders = findViewById(R.id.rvAdminProviders);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_providers_title);
        tvEmptyMessage.setText(R.string.empty_providers_message);

        rvProviders.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminProviderAdapter(Collections.emptyList(), provider -> {
            Intent intent = new Intent(AdminProvidersActivity.this, ProviderVerificationActivity.class);
            intent.putExtra(Constants.EXTRA_PROVIDER_ID, provider.getId());
            intent.putExtra(Constants.EXTRA_PROVIDER, provider);
            verifyLauncher.launch(intent);
        });
        rvProviders.setAdapter(adapter);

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
                searchRunnable = () -> loadProviders(1, false);
                searchHandler.postDelayed(searchRunnable, Constants.SEARCH_DEBOUNCE_MS);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnRetry.setOnClickListener(v -> loadProviders(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadProviders(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadProviders(currentPage + 1, true);
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavAdminProviders);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_ADMIN, R.id.nav_admin_providers);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
            loadProviders(1, false);
        }
    }

    private void populateStatusChips(ChipGroup chipGroup) {
        String[] labels = new String[]{
                getString(R.string.status_all),
                getString(R.string.status_pending),
                getString(R.string.verified_provider),
                getString(R.string.status_rejected),
                getString(R.string.filter_unverified)
        };
        String[] values = new String[]{
                null,
                Constants.VERIFICATION_PENDING,
                Constants.VERIFICATION_VERIFIED,
                Constants.VERIFICATION_REJECTED,
                "unverified"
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
                loadProviders(1, false);
            });
            chipGroup.addView(chip);
        }
    }

    private void loadProviders(int page, boolean append) {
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

        listCall = providerRepository.getAdminProviders(
                query,
                selectedStatusFilter,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new ProviderRepository.AdminProvidersCallback() {
                    @Override
                    public void onSuccess(List<Provider> providers, CustomerApiResponses.PaginationInfo pagination) {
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
                            adapter.appendItems(providers);
                        } else {
                            adapter.updateItems(providers);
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
