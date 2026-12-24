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
import com.google.android.material.switchmaterial.SwitchMaterial;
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

import retrofit2.Call;

/**
 * Allows an authenticated Service Provider to publish a new service listing with image upload.
 */
public class AddServiceActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private MediaRepository mediaRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private ImageView ivPreview;
    private TextView tvUploadStatus;
    private MaterialButton btnUploadImage;
    private MaterialButton btnCreate;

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
    private SwitchMaterial switchActive;

    private final List<Category> categories = new ArrayList<>();
    private String selectedCategoryId = "";
    private String uploadedImageUrl = "";
    private String uploadedImagePublicId = "";

    private Call<CustomerApiResponses.CategoriesResponse> categoriesCall;
    private Call<MediaUploadResponse> uploadCall;
    private Call<ProviderApiResponses.ServiceResponse> createCall;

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
        setContentView(R.layout.activity_add_service);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        mediaRepository = new MediaRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAddServiceBack);
        progressBar = findViewById(R.id.progressAddService);
        cardError = findViewById(R.id.cardAddServiceError);
        tvError = findViewById(R.id.tvAddServiceError);
        ivPreview = findViewById(R.id.ivAddServicePreview);
        tvUploadStatus = findViewById(R.id.tvAddServiceUploadStatus);
        btnUploadImage = findViewById(R.id.btnUploadServiceImage);
        btnCreate = findViewById(R.id.btnCreateService);

        tilTitle = findViewById(R.id.tilAddServiceTitle);
        tilCategory = findViewById(R.id.tilAddServiceCategory);
        tilPrice = findViewById(R.id.tilAddServicePrice);
        tilPriceUnit = findViewById(R.id.tilAddServicePriceUnit);
        tilDescription = findViewById(R.id.tilAddServiceDescription);

        etTitle = findViewById(R.id.etAddServiceTitle);
        actvCategory = findViewById(R.id.actvAddServiceCategory);
        etPrice = findViewById(R.id.etAddServicePrice);
        etPriceUnit = findViewById(R.id.etAddServicePriceUnit);
        etAvailability = findViewById(R.id.etAddServiceAvailability);
        etDescription = findViewById(R.id.etAddServiceDescription);
        switchActive = findViewById(R.id.switchAddServiceActive);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnUploadImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnCreate.setOnClickListener(v -> attemptCreate());

        actvCategory.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < categories.size()) {
                selectedCategoryId = categories.get(position).getId();
                tilCategory.setError(null);
            }
        });

        loadCategories();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
    }

    private void loadCategories() {
        progressBar.setVisibility(View.VISIBLE);
        categoriesCall = serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> loaded) {
                categoriesCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                categories.clear();
                List<String> names = new ArrayList<>();
                if (loaded != null) {
                    for (Category c : loaded) {
                        categories.add(c);
                        names.add(c.getName());
                    }
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        AddServiceActivity.this,
                        android.R.layout.simple_dropdown_item_1line,
                        names
                );
                actvCategory.setAdapter(adapter);
            }

            @Override
            public void onError(String message, int statusCode) {
                categoriesCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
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
        btnCreate.setEnabled(false);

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
                        btnCreate.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        uploadedImageUrl = imageUrl;
                        uploadedImagePublicId = publicId;
                        ivPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        Glide.with(AddServiceActivity.this).load(imageUrl).centerCrop().into(ivPreview);
                        tvUploadStatus.setText(R.string.image_uploaded_success);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnCreate.setEnabled(true);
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
            btnCreate.setEnabled(true);
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void attemptCreate() {
        if (createCall != null || uploadCall != null) {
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
                uploadedImageUrl,
                uploadedImagePublicId,
                availability,
                switchActive.isChecked()
        );

        createCall = serviceRepository.createProviderService(request, new ServiceRepository.ServiceMutationCallback() {
            @Override
            public void onSuccess(Service service, String message) {
                createCall = null;
                setSubmittingState(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(AddServiceActivity.this, message, Toast.LENGTH_LONG).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String message, int statusCode) {
                createCall = null;
                setSubmittingState(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setSubmittingState(boolean submitting) {
        btnCreate.setEnabled(!submitting);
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
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (createCall != null) {
            createCall.cancel();
        }
        super.onDestroy();
    }
}
