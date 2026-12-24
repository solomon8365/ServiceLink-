package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.adapters.BookingAdapter;
import com.servicelink.app.adapters.CategoryAdapter;
import com.servicelink.app.adapters.ProviderAdapter;
import com.servicelink.app.adapters.ServiceAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.repositories.NotificationRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.NotificationHelper;
import com.servicelink.app.utils.RecommendationSectionController;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Customer home dashboard loading categories, popular/filtered services,
 * recommended providers, and upcoming bookings from the REST API.
 */
public class CustomerDashboardActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private BookingRepository bookingRepository;
    private NotificationRepository notificationRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressDashboard;
    private MaterialCardView cardDashboardError;
    private TextView tvDashboardError;
    private TextView tvWelcome;
    private TextView tvAvatar;
    private ImageView ivAvatar;
    private TextView tvNotificationBadge;
    private BottomNavigationView bottomNav;
    private TextInputEditText etSearch;
    private LinearLayout emptyStateContainer;
    private LinearLayout sectionRecommendedProviders;
    private TextView tvNoUpcomingBooking;

    private CategoryAdapter categoryAdapter;
    private ServiceAdapter serviceAdapter;
    private ProviderAdapter providerAdapter;
    private BookingAdapter bookingAdapter;
    private RecommendationSectionController recommendationController;

    private String selectedCategoryId = "";
    private String selectedCategoryName = "";
    private String searchQuery = "";
    private int pendingRequests = 0;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;

    private Call<CustomerApiResponses.CategoriesResponse> categoriesCall;
    private Call<CustomerApiResponses.ServicesResponse> servicesCall;
    private Call<CustomerApiResponses.ProvidersResponse> providersCall;
    private Call<CustomerApiResponses.BookingsResponse> bookingsCall;
    private Call<CustomerApiResponses.UnreadCountResponse> unreadCountCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_customer_dashboard);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        bookingRepository = new BookingRepository(this);
        notificationRepository = new NotificationRepository(this);
        recommendationController = new RecommendationSectionController(
                this, findViewById(R.id.main), serviceRepository, this::openRecommendationDetails);

        NotificationHelper.ensureChannels(this);
        NotificationHelper.requestNotificationPermissionIfNeeded(this);
        NotificationHelper.syncFcmTokenWithBackend(this);

        swipeRefreshLayout = findViewById(R.id.swipeCustomerDashboard);
        progressDashboard = findViewById(R.id.progressDashboard);
        cardDashboardError = findViewById(R.id.cardDashboardError);
        tvDashboardError = findViewById(R.id.tvDashboardError);
        MaterialButton btnDashboardRetry = findViewById(R.id.btnDashboardRetry);
        tvWelcome = findViewById(R.id.tvCustomerWelcome);
        FrameLayout frameAvatar = findViewById(R.id.frameDashboardAvatar);
        tvAvatar = findViewById(R.id.tvDashboardAvatar);
        ivAvatar = findViewById(R.id.ivDashboardAvatar);
        tvNotificationBadge = findViewById(R.id.tvCustomerNotificationBadge);
        ImageButton btnNotifications = findViewById(R.id.btnDashboardNotifications);
        etSearch = findViewById(R.id.etDashboardSearch);
        TextView tvClearCategory = findViewById(R.id.tvClearCategoryFilter);
        TextView tvViewAllServices = findViewById(R.id.tvViewAllServices);
        TextView tvViewAllBookings = findViewById(R.id.tvViewAllBookings);
        sectionRecommendedProviders = findViewById(R.id.sectionRecommendedProviders);
        tvNoUpcomingBooking = findViewById(R.id.tvNoUpcomingBooking);

        emptyStateContainer = findViewById(R.id.emptyStateContainer);
        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        MaterialButton btnEmptyAction = findViewById(R.id.btnEmptyAction);
        tvEmptyTitle.setText(R.string.empty_services_title);
        tvEmptyMessage.setText(R.string.empty_services_message);
        btnEmptyAction.setVisibility(View.VISIBLE);
        btnEmptyAction.setOnClickListener(v -> resetFiltersAndReload());

        bindUserHeader(currentUser);

        btnNotifications.setOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class))
        );
        frameAvatar.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class))
        );

        View cardOpenAssistant = findViewById(R.id.cardOpenAssistant);
        View btnOpenAssistant = findViewById(R.id.btnOpenAssistant);
        View.OnClickListener openAssistant = v ->
                startActivity(new Intent(this, ServiceAssistantActivity.class));
        if (cardOpenAssistant != null) {
            cardOpenAssistant.setOnClickListener(openAssistant);
        }
        if (btnOpenAssistant != null) {
            btnOpenAssistant.setOnClickListener(openAssistant);
        }
        View btnDashboardMessages = findViewById(R.id.btnDashboardMessages);
        if (btnDashboardMessages != null) {
            btnDashboardMessages.setOnClickListener(v ->
                    startActivity(new Intent(this, ConversationListActivity.class)));
        }
        View btnDashboardNearbyMap = findViewById(R.id.btnDashboardNearbyMap);
        View.OnClickListener openNearbyMap = v -> {
            Intent mapIntent = new Intent(this, ProviderMapActivity.class);
            mapIntent.putExtra(Constants.EXTRA_MAP_MODE, Constants.MAP_MODE_CUSTOMER_NEARBY);
            startActivity(mapIntent);
        };
        if (btnDashboardNearbyMap != null) {
            btnDashboardNearbyMap.setOnClickListener(openNearbyMap);
        }
        View btnChangeLocation = findViewById(R.id.btnChangeLocation);
        if (btnChangeLocation != null) {
            btnChangeLocation.setOnClickListener(openNearbyMap);
        }
        View tvViewProvidersMap = findViewById(R.id.tvViewProvidersMap);
        if (tvViewProvidersMap != null) {
            tvViewProvidersMap.setOnClickListener(openNearbyMap);
        }
        View btnDashboardPackages = findViewById(R.id.btnDashboardPackages);
        if (btnDashboardPackages != null) {
            btnDashboardPackages.setOnClickListener(v ->
                    startActivity(new Intent(this, PackageListActivity.class)));
        }

        btnDashboardRetry.setOnClickListener(v -> loadDashboardData());
        swipeRefreshLayout.setOnRefreshListener(this::loadDashboardData);

        tvClearCategory.setOnClickListener(v -> {
            selectedCategoryId = "";
            selectedCategoryName = "";
            categoryAdapter.setSelectedCategoryName("");
            loadServices();
            loadRecommendations();
        });

        tvViewAllServices.setOnClickListener(v -> {
            Intent intent = new Intent(this, ServiceListActivity.class);
            if (!selectedCategoryId.isEmpty()) {
                intent.putExtra(Constants.EXTRA_CATEGORY_ID, selectedCategoryId);
                intent.putExtra(Constants.EXTRA_CATEGORY_NAME, selectedCategoryName);
            }
            if (!searchQuery.isEmpty()) {
                intent.putExtra(Constants.EXTRA_SEARCH_QUERY, searchQuery);
            }
            startActivity(intent);
        });

        tvViewAllBookings.setOnClickListener(v -> {
            Intent intent = new Intent(this, BookingHistoryActivity.class);
            intent.putExtra(Constants.EXTRA_BOOKING_MODE, Constants.MODE_CUSTOMER_BOOKINGS);
            startActivity(intent);
        });

        // Categories 2-Column Grid RecyclerView
        RecyclerView rvCategories = findViewById(R.id.rvCategories);
        rvCategories.setLayoutManager(new GridLayoutManager(this, 2));
        categoryAdapter = new CategoryAdapter(new ArrayList<>(), category -> {
            if (category.getName().equalsIgnoreCase(selectedCategoryName)) {
                selectedCategoryId = "";
                selectedCategoryName = "";
            } else {
                selectedCategoryId = category.getId();
                selectedCategoryName = category.getName();
            }
            categoryAdapter.setSelectedCategoryName(selectedCategoryName);
            loadServices();
            loadRecommendations();
        });
        rvCategories.setAdapter(categoryAdapter);

        // Popular / Filtered Services RecyclerView
        RecyclerView rvServices = findViewById(R.id.rvPopularServices);
        rvServices.setLayoutManager(new LinearLayoutManager(this));
        serviceAdapter = new ServiceAdapter(new ArrayList<>(), this::openServiceDetails);
        rvServices.setAdapter(serviceAdapter);

        // Recommended Providers RecyclerView
        RecyclerView rvProviders = findViewById(R.id.rvRecommendedProviders);
        rvProviders.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        providerAdapter = new ProviderAdapter(new ArrayList<>(), this::openProviderProfile);
        rvProviders.setAdapter(providerAdapter);

        // Upcoming Bookings RecyclerView
        RecyclerView rvRecentBookings = findViewById(R.id.rvRecentBookings);
        rvRecentBookings.setLayoutManager(new LinearLayoutManager(this));
        bookingAdapter = new BookingAdapter(new ArrayList<>(), false, new BookingAdapter.OnBookingActionListener() {
            @Override
            public void onViewDetails(Booking booking) {
                openBookingDetails(booking);
            }

            @Override
            public void onAcceptBooking(Booking booking) {
            }

            @Override
            public void onRejectBooking(Booking booking) {
            }
        });
        rvRecentBookings.setAdapter(bookingAdapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim();
                scheduleDebouncedServiceSearch();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                Intent intent = new Intent(this, ServiceListActivity.class);
                intent.putExtra(Constants.EXTRA_SEARCH_QUERY, searchQuery);
                intent.putExtra(Constants.EXTRA_CATEGORY_ID, selectedCategoryId);
                intent.putExtra(Constants.EXTRA_CATEGORY_NAME, selectedCategoryName);
                startActivity(intent);
                return true;
            }
            return false;
        });

        bottomNav = findViewById(R.id.bottomNavCustomer);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_CUSTOMER, R.id.nav_customer_home);

        loadDashboardData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
        if (currentUser == null) {
            return;
        }
        bindUserHeader(currentUser);
        loadUpcomingBookings();
        loadUnreadNotificationCount();
    }

    private void bindUserHeader(User currentUser) {
        if (currentUser == null) {
            return;
        }
        tvWelcome.setText(getString(R.string.customer_welcome, currentUser.getFullName()));
        tvAvatar.setText(currentUser.getInitials());
        String avatarUrl = currentUser.getAvatarUrl();
        if (!avatarUrl.isEmpty()) {
            ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(avatarUrl)
                    .circleCrop()
                    .into(ivAvatar);
        } else {
            ivAvatar.setVisibility(View.GONE);
        }
    }

    private void resetFiltersAndReload() {
        selectedCategoryId = "";
        selectedCategoryName = "";
        searchQuery = "";
        etSearch.setText("");
        categoryAdapter.setSelectedCategoryName("");
        loadServices();
        loadRecommendations();
    }

    private void scheduleDebouncedServiceSearch() {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
        }
        pendingSearchRunnable = this::loadServices;
        searchHandler.postDelayed(pendingSearchRunnable, Constants.SEARCH_DEBOUNCE_MS);
    }

    private void loadDashboardData() {
        cardDashboardError.setVisibility(View.GONE);
        loadCategories();
        loadServices();
        loadRecommendations();
        loadRecommendedProviders();
        loadUpcomingBookings();
        loadUnreadNotificationCount();
    }

    private void loadRecommendations() {
        String categoryFilter = selectedCategoryId.isEmpty() ? null : selectedCategoryId;
        recommendationController.load(categoryFilter, null, null, null);
    }

    private void loadUnreadNotificationCount() {
        if (unreadCountCall != null) {
            unreadCountCall.cancel();
        }
        unreadCountCall = notificationRepository.getUnreadCount(new NotificationRepository.UnreadCountCallback() {
            @Override
            public void onSuccess(int unreadCount) {
                unreadCountCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                NotificationHelper.applyToolbarBadge(tvNotificationBadge, unreadCount);
                NotificationHelper.applyBottomNavBadge(bottomNav, R.id.nav_customer_notifications, unreadCount);
            }

            @Override
            public void onError(String message, int statusCode) {
                unreadCountCall = null;
            }
        });
    }

    private void loadCategories() {
        if (categoriesCall != null) {
            categoriesCall.cancel();
        }
        incrementLoading();
        categoriesCall = serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> categories) {
                categoriesCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                categoryAdapter.updateItems(categories);
            }

            @Override
            public void onError(String message, int statusCode) {
                categoriesCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showErrorBanner(message);
            }
        });
    }

    private void loadServices() {
        if (servicesCall != null) {
            servicesCall.cancel();
        }
        incrementLoading();
        boolean isFiltered = !searchQuery.isEmpty() || !selectedCategoryName.isEmpty() || !selectedCategoryId.isEmpty();
        servicesCall = serviceRepository.getServices(
                searchQuery,
                selectedCategoryId,
                selectedCategoryName,
                null,
                null,
                Constants.SORT_POPULAR,
                1,
                10,
                isFiltered ? null : Boolean.TRUE,
                new ServiceRepository.ServicesCallback() {
                    @Override
                    public void onSuccess(List<Service> services, CustomerApiResponses.PaginationInfo pagination) {
                        servicesCall = null;
                        decrementLoading();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        serviceAdapter.updateItems(services);
                        emptyStateContainer.setVisibility(services.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        servicesCall = null;
                        decrementLoading();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        showErrorBanner(message);
                        if (serviceAdapter.getItemCount() == 0) {
                            emptyStateContainer.setVisibility(View.VISIBLE);
                        }
                    }
                }
        );
    }

    private void loadRecommendedProviders() {
        if (providersCall != null) {
            providersCall.cancel();
        }
        incrementLoading();
        providersCall = serviceRepository.getRecommendedProviders(new ServiceRepository.ProvidersCallback() {
            @Override
            public void onSuccess(List<Provider> providers) {
                providersCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (providers.isEmpty()) {
                    sectionRecommendedProviders.setVisibility(View.GONE);
                } else {
                    sectionRecommendedProviders.setVisibility(View.VISIBLE);
                    providerAdapter.updateItems(providers);
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                providersCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                // Hide optional recommended providers section if backend endpoint is not enabled yet
                sectionRecommendedProviders.setVisibility(View.GONE);
            }
        });
    }

    private void loadUpcomingBookings() {
        if (bookingsCall != null) {
            bookingsCall.cancel();
        }
        incrementLoading();
        bookingsCall = bookingRepository.getMyBookings(null, 1, 5, new BookingRepository.BookingsCallback() {
            @Override
            public void onSuccess(List<Booking> bookings, CustomerApiResponses.PaginationInfo pagination) {
                bookingsCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                List<Booking> upcoming = new ArrayList<>();
                for (Booking b : bookings) {
                    String st = b.getStatus();
                    if (Constants.STATUS_PENDING.equalsIgnoreCase(st)
                            || Constants.STATUS_ACCEPTED.equalsIgnoreCase(st)
                            || Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(st)) {
                        upcoming.add(b);
                        break;
                    }
                }
                if (upcoming.isEmpty() && !bookings.isEmpty()) {
                    upcoming.add(bookings.get(0));
                }
                bookingAdapter.updateItems(upcoming);
                tvNoUpcomingBooking.setVisibility(upcoming.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                bookingsCall = null;
                decrementLoading();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (bookingAdapter.getItemCount() == 0) {
                    tvNoUpcomingBooking.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void showErrorBanner(String message) {
        tvDashboardError.setText(message);
        cardDashboardError.setVisibility(View.VISIBLE);
    }

    private void incrementLoading() {
        pendingRequests++;
        progressDashboard.setVisibility(View.VISIBLE);
    }

    private void decrementLoading() {
        pendingRequests = Math.max(0, pendingRequests - 1);
        if (pendingRequests == 0) {
            progressDashboard.setVisibility(View.GONE);
            swipeRefreshLayout.setRefreshing(false);
        }
    }

    private void openServiceDetails(Service service) {
        Intent intent = new Intent(this, ServiceDetailsActivity.class);
        intent.putExtra(Constants.EXTRA_SERVICE_ID, service.getId());
        intent.putExtra(Constants.EXTRA_SERVICE, service);
        startActivity(intent);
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

    private void openProviderProfile(Provider provider) {
        Intent intent = new Intent(this, ProviderProfileActivity.class);
        intent.putExtra(Constants.EXTRA_PROVIDER_ID, provider.getId());
        intent.putExtra(Constants.EXTRA_PROVIDER, provider);
        startActivity(intent);
    }

    private void openBookingDetails(Booking booking) {
        Intent intent = new Intent(this, BookingDetailsActivity.class);
        intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
        intent.putExtra(Constants.EXTRA_BOOKING, booking);
        startActivity(intent);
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
        if (providersCall != null) {
            providersCall.cancel();
        }
        if (recommendationController != null) {
            recommendationController.cancel();
        }
        if (bookingsCall != null) {
            bookingsCall.cancel();
        }
        if (unreadCountCall != null) {
            unreadCountCall.cancel();
        }
        super.onDestroy();
    }
}
