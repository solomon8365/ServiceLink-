package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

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
 * Admin moderation screen for Service Packages & Bundles.
 */
public class AdminPackagesActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private PackageAdapter adapter;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_packages);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        packageRepository = new PackageRepository(this);
        ImageButton btnBack = findViewById(R.id.btnBackAdminPackages);
        swipeRefreshLayout = findViewById(R.id.swipeAdminPackages);
        progressBar = findViewById(R.id.progressAdminPackages);
        tvEmpty = findViewById(R.id.tvAdminPackagesEmpty);
        RecyclerView rvPackages = findViewById(R.id.rvAdminPackages);

        btnBack.setOnClickListener(v -> finish());
        swipeRefreshLayout.setOnRefreshListener(this::loadPackages);

        rvPackages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PackageAdapter(PackageAdapter.Mode.ADMIN, new PackageAdapter.Listener() {
            @Override
            public void onPackageClick(ServicePackage pkg) {
                promptModerate(pkg, "approved");
            }

            @Override
            public void onPrimaryAction(ServicePackage pkg) {
                promptModerate(pkg, "removed");
            }

            @Override
            public void onSecondaryAction(ServicePackage pkg) {
                promptModerate(pkg, "flagged");
            }
        });
        rvPackages.setAdapter(adapter);
        loadPackages();
    }

    private void promptModerate(ServicePackage pkg, String targetStatus) {
        EditText input = new EditText(this);
        input.setHint(R.string.packages_moderation_reason_hint);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.package_moderate_title, pkg.getTitle()))
                .setMessage(getString(R.string.package_moderate_message, targetStatus))
                .setView(input)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    String reason = input.getText().toString().trim();
                    progressBar.setVisibility(View.VISIBLE);
                    packageRepository.moderateAdminPackage(pkg.getId(), targetStatus, reason, new PackageRepository.PackageDetailCallback() {
                        @Override
                        public void onSuccess(ServicePackage servicePackage, String message) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AdminPackagesActivity.this, R.string.status_updated, Toast.LENGTH_SHORT).show();
                            loadPackages();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AdminPackagesActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton(R.string.packages_cancel, null)
                .show();
    }

    private void loadPackages() {
        progressBar.setVisibility(View.VISIBLE);
        packageRepository.getAdminPackages(null, null, new PackageRepository.PackagesCallback() {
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
                Toast.makeText(AdminPackagesActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
