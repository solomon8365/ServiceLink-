package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.adapters.PackageAdapter;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.List;

/**
 * Customer discovery screen for Smart Service Packages & Bundles.
 */
public class PackageListActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private PackageAdapter adapter;
    private TextInputEditText etSearch;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_package_list);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        packageRepository = new PackageRepository(this);
        ImageButton btnBack = findViewById(R.id.btnBackPackageList);
        etSearch = findViewById(R.id.etSearchPackages);
        swipeRefreshLayout = findViewById(R.id.swipePackageList);
        progressBar = findViewById(R.id.progressPackageList);
        cardError = findViewById(R.id.cardPackageListError);
        tvError = findViewById(R.id.tvPackageListError);
        MaterialButton btnRetry = findViewById(R.id.btnPackageListRetry);
        tvEmpty = findViewById(R.id.tvPackageListEmpty);
        RecyclerView rvPackages = findViewById(R.id.rvPackageList);

        btnBack.setOnClickListener(v -> finish());
        btnRetry.setOnClickListener(v -> loadPackages());
        swipeRefreshLayout.setOnRefreshListener(this::loadPackages);
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadPackages();
                return true;
            }
            return false;
        });

        rvPackages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PackageAdapter(PackageAdapter.Mode.CUSTOMER, pkg -> {
            Intent intent = new Intent(this, PackageDetailsActivity.class);
            intent.putExtra(Constants.EXTRA_PACKAGE_ID, pkg.getId());
            intent.putExtra(Constants.EXTRA_PACKAGE, pkg);
            startActivity(intent);
        });
        rvPackages.setAdapter(adapter);

        loadPackages();
    }

    private void loadPackages() {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        String query = etSearch.getText() == null ? null : etSearch.getText().toString().trim();
        packageRepository.getPackages(query, null, null, null, new PackageRepository.PackagesCallback() {
            @Override
            public void onSuccess(List<ServicePackage> packages) {
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                adapter.submitList(packages);
                tvEmpty.setVisibility(packages.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }
}
