package com.servicelink.app.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.PackageApiDtos;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Provider screen to create or edit a service package bundling >= 2 active services.
 */
public class AddEditPackageActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private ServiceRepository serviceRepository;
    private LinearProgressIndicator progressBar;
    private TextInputEditText etTitle;
    private TextInputEditText etDescription;
    private TextInputEditText etDiscount;
    private TextInputEditText etDuration;
    private SwitchMaterial switchActive;
    private LinearLayout containerServices;
    private TextView tvPricePreview;
    private MaterialButton btnSave;

    private ServicePackage editingPackage;
    private final List<Service> providerServices = new ArrayList<>();
    private final List<CheckBox> serviceCheckBoxes = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_add_edit_package);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        packageRepository = new PackageRepository(this);
        serviceRepository = new ServiceRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBackAddEditPackage);
        TextView tvScreenTitle = findViewById(R.id.tvAddEditPackageTitle);
        progressBar = findViewById(R.id.progressAddEditPackage);
        etTitle = findViewById(R.id.etPackageTitle);
        etDescription = findViewById(R.id.etPackageDescription);
        etDiscount = findViewById(R.id.etPackageDiscount);
        etDuration = findViewById(R.id.etPackageDuration);
        switchActive = findViewById(R.id.switchPackageActive);
        containerServices = findViewById(R.id.containerPackageServiceCheckboxes);
        tvPricePreview = findViewById(R.id.tvPackagePricePreview);
        btnSave = findViewById(R.id.btnSavePackage);

        editingPackage = (ServicePackage) getIntent().getSerializableExtra(Constants.EXTRA_PACKAGE);
        if (editingPackage != null) {
            tvScreenTitle.setText(R.string.packages_edit_action);
            etTitle.setText(editingPackage.getTitle());
            etDescription.setText(editingPackage.getDescription());
            etDiscount.setText(String.format(Locale.US, "%.0f", editingPackage.getDiscountPercent()));
            etDuration.setText(String.valueOf(editingPackage.getDurationMinutes()));
            switchActive.setChecked(editingPackage.isActive());
        }

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> savePackage());
        etDiscount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePricePreview();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        loadProviderServices();
    }

    private void loadProviderServices() {
        progressBar.setVisibility(View.VISIBLE);
        serviceRepository.getProviderServices(1, 50, new ServiceRepository.ServicesCallback() {
            @Override
            public void onSuccess(List<Service> services, com.servicelink.app.models.CustomerApiResponses.PaginationInfo pagination) {
                progressBar.setVisibility(View.GONE);
                providerServices.clear();
                serviceCheckBoxes.clear();
                containerServices.removeAllViews();

                Set<String> selectedIds = new HashSet<>();
                if (editingPackage != null) {
                    for (ServicePackage.PackageItem item : editingPackage.getServices()) {
                        selectedIds.add(item.getServiceId());
                    }
                }

                for (Service svc : services) {
                    if (!svc.isActive()) continue;
                    providerServices.add(svc);
                    CheckBox cb = new CheckBox(AddEditPackageActivity.this);
                    cb.setText(String.format(Locale.US, "%s (%.2f)", svc.getTitle(), svc.getPrice()));
                    cb.setTextColor(getColor(R.color.text_primary));
                    cb.setChecked(selectedIds.contains(svc.getId()));
                    cb.setOnCheckedChangeListener((b, checked) -> updatePricePreview());
                    serviceCheckBoxes.add(cb);
                    containerServices.addView(cb);
                }
                updatePricePreview();
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(AddEditPackageActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updatePricePreview() {
        double total = 0;
        for (int i = 0; i < providerServices.size() && i < serviceCheckBoxes.size(); i++) {
            if (serviceCheckBoxes.get(i).isChecked()) {
                total += providerServices.get(i).getPrice();
            }
        }
        double discount = parseDouble(etDiscount.getText() == null ? "" : etDiscount.getText().toString(), 0);
        if (discount < 0) discount = 0;
        if (discount > 90) discount = 90;
        double finalPrice = total * (1.0 - discount / 100.0);
        tvPricePreview.setText(String.format(Locale.US, "Bundle Total: %.2f (Original: %.2f)", finalPrice, total));
    }

    private void savePackage() {
        String title = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
        String desc = etDescription.getText() == null ? "" : etDescription.getText().toString().trim();
        double discount = parseDouble(etDiscount.getText() == null ? "" : etDiscount.getText().toString(), -1);
        int duration = (int) parseDouble(etDuration.getText() == null ? "" : etDuration.getText().toString(), 120);

        if (title.length() < 3) {
            etTitle.setError("Enter at least 3 characters");
            return;
        }
        if (discount < 0 || discount > 90) {
            Toast.makeText(this, R.string.error_package_discount_range, Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> selectedIds = new ArrayList<>();
        for (int i = 0; i < providerServices.size() && i < serviceCheckBoxes.size(); i++) {
            if (serviceCheckBoxes.get(i).isChecked()) {
                selectedIds.add(providerServices.get(i).getId());
            }
        }
        if (selectedIds.size() < 2) {
            Toast.makeText(this, R.string.error_package_min_services, Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        PackageApiDtos.PackageUpsertRequest req = new PackageApiDtos.PackageUpsertRequest(
                title, desc, selectedIds, discount, duration, switchActive.isChecked()
        );
        PackageRepository.PackageDetailCallback cb = new PackageRepository.PackageDetailCallback() {
            @Override
            public void onSuccess(ServicePackage servicePackage, String message) {
                progressBar.setVisibility(View.GONE);
                btnSave.setEnabled(true);
                Toast.makeText(AddEditPackageActivity.this, "Saved", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                btnSave.setEnabled(true);
                Toast.makeText(AddEditPackageActivity.this, message, Toast.LENGTH_LONG).show();
            }
        };

        if (editingPackage != null) {
            packageRepository.updateProviderPackage(editingPackage.getId(), req, cb);
        } else {
            packageRepository.createProviderPackage(req, cb);
        }
    }

    private double parseDouble(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
