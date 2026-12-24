package com.servicelink.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.PackageApiDtos;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.CurrencyFormatter;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;

/**
 * Provider screen to create or edit a service package bundling >= 2 active services.
 */
public class AddEditPackageActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private ServiceRepository serviceRepository;
    private MediaRepository mediaRepository;
    private LinearProgressIndicator progressBar;
    private TextInputEditText etTitle;
    private TextInputEditText etDescription;
    private TextInputEditText etDiscount;
    private TextInputEditText etDuration;
    private SwitchMaterial switchActive;
    private ImageView ivPackagePreview;
    private MaterialButton btnUploadImage;
    private LinearLayout containerServices;
    private TextView tvPricePreview;
    private MaterialButton btnSave;

    private ServicePackage editingPackage;
    private String uploadedImageUrl;
    private String uploadedImagePublicId;
    private Call<?> uploadCall;
    private final List<Service> providerServices = new ArrayList<>();
    private final List<CheckBox> serviceCheckBoxes = new ArrayList<>();
    private final List<EditText> serviceQuantityInputs = new ArrayList<>();

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadPackageImage(uri);
                }
            }
    );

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
        mediaRepository = new MediaRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBackAddEditPackage);
        TextView tvScreenTitle = findViewById(R.id.tvAddEditPackageTitle);
        progressBar = findViewById(R.id.progressAddEditPackage);
        etTitle = findViewById(R.id.etPackageTitle);
        etDescription = findViewById(R.id.etPackageDescription);
        etDiscount = findViewById(R.id.etPackageDiscount);
        etDuration = findViewById(R.id.etPackageDuration);
        switchActive = findViewById(R.id.switchPackageActive);
        ivPackagePreview = findViewById(R.id.ivPackageImagePreview);
        btnUploadImage = findViewById(R.id.btnUploadPackageImage);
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
            uploadedImageUrl = editingPackage.getImageUrl();
            uploadedImagePublicId = editingPackage.getImagePublicId();
            if (uploadedImageUrl != null && !uploadedImageUrl.isEmpty()) {
                ivPackagePreview.setVisibility(View.VISIBLE);
                ivPackagePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Glide.with(this).load(uploadedImageUrl).centerCrop().into(ivPackagePreview);
            }
        }

        btnBack.setOnClickListener(v -> finish());
        btnUploadImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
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
                serviceQuantityInputs.clear();
                containerServices.removeAllViews();

                Map<String, Integer> selectedQtyMap = new HashMap<>();
                if (editingPackage != null) {
                    for (ServicePackage.PackageItem item : editingPackage.getServices()) {
                        selectedQtyMap.put(item.getServiceId(), item.getQuantity());
                    }
                }

                for (Service svc : services) {
                    if (!svc.isActive()) continue;
                    providerServices.add(svc);
                    LinearLayout row = new LinearLayout(AddEditPackageActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);

                    CheckBox cb = new CheckBox(AddEditPackageActivity.this);
                    cb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    cb.setText(String.format(Locale.US, "%s (%s)", svc.getTitle(), CurrencyFormatter.format(svc.getPrice(), svc.getCurrency())));
                    cb.setTextColor(getColor(R.color.text_primary));
                    cb.setChecked(selectedQtyMap.containsKey(svc.getId()));
                    cb.setOnCheckedChangeListener((b, checked) -> updatePricePreview());

                    EditText etQty = new EditText(AddEditPackageActivity.this);
                    etQty.setLayoutParams(new LinearLayout.LayoutParams(120, LinearLayout.LayoutParams.WRAP_CONTENT));
                    etQty.setInputType(InputType.TYPE_CLASS_NUMBER);
                    etQty.setGravity(Gravity.CENTER);
                    etQty.setTextColor(getColor(R.color.text_primary));
                    etQty.setText(String.valueOf(selectedQtyMap.getOrDefault(svc.getId(), 1)));
                    etQty.addTextChangedListener(new TextWatcher() {
                        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updatePricePreview(); }
                        @Override public void afterTextChanged(Editable s) {}
                    });

                    serviceCheckBoxes.add(cb);
                    serviceQuantityInputs.add(etQty);
                    row.addView(cb);
                    row.addView(etQty);
                    containerServices.addView(row);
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
        String currency = CurrencyFormatter.DEFAULT_CURRENCY;
        for (int i = 0; i < providerServices.size() && i < serviceCheckBoxes.size(); i++) {
            if (serviceCheckBoxes.get(i).isChecked()) {
                int qty = Math.max(1, Math.min(20, (int) parseDouble(
                        i < serviceQuantityInputs.size() && serviceQuantityInputs.get(i).getText() != null
                                ? serviceQuantityInputs.get(i).getText().toString() : "1", 1)));
                total += providerServices.get(i).getPrice() * qty;
                currency = providerServices.get(i).getCurrency();
            }
        }
        double discount = parseDouble(etDiscount.getText() == null ? "" : etDiscount.getText().toString(), 0);
        if (discount < 0) discount = 0;
        if (discount > 90) discount = 90;
        double finalPrice = total * (1.0 - discount / 100.0);
        tvPricePreview.setText(String.format(
                Locale.US,
                "Bundle Total: %s (Original: %s)",
                CurrencyFormatter.format(finalPrice, currency),
                CurrencyFormatter.format(total, currency)
        ));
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
        List<PackageApiDtos.PackageItemInput> selectedItems = new ArrayList<>();
        for (int i = 0; i < providerServices.size() && i < serviceCheckBoxes.size(); i++) {
            if (serviceCheckBoxes.get(i).isChecked()) {
                String sid = providerServices.get(i).getId();
                int qty = Math.max(1, Math.min(20, (int) parseDouble(
                        i < serviceQuantityInputs.size() && serviceQuantityInputs.get(i).getText() != null
                                ? serviceQuantityInputs.get(i).getText().toString() : "1", 1)));
                selectedIds.add(sid);
                selectedItems.add(new PackageApiDtos.PackageItemInput(sid, qty));
            }
        }
        if (selectedIds.size() < 2) {
            Toast.makeText(this, R.string.error_package_min_services, Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);

        PackageApiDtos.PackageUpsertRequest req = new PackageApiDtos.PackageUpsertRequest(
                title,
                desc,
                selectedIds,
                selectedItems,
                discount,
                duration,
                uploadedImageUrl,
                uploadedImagePublicId,
                switchActive.isChecked()
        );
        PackageRepository.PackageDetailCallback cb = new PackageRepository.PackageDetailCallback() {
            @Override
            public void onSuccess(ServicePackage servicePackage, String message) {
                progressBar.setVisibility(View.GONE);
                btnSave.setEnabled(true);
                Toast.makeText(AddEditPackageActivity.this, R.string.status_saved, Toast.LENGTH_SHORT).show();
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

    private void uploadPackageImage(Uri uri) {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        progressBar.setVisibility(View.VISIBLE);
        btnUploadImage.setEnabled(false);
        btnSave.setEnabled(false);
        uploadCall = mediaRepository.uploadImage(
                uri,
                Constants.UPLOAD_FOLDER_SERVICES,
                uploadedImagePublicId,
                new MediaRepository.MediaUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String publicId) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnSave.setEnabled(true);
                        if (isFinishing() || isDestroyed()) return;
                        uploadedImageUrl = imageUrl;
                        uploadedImagePublicId = publicId;
                        ivPackagePreview.setVisibility(View.VISIBLE);
                        ivPackagePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        Glide.with(AddEditPackageActivity.this).load(imageUrl).centerCrop().into(ivPackagePreview);
                        Toast.makeText(AddEditPackageActivity.this, R.string.image_uploaded_success, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnSave.setEnabled(true);
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(AddEditPackageActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }

    private double parseDouble(String raw, double fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            double val = Double.parseDouble(raw.trim());
            return Double.isFinite(val) ? val : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    @Override
    protected void onDestroy() {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        super.onDestroy();
    }
}
