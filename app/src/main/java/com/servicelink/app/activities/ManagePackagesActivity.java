package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.PackageAdapter;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.List;

/**
 * Provider screen for managing service packages and bundles.
 */
public class ManagePackagesActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private PackageAdapter adapter;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_manage_packages);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        packageRepository = new PackageRepository(this);
        ImageButton btnBack = findViewById(R.id.btnBackManagePackages);
        MaterialButton btnCreate = findViewById(R.id.btnCreatePackage);
        swipeRefreshLayout = findViewById(R.id.swipeManagePackages);
        progressBar = findViewById(R.id.progressManagePackages);
        cardError = findViewById(R.id.cardManagePackagesError);
        tvError = findViewById(R.id.tvManagePackagesError);
        MaterialButton btnRetry = findViewById(R.id.btnManagePackagesRetry);
        tvEmpty = findViewById(R.id.tvManagePackagesEmpty);
        RecyclerView rvPackages = findViewById(R.id.rvManagePackages);

        btnBack.setOnClickListener(v -> finish());
        btnCreate.setOnClickListener(v -> startActivity(new Intent(this, AddEditPackageActivity.class)));
        btnRetry.setOnClickListener(v -> loadPackages());
        swipeRefreshLayout.setOnRefreshListener(this::loadPackages);

        rvPackages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PackageAdapter(PackageAdapter.Mode.PROVIDER, new PackageAdapter.Listener() {
            @Override
            public void onPackageClick(ServicePackage pkg) {
                openEdit(pkg);
            }

            @Override
            public void onPrimaryAction(ServicePackage pkg) {
                openEdit(pkg);
            }

            @Override
            public void onSecondaryAction(ServicePackage pkg) {
                toggleStatus(pkg);
            }
        });
        rvPackages.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) != null) {
            loadPackages();
        }
    }

    private void openEdit(ServicePackage pkg) {
        Intent intent = new Intent(this, AddEditPackageActivity.class);
        intent.putExtra(Constants.EXTRA_PACKAGE, pkg);
        startActivity(intent);
    }

    private void toggleStatus(ServicePackage pkg) {
        progressBar.setVisibility(View.VISIBLE);
        packageRepository.updateProviderPackageStatus(pkg.getId(), !pkg.isActive(), new PackageRepository.PackageDetailCallback() {
            @Override
            public void onSuccess(ServicePackage servicePackage, String message) {
                progressBar.setVisibility(View.GONE);
                loadPackages();
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(ManagePackagesActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmDelete(ServicePackage pkg) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.package_delete_title)
                .setMessage(getString(R.string.package_delete_message, pkg.getTitle()))
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    packageRepository.deleteProviderPackage(pkg.getId(), new PackageRepository.BasicCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            loadPackages();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(ManagePackagesActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton(R.string.packages_cancel, null)
                .show();
    }

    private void loadPackages() {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        packageRepository.getProviderPackages(new PackageRepository.PackagesCallback() {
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
