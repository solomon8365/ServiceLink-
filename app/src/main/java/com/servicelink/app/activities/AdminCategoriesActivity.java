package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.AdminCategoryAdapter;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.repositories.CategoryRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Administrator service category management screen supporting creation, editing, and safe deletion.
 */
public class AdminCategoriesActivity extends AppCompatActivity {

    public static final String EXTRA_EXISTING_CATEGORY_NAMES = "extra_existing_category_names";

    private CategoryRepository categoryRepository;
    private AdminCategoryAdapter adapter;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private LinearLayout emptyStateContainer;

    private final List<Category> loadedCategories = new ArrayList<>();
    private Call<CustomerApiResponses.CategoriesResponse> listCall;
    private Call<CustomerApiResponses.BasicApiResponse> deleteCall;

    private final ActivityResultLauncher<Intent> categoryFormLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadCategories();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_categories);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        categoryRepository = new CategoryRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAdminCategoriesBack);
        MaterialButton btnAdd = findViewById(R.id.btnAddCategory);
        swipeRefreshLayout = findViewById(R.id.swipeAdminCategories);
        progressBar = findViewById(R.id.progressAdminCategories);
        cardError = findViewById(R.id.cardAdminCategoriesError);
        tvError = findViewById(R.id.tvAdminCategoriesError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminCategoriesRetry);
        RecyclerView rvCategories = findViewById(R.id.rvAdminCategories);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.empty_categories_title);
        tvEmptyMessage.setText(R.string.empty_categories_message);

        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminCategoryAdapter(
                Collections.emptyList(),
                new AdminCategoryAdapter.OnCategoryActionListener() {
                    @Override
                    public void onEditCategory(Category category) {
                        openEditCategory(category);
                    }

                    @Override
                    public void onDeleteCategory(Category category) {
                        confirmDeleteCategory(category);
                    }
                }
        );
        rvCategories.setAdapter(adapter);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnAdd.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddCategoryActivity.class);
            intent.putStringArrayListExtra(EXTRA_EXISTING_CATEGORY_NAMES, collectExistingNames());
            categoryFormLauncher.launch(intent);
        });
        btnRetry.setOnClickListener(v -> loadCategories());
        swipeRefreshLayout.setOnRefreshListener(this::loadCategories);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) != null) {
            loadCategories();
        }
    }

    private void loadCategories() {
        if (listCall != null) {
            listCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        listCall = categoryRepository.getAdminCategories(new CategoryRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> categories) {
                listCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadedCategories.clear();
                if (categories != null) {
                    loadedCategories.addAll(categories);
                }
                adapter.updateItems(loadedCategories);
                emptyStateContainer.setVisibility(loadedCategories.isEmpty() ? View.VISIBLE : View.GONE);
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
        });
    }

    private void openEditCategory(Category category) {
        Intent intent = new Intent(this, EditCategoryActivity.class);
        intent.putExtra(Constants.EXTRA_CATEGORY, category);
        intent.putStringArrayListExtra(EXTRA_EXISTING_CATEGORY_NAMES, collectExistingNames());
        categoryFormLauncher.launch(intent);
    }

    private void confirmDeleteCategory(Category category) {
        if (category == null || deleteCall != null) {
            return;
        }
        if (category.getServiceCount() > 0) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.delete_category_title)
                    .setMessage(getString(
                            R.string.delete_category_blocked_message,
                            category.getName(),
                            category.getServiceCount()
                    ))
                    .setPositiveButton(R.string.edit_action, (dialog, which) -> openEditCategory(category))
                    .setNegativeButton(R.string.action_dismiss, null)
                    .show();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_category_title)
                .setMessage(getString(R.string.delete_category_message, category.getName()))
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performDelete(category))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performDelete(Category category) {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        deleteCall = categoryRepository.deleteCategory(
                category.getId(),
                new CategoryRepository.DeleteCategoryCallback() {
                    @Override
                    public void onSuccess(String message) {
                        deleteCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(AdminCategoriesActivity.this, message, Toast.LENGTH_SHORT).show();
                        loadCategories();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        deleteCall = null;
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private ArrayList<String> collectExistingNames() {
        ArrayList<String> names = new ArrayList<>();
        for (Category c : loadedCategories) {
            if (!c.getName().trim().isEmpty()) {
                names.add(c.getName().trim());
            }
        }
        return names;
    }

    @Override
    protected void onDestroy() {
        if (listCall != null) {
            listCall.cancel();
        }
        if (deleteCall != null) {
            deleteCall.cancel();
        }
        super.onDestroy();
    }
}
