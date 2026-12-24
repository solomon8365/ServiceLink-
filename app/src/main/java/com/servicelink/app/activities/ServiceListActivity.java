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
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ServiceAdapter;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.RecommendationSectionController;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Full service discovery, debounced search, category/price filtering, sorting, and pagination screen.
 */
public class ServiceListActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextInputEditText etSearch;
    private TextInputEditText etMaxPrice;
    private ChipGroup chipGroup;
    private MaterialButton btnSort;
    private MaterialButton btnLoadMore;
    private LinearLayout emptyStateContainer;

    private ServiceAdapter serviceAdapter;
    private RecommendationSectionController recommendationController;

    private String selectedCategoryId = "";
    private String selectedCategoryName = "";
    private String searchQuery = "";
    private String selectedSort = Constants.SORT_POPULAR;
    private Double maxPriceFilter = null;
    private int currentPage = 1;
    private boolean hasMorePages = false;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;
    private Call<CustomerApiResponses.CategoriesResponse> categoriesCall;
    private Call<CustomerApiResponses.ServicesResponse> servicesCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_service_list);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        recommendationController = new RecommendationSectionController(
                this, findViewById(R.id.main), serviceRepository, this::openRecommendationDetails);
        recommendationController.setTitle(R.string.section_recommended_services);

        String initialCategoryId = getIntent().getStringExtra(Constants.EXTRA_CATEGORY_ID);
        String initialCategoryName = getIntent().getStringExtra(Constants.EXTRA_CATEGORY_NAME);
        String initialQuery = getIntent().getStringExtra(Constants.EXTRA_SEARCH_QUERY);
        if (initialCategoryId != null) {
            selectedCategoryId = initialCategoryId;
        }
        if (initialCategoryName != null) {
            selectedCategoryName = initialCategoryName;
        }
        if (initialQuery != null) {
            searchQuery = initialQuery;
        }

        swipeRefreshLayout = findViewById(R.id.swipeServiceList);
        progressBar = findViewById(R.id.progressServiceList);
        cardError = findViewById(R.id.cardServiceListError);
        tvError = findViewById(R.id.tvServiceListError);
        MaterialButton btnRetry = findViewById(R.id.btnServiceListRetry);
        etSearch = findViewById(R.id.etServiceListSearch);
        etMaxPrice = findViewById(R.id.etMaxPriceFilter);
        MaterialButton btnApplyPrice = findViewById(R.id.btnApplyPriceFilter);
        chipGroup = findViewById(R.id.chipGroupCategories);
        btnSort = findViewById(R.id.btnSortServices);
        btnLoadMore = findViewById(R.id.btnLoadMoreServices);
        RecyclerView rvServices = findViewById(R.id.rvServiceList);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        MaterialButton btnEmptyAction = findViewById(R.id.btnEmptyAction);
        tvEmptyTitle.setText(R.string.empty_services_title);
        tvEmptyMessage.setText(R.string.empty_services_message);
        btnEmptyAction.setVisibility(View.VISIBLE);
        btnEmptyAction.setOnClickListener(v -> clearAllFilters());

        if (!searchQuery.isEmpty()) {
            etSearch.setText(searchQuery);
        }

        rvServices.setLayoutManager(new LinearLayoutManager(this));
        serviceAdapter = new ServiceAdapter(new ArrayList<>(), service -> {
            Intent intent = new Intent(this, ServiceDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_SERVICE_ID, service.getId());
            intent.putExtra(Constants.EXTRA_SERVICE, service);
            startActivity(intent);
        });
        rvServices.setAdapter(serviceAdapter);

        btnRetry.setOnClickListener(v -> {
            loadCategories();
            loadServices(1, false);
            loadRecommendations();
        });

        swipeRefreshLayout.setOnRefreshListener(() -> {
            loadServices(1, false);
            loadRecommendations();
        });

        btnSort.setOnClickListener(v -> showSortDialog());

        btnApplyPrice.setOnClickListener(v -> {
            String rawPrice = etMaxPrice.getText() == null ? "" : etMaxPrice.getText().toString().trim();
            if (rawPrice.isEmpty()) {
                maxPriceFilter = null;
            } else if (!com.servicelink.app.utils.ValidationUtils.isValidPrice(rawPrice)) {
                etMaxPrice.setError(getString(R.string.error_price_invalid));
                return;
            } else {
                maxPriceFilter = com.servicelink.app.utils.ValidationUtils.parsePriceOrDefault(rawPrice, 0.0);
                if (maxPriceFilter <= 0.0) {
                    etMaxPrice.setError(getString(R.string.error_price_invalid));
                    return;
                }
            }
            loadServices(1, false);
            loadRecommendations();
        });

        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadServices(currentPage + 1, true);
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim();
                scheduleDebouncedSearch();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavExplore);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_CUSTOMER, R.id.nav_customer_explore);

        loadCategories();
        loadServices(1, false);
        loadRecommendations();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
    }

    private void clearAllFilters() {
        selectedCategoryId = "";
        selectedCategoryName = "";
        searchQuery = "";
        maxPriceFilter = null;
        selectedSort = Constants.SORT_POPULAR;
        btnSort.setText(R.string.sort_popular);
        etSearch.setText("");
        etMaxPrice.setText("");
        if (chipGroup.getChildCount() > 0) {
            ((Chip) chipGroup.getChildAt(0)).setChecked(true);
        }
        loadServices(1, false);
        loadRecommendations();
    }

    private void loadRecommendations() {
        String categoryFilter = selectedCategoryId.isEmpty() ? null : selectedCategoryId;
        recommendationController.load(categoryFilter, null, null, maxPriceFilter);
    }

    private void openRecommendationDetails(ServiceRecommendation recommendation) {
        if (recommendation == null || recommendation.getService() == null) {
            return;
        }
        Intent intent = new Intent(this, ServiceDetailsActivity.class);
        intent.putExtra(Constants.EXTRA_SERVICE_ID, recommendation.getServiceId());
        intent.putExtra(Constants.EXTRA_SERVICE, recommendation.getService());
        startActivity(intent);
    }

    private void scheduleDebouncedSearch() {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
        }
        pendingSearchRunnable = () -> loadServices(1, false);
        searchHandler.postDelayed(pendingSearchRunnable, Constants.SEARCH_DEBOUNCE_MS);
    }

    private void showSortDialog() {
        final String[] labels = new String[]{
                getString(R.string.sort_popular),
                getString(R.string.sort_price_low),
                getString(R.string.sort_price_high),
                getString(R.string.sort_rating)
        };
        final String[] keys = new String[]{
                Constants.SORT_POPULAR,
                Constants.SORT_PRICE_ASC,
                Constants.SORT_PRICE_DESC,
                Constants.SORT_RATING
        };

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sort_label)
                .setItems(labels, (dialog, which) -> {
                    selectedSort = keys[which];
                    btnSort.setText(labels[which]);
                    loadServices(1, false);
                })
                .show();
    }

    private void loadCategories() {
        if (categoriesCall != null) {
            categoriesCall.cancel();
        }
        categoriesCall = serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> categories) {
                categoriesCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                populateCategoryChips(categories);
            }

            @Override
            public void onError(String message, int statusCode) {
                categoriesCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                populateCategoryChips(new ArrayList<>());
            }
        });
    }

    private void populateCategoryChips(List<Category> categories) {
        chipGroup.removeAllViews();

        Chip allChip = new Chip(this);
        allChip.setText(R.string.all_categories);
        allChip.setCheckable(true);
        allChip.setClickable(true);
        boolean anySelected = !selectedCategoryName.isEmpty() || !selectedCategoryId.isEmpty();
        allChip.setChecked(!anySelected);
        allChip.setOnClickListener(v -> {
            selectedCategoryId = "";
            selectedCategoryName = "";
            loadServices(1, false);
            loadRecommendations();
        });
        chipGroup.addView(allChip);

        for (Category category : categories) {
            Chip chip = new Chip(this);
            chip.setText(category.getName());
            chip.setCheckable(true);
            chip.setClickable(true);
            boolean matches = category.getName().equalsIgnoreCase(selectedCategoryName)
                    || (!selectedCategoryId.isEmpty() && category.getId().equalsIgnoreCase(selectedCategoryId));
            if (matches) {
                chip.setChecked(true);
            }
            chip.setOnClickListener(v -> {
                selectedCategoryId = category.getId();
                selectedCategoryName = category.getName();
                loadServices(1, false);
                loadRecommendations();
            });
            chipGroup.addView(chip);
        }
    }

    private void loadServices(int page, boolean append) {
        if (servicesCall != null) {
            servicesCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        if (!append) {
            btnLoadMore.setVisibility(View.GONE);
        }

        servicesCall = serviceRepository.getServices(
                searchQuery,
                selectedCategoryId,
                selectedCategoryName,
                null,
                maxPriceFilter,
                selectedSort,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                null,
                new ServiceRepository.ServicesCallback() {
                    @Override
                    public void onSuccess(List<Service> services, CustomerApiResponses.PaginationInfo pagination) {
                        servicesCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        currentPage = pagination != null ? pagination.getPage() : page;
                        hasMorePages = pagination != null && pagination.hasMore();
                        btnLoadMore.setVisibility(hasMorePages ? View.VISIBLE : View.GONE);

                        if (append) {
                            serviceAdapter.appendItems(services);
                        } else {
                            serviceAdapter.updateItems(services);
                        }
                        emptyStateContainer.setVisibility(serviceAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        servicesCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                        if (serviceAdapter.getItemCount() == 0) {
                            emptyStateContainer.setVisibility(View.VISIBLE);
                        }
                    }
                }
        );
    }

    @Override
    protected void onDestroy() {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
        }
        if (categoriesCall != null) {
            categoriesCall.cancel();
        }
        if (servicesCall != null) {
            servicesCall.cancel();
        }
        if (recommendationController != null) {
            recommendationController.cancel();
        }
        super.onDestroy();
    }
}
