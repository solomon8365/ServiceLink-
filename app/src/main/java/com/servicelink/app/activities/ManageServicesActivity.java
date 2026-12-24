package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ProviderServiceAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Service Provider screen to view, add, edit, and delete owned services.
 */
public class ManageServicesActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private LinearLayout emptyStateContainer;

    private ProviderServiceAdapter adapter;
    private Call<CustomerApiResponses.ServicesResponse> listCall;
    private Call<CustomerApiResponses.BasicApiResponse> deleteCall;

    private final ActivityResultLauncher<Intent> serviceFormLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    loadProviderServices();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_manage_services);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);

        swipeRefreshLayout = findViewById(R.id.swipeManageServices);
        progressBar = findViewById(R.id.progressManageServices);
        cardError = findViewById(R.id.cardManageServicesError);
        tvError = findViewById(R.id.tvManageServicesError);
        MaterialButton btnRetry = findViewById(R.id.btnManageServicesRetry);
        MaterialButton btnManagePackages = findViewById(R.id.btnManagePackages);
        MaterialButton btnAddService = findViewById(R.id.btnAddProviderService);
        if (btnManagePackages != null) {
            btnManagePackages.setOnClickListener(v ->
                    startActivity(new Intent(this, ManagePackagesActivity.class)));
        }
        RecyclerView rvServices = findViewById(R.id.rvManageServices);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);
        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);

        tvEmptyTitle.setText(R.string.empty_provider_services_title);
        tvEmptyMessage.setText(R.string.empty_provider_services_message);
        emptyStateContainer.setVisibility(View.GONE);

        rvServices.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProviderServiceAdapter(Collections.emptyList(), new ProviderServiceAdapter.OnProviderServiceListener() {
            @Override
            public void onEditService(Service service) {
                Intent intent = new Intent(ManageServicesActivity.this, EditServiceActivity.class);
                intent.putExtra(Constants.EXTRA_SERVICE_ID, service.getId());
                intent.putExtra(Constants.EXTRA_SERVICE, service);
                serviceFormLauncher.launch(intent);
            }

            @Override
            public void onDeleteService(Service service) {
                confirmDeleteService(service);
            }
        });
        rvServices.setAdapter(adapter);

        btnAddService.setOnClickListener(v ->
                serviceFormLauncher.launch(new Intent(this, AddServiceActivity.class))
        );
        btnRetry.setOnClickListener(v -> loadProviderServices());
        swipeRefreshLayout.setOnRefreshListener(this::loadProviderServices);

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavManageServices);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_PROVIDER, R.id.nav_provider_services);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) != null) {
            loadProviderServices();
        }
    }

    private void loadProviderServices() {
        if (listCall != null) {
            listCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        listCall = serviceRepository.getProviderServices(1, 50, new ServiceRepository.ServicesCallback() {
            @Override
            public void onSuccess(List<Service> services, CustomerApiResponses.PaginationInfo pagination) {
                listCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                adapter.updateItems(services);
                emptyStateContainer.setVisibility(services == null || services.isEmpty() ? View.VISIBLE : View.GONE);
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

    private void confirmDeleteService(Service service) {
        if (service == null || service.getId().isEmpty() || deleteCall != null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_service_title)
                .setMessage(getString(R.string.delete_service_message, service.getTitle()))
                .setPositiveButton(R.string.delete_action, (dialog, which) -> performDelete(service.getId()))
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void performDelete(String serviceId) {
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);

        deleteCall = serviceRepository.deleteProviderService(serviceId, new ServiceRepository.DeleteServiceCallback() {
            @Override
            public void onSuccess(String message) {
                deleteCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ManageServicesActivity.this, message, Toast.LENGTH_SHORT).show();
                loadProviderServices();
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
        });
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
