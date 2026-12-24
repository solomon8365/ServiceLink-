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
import com.servicelink.app.adapters.AdminUserAdapter;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.UserRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Administrator user management screen with live search, role filters, and pagination.
 */
public class AdminUsersActivity extends AppCompatActivity {

    private UserRepository userRepository;
    private AdminUserAdapter adapter;

    private TextInputEditText etSearch;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private MaterialButton btnLoadMore;
    private LinearLayout emptyStateContainer;

    private String selectedRoleFilter = null;
    private int currentPage = 1;
    private boolean hasMorePages = false;
    private Call<AdminApiResponses.UsersResponse> listCall;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private final ActivityResultLauncher<Intent> detailsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadUsers(1, false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_users);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        userRepository = new UserRepository(this);

        etSearch = findViewById(R.id.etAdminUsersSearch);
        ChipGroup chipGroupRole = findViewById(R.id.chipGroupUserRole);
        swipeRefreshLayout = findViewById(R.id.swipeAdminUsers);
        progressBar = findViewById(R.id.progressAdminUsers);
        cardError = findViewById(R.id.cardAdminUsersError);
        tvError = findViewById(R.id.tvAdminUsersError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminUsersRetry);
        btnLoadMore = findViewById(R.id.btnLoadMoreAdminUsers);
        RecyclerView rvUsers = findViewById(R.id.rvAdminUsers);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_users_title);
        tvEmptyMessage.setText(R.string.empty_users_message);

        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminUserAdapter(Collections.emptyList(), user -> {
            Intent intent = new Intent(AdminUsersActivity.this, AdminUserDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, user.getId());
            intent.putExtra(Constants.EXTRA_USER, user);
            detailsLauncher.launch(intent);
        });
        rvUsers.setAdapter(adapter);

        populateRoleChips(chipGroupRole);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                searchRunnable = () -> loadUsers(1, false);
                searchHandler.postDelayed(searchRunnable, Constants.SEARCH_DEBOUNCE_MS);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnRetry.setOnClickListener(v -> loadUsers(1, false));
        swipeRefreshLayout.setOnRefreshListener(() -> loadUsers(1, false));
        btnLoadMore.setOnClickListener(v -> {
            if (hasMorePages) {
                loadUsers(currentPage + 1, true);
            }
        });

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavAdminUsers);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_ADMIN, R.id.nav_admin_users);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
            loadUsers(1, false);
        }
    }

    private void populateRoleChips(ChipGroup chipGroup) {
        String[] labels = new String[]{
                getString(R.string.status_all),
                getString(R.string.role_customer),
                getString(R.string.role_provider),
                getString(R.string.role_admin)
        };
        String[] values = new String[]{
                null,
                Constants.ROLE_CUSTOMER,
                Constants.ROLE_PROVIDER,
                Constants.ROLE_ADMIN
        };

        for (int i = 0; i < labels.length; i++) {
            final String roleVal = values[i];
            Chip chip = new Chip(this);
            chip.setText(labels[i]);
            chip.setCheckable(true);
            chip.setClickable(true);
            if (i == 0) {
                chip.setChecked(true);
            }
            chip.setOnClickListener(v -> {
                selectedRoleFilter = roleVal;
                loadUsers(1, false);
            });
            chipGroup.addView(chip);
        }
    }

    private void loadUsers(int page, boolean append) {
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

        listCall = userRepository.getUsers(
                query,
                selectedRoleFilter,
                null,
                page,
                Constants.DEFAULT_PAGE_SIZE,
                new UserRepository.UsersCallback() {
                    @Override
                    public void onSuccess(List<User> users, CustomerApiResponses.PaginationInfo pagination) {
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
                            adapter.appendItems(users);
                        } else {
                            adapter.updateItems(users);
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
