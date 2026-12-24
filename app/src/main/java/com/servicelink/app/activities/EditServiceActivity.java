package com.servicelink.app.activities;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServiceUpsertRequest;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Allows an authenticated Service Provider to update an owned service listing and replace its image.
 */
public class EditServiceActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private MediaRepository mediaRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private ImageView ivPreview;
    private TextView tvUploadStatus;
    private MaterialButton btnUploadImage;
    private MaterialButton btnUpdate;

    private TextInputLayout tilTitle;
    private TextInputLayout tilCategory;
    private TextInputLayout tilPrice;
    private TextInputLayout tilPriceUnit;
    private TextInputLayout tilDescription;

    private TextInputEditText etTitle;
    private AutoCompleteTextView actvCategory;
    private TextInputEditText etPrice;
    private TextInputEditText etPriceUnit;
    private TextInputEditText etAvailability;
    private TextInputEditText etDescription;
    private MaterialSwitch switchActive;

    private final List<Category> categories = new ArrayList<>();
    private String serviceId = "";
    private String selectedCategoryId = "";
    private String selectedCategoryName = "";
    private String currentImageUrl = "";
    private String currentImagePublicId = "";

    private Call<CustomerApiResponses.CategoriesResponse> categoriesCall;
    private Call<CustomerApiResponses.ServiceDetailResponse> detailCall;
    private Call<MediaUploadResponse> uploadCall;
    private Call<ProviderApiResponses.ServiceResponse> updateCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadServiceImage(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_edit_service);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        mediaRepository = new MediaRepository(this);

        Service initialService = (Service) getIntent().getSerializableExtra(Constants.EXTRA_SERVICE);
        String passedId = getIntent().getStringExtra(Constants.EXTRA_SERVICE_ID);
        if (passedId != null && !passedId.trim().isEmpty()) {
            serviceId = passedId.trim();
        } else if (initialService != null) {
            serviceId = initialService.getId();
        }

        if (serviceId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnEditServiceBack);
        progressBar = findViewById(R.id.progressEditService);
        cardError = findViewById(R.id.cardEditServiceError);
        tvError = findViewById(R.id.tvEditServiceError);
        ivPreview = findViewById(R.id.ivEditServicePreview);
        tvUploadStatus = findViewById(R.id.tvEditServiceUploadStatus);
        btnUploadImage = findViewById(R.id.btnEditServiceUploadImage);
        btnUpdate = findViewById(R.id.btnUpdateService);

        tilTitle = findViewById(R.id.tilEditServiceTitle);
        tilCategory = findViewById(R.id.tilEditServiceCategory);
        tilPrice = findViewById(R.id.tilEditServicePrice);
        tilPriceUnit = findViewById(R.id.tilEditServicePriceUnit);
        tilDescription = findViewById(R.id.tilEditServiceDescription);

        etTitle = findViewById(R.id.etEditServiceTitle);
        actvCategory = findViewById(R.id.actvEditServiceCategory);
        etPrice = findViewById(R.id.etEditServicePrice);
        etPriceUnit = findViewById(R.id.etEditServicePriceUnit);
        etAvailability = findViewById(R.id.etEditServiceAvailability);
        etDescription = findViewById(R.id.etEditServiceDescription);
        switchActive = findViewById(R.id.switchEditServiceActive);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnUploadImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnUpdate.setOnClickListener(v -> attemptUpdate());

        actvCategory.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < categories.size()) {
                selectedCategoryId = categories.get(position).getId();
                selectedCategoryName = categories.get(position).getName();
                tilCategory.setError(null);
            }
        });

        if (initialService != null) {
            bindService(initialService);
        } else {
            fetchServiceDetails();
        }
        loadCategories();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
    }

    private void fetchServiceDetails() {
        progressBar.setVisibility(View.VISIBLE);
        detailCall = serviceRepository.getServiceDetails(serviceId, new ServiceRepository.ServiceDetailCallback() {
            @Override
            public void onSuccess(CustomerApiResponses.ServiceDetailResponse detail) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindService(detail.getService());
            }

            @Override
            public void onError(String message, int statusCode) {
                detailCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindService(Service service) {
        if (service == null) {
            return;
        }
        etTitle.setText(service.getTitle());
        etPrice.setText(String.format(Locale.US, "%.2f", service.getPrice()));
        etPriceUnit.setText(service.getPriceUnit().isEmpty() ? "/ visit" : service.getPriceUnit());
        etAvailability.setText(service.getAvailabilitySummary());
        etDescription.setText(service.getDescription());
        switchActive.setChecked(service.isActive());

        selectedCategoryId = service.getCategoryId();
        selectedCategoryName = service.getCategoryName();
        if (!selectedCategoryName.isEmpty()) {
            actvCategory.setText(selectedCategoryName, false);
        }

        currentImageUrl = service.getImageUrl() != null ? service.getImageUrl() : "";
        currentImagePublicId = service.getImagePublicId();
        if (!currentImageUrl.trim().isEmpty()) {
            ivPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this).load(currentImageUrl).centerCrop().into(ivPreview);
        } else {
            ivPreview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            ivPreview.setImageResource(service.getIconResId());
        }
    }

    private void loadCategories() {
        categoriesCall = serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> loaded) {
                categoriesCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                categories.clear();
                List<String> names = new ArrayList<>();
                if (loaded != null) {
                    for (Category c : loaded) {
                        categories.add(c);
                        names.add(c.getName());
                        if (selectedCategoryId.isEmpty()
                                && !selectedCategoryName.isEmpty()
                                && selectedCategoryName.equalsIgnoreCase(c.getName())) {
                            selectedCategoryId = c.getId();
                        }
                        if (!selectedCategoryId.isEmpty() && selectedCategoryId.equals(c.getId())) {
                            actvCategory.setText(c.getName(), false);
                        }
                    }
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        EditServiceActivity.this,
                        android.R.layout.simple_dropdown_item_1line,
                        names
                );
                actvCategory.setAdapter(adapter);
            }

            @Override
            public void onError(String message, int statusCode) {
                categoriesCall = null;
            }
        });
    }

    private void uploadServiceImage(Uri uri) {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        tvUploadStatus.setVisibility(View.VISIBLE);
        tvUploadStatus.setText(R.string.uploading_image);
        btnUploadImage.setEnabled(false);
        btnUpdate.setEnabled(false);

        uploadCall = mediaRepository.uploadImage(
                uri,
                Constants.UPLOAD_FOLDER_SERVICES,
                currentImagePublicId,
                new MediaRepository.MediaUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String publicId) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnUpdate.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        currentImageUrl = imageUrl;
                        currentImagePublicId = publicId;
                        ivPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        Glide.with(EditServiceActivity.this).load(imageUrl).centerCrop().into(ivPreview);
                        tvUploadStatus.setText(R.string.image_uploaded_success);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnUpdate.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvUploadStatus.setVisibility(View.GONE);
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );

        if (uploadCall == null) {
            progressBar.setVisibility(View.GONE);
            btnUploadImage.setEnabled(true);
            btnUpdate.setEnabled(true);
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void attemptUpdate() {
        if (updateCall != null || uploadCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        tilTitle.setError(null);
        tilCategory.setError(null);
        tilPrice.setError(null);
        tilPriceUnit.setError(null);
        tilDescription.setError(null);

        String title = textOf(etTitle);
        String priceText = textOf(etPrice);
        String priceUnit = textOf(etPriceUnit);
        String availability = textOf(etAvailability);
        String description = textOf(etDescription);

        boolean valid = true;
        if (title.length() < 3) {
            tilTitle.setError(getString(R.string.error_service_title_required));
            valid = false;
        }
        if (selectedCategoryId.isEmpty()) {
            tilCategory.setError(getString(R.string.error_category_required));
            valid = false;
        }
        if (!ValidationUtils.isValidPrice(priceText)) {
            tilPrice.setError(getString(R.string.error_price_invalid));
            valid = false;
        }
        if (!ValidationUtils.isNonEmpty(priceUnit)) {
            tilPriceUnit.setError(getString(R.string.error_price_unit_required));
            valid = false;
        }
        if (!ValidationUtils.isNonEmpty(description)) {
            tilDescription.setError(getString(R.string.error_description_required));
            valid = false;
        }
        if (!valid) {
            return;
        }

        double price = ValidationUtils.parsePriceOrDefault(priceText, 0.0);
        setSubmittingState(true);

        ServiceUpsertRequest request = new ServiceUpsertRequest(
                title,
                selectedCategoryId,
                description,
                price,
                priceUnit,
                currentImageUrl,
                currentImagePublicId,
                availability,
                switchActive.isChecked()
        );

        updateCall = serviceRepository.updateProviderService(
                serviceId,
                request,
                new ServiceRepository.ServiceMutationCallback() {
                    @Override
                    public void onSuccess(Service service, String message) {
                        updateCall = null;
                        setSubmittingState(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(EditServiceActivity.this, message, Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        finish();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        updateCall = null;
                        setSubmittingState(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void setSubmittingState(boolean submitting) {
        btnUpdate.setEnabled(!submitting);
        btnUploadImage.setEnabled(!submitting);
        progressBar.setVisibility(submitting ? View.VISIBLE : View.GONE);
    }

    private String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    @Override
    protected void onDestroy() {
        if (categoriesCall != null) {
            categoriesCall.cancel();
        }
        if (detailCall != null) {
            detailCall.cancel();
        }
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (updateCall != null) {
            updateCall.cancel();
        }
        super.onDestroy();
    }
}
