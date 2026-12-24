package com.servicelink.app.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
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
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.ServiceUpsertRequest;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.CurrencyFormatter;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Guided post-registration onboarding screen allowing new providers to select categories
 * and submit multiple services with ETB pricing and Cloudinary images before admin verification.
 */
public class ProviderOnboardingActivity extends AppCompatActivity {

    private ServiceRepository serviceRepository;
    private MediaRepository mediaRepository;
    private LinearProgressIndicator progressBar;
    private AutoCompleteTextView actCategory;
    private TextInputEditText etTitle;
    private TextInputEditText etPrice;
    private TextInputEditText etArea;
    private TextInputEditText etDescription;
    private ImageView ivPreview;
    private MaterialButton btnUploadImage;
    private MaterialButton btnAddService;
    private TextView tvSubmittedHeader;
    private LinearLayout containerSubmitted;

    private final List<Category> categories = new ArrayList<>();
    private final List<Service> submittedServices = new ArrayList<>();
    private String selectedCategoryId = "";
    private String uploadedImageUrl;
    private String uploadedImagePublicId;
    private Call<?> uploadCall;
    private Call<?> createCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadImage(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_provider_onboarding);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);
        mediaRepository = new MediaRepository(this);

        progressBar = findViewById(R.id.progressOnboarding);
        actCategory = findViewById(R.id.actOnboardingCategory);
        etTitle = findViewById(R.id.etOnboardingServiceTitle);
        etPrice = findViewById(R.id.etOnboardingServicePrice);
        etArea = findViewById(R.id.etOnboardingServiceArea);
        etDescription = findViewById(R.id.etOnboardingServiceDesc);
        ivPreview = findViewById(R.id.ivOnboardingPreview);
        btnUploadImage = findViewById(R.id.btnOnboardingUploadImage);
        btnAddService = findViewById(R.id.btnOnboardingAddService);
        tvSubmittedHeader = findViewById(R.id.tvOnboardingSubmittedHeader);
        containerSubmitted = findViewById(R.id.containerOnboardingSubmitted);

        findViewById(R.id.btnOnboardingSkip).setOnClickListener(v -> openDashboard());
        findViewById(R.id.btnOnboardingContinue).setOnClickListener(v -> openDashboard());
        btnUploadImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnAddService.setOnClickListener(v -> submitService());

        loadCategories();
        loadExistingServices();
    }

    private void loadCategories() {
        serviceRepository.getCategories(new ServiceRepository.CategoriesCallback() {
            @Override
            public void onSuccess(List<Category> list) {
                if (isFinishing() || isDestroyed()) return;
                categories.clear();
                List<String> names = new ArrayList<>();
                for (Category c : list) {
                    if (c != null && c.isActive()) {
                        categories.add(c);
                        names.add(c.getName());
                    }
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        ProviderOnboardingActivity.this,
                        android.R.layout.simple_dropdown_item_1line,
                        names
                );
                actCategory.setAdapter(adapter);
                actCategory.setOnItemClickListener((parent, view, pos, id) -> {
                    if (pos >= 0 && pos < categories.size()) {
                        selectedCategoryId = categories.get(pos).getId();
                    }
                });
            }

            @Override
            public void onError(String message, int statusCode) {
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(ProviderOnboardingActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void loadExistingServices() {
        serviceRepository.getProviderServices(1, 50, new ServiceRepository.ServicesCallback() {
            @Override
            public void onSuccess(List<Service> services, CustomerApiResponses.PaginationInfo pagination) {
                if (isFinishing() || isDestroyed()) return;
                submittedServices.clear();
                submittedServices.addAll(services);
                renderSubmittedList();
            }

            @Override
            public void onError(String message, int statusCode) {
            }
        });
    }

    private void uploadImage(Uri uri) {
        if (uploadCall != null) uploadCall.cancel();
        progressBar.setVisibility(View.VISIBLE);
        btnUploadImage.setEnabled(false);
        btnAddService.setEnabled(false);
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
                        btnAddService.setEnabled(true);
                        if (isFinishing() || isDestroyed()) return;
                        uploadedImageUrl = imageUrl;
                        uploadedImagePublicId = publicId;
                        ivPreview.setVisibility(View.VISIBLE);
                        Glide.with(ProviderOnboardingActivity.this).load(imageUrl).centerCrop().into(ivPreview);
                        Toast.makeText(ProviderOnboardingActivity.this, R.string.image_uploaded_success, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnAddService.setEnabled(true);
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(ProviderOnboardingActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }

    private void submitService() {
        if (createCall != null || uploadCall != null) {
            return;
        }
        String title = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
        String desc = etDescription.getText() == null ? "" : etDescription.getText().toString().trim();
        String area = etArea.getText() == null ? "" : etArea.getText().toString().trim();
        String priceRaw = etPrice.getText() == null ? "" : etPrice.getText().toString().trim();

        if (selectedCategoryId.isEmpty()) {
            Toast.makeText(this, R.string.error_category_required, Toast.LENGTH_SHORT).show();
            return;
        }
        if (title.length() < 3) {
            etTitle.setError(getString(R.string.error_service_title_required));
            return;
        }
        if (!com.servicelink.app.utils.ValidationUtils.isValidPrice(priceRaw)) {
            etPrice.setError(getString(R.string.error_price_invalid));
            return;
        }
        double price = com.servicelink.app.utils.ValidationUtils.parsePriceOrDefault(priceRaw, 0.0);

        progressBar.setVisibility(View.VISIBLE);
        btnAddService.setEnabled(false);

        ServiceUpsertRequest req = new ServiceUpsertRequest(
                title,
                selectedCategoryId,
                desc,
                price,
                getString(R.string.service_per_visit_default),
                uploadedImageUrl,
                uploadedImagePublicId,
                area,
                true
        );

        createCall = serviceRepository.createProviderService(req, new ServiceRepository.ServiceMutationCallback() {
            @Override
            public void onSuccess(Service service, String message) {
                createCall = null;
                progressBar.setVisibility(View.GONE);
                btnAddService.setEnabled(true);
                if (isFinishing() || isDestroyed()) return;
                if (service != null) {
                    submittedServices.add(0, service);
                    renderSubmittedList();
                }
                etTitle.setText("");
                etPrice.setText("");
                etDescription.setText("");
                uploadedImageUrl = null;
                uploadedImagePublicId = null;
                ivPreview.setVisibility(View.GONE);
                Toast.makeText(ProviderOnboardingActivity.this, R.string.service_created_success, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message, int statusCode) {
                createCall = null;
                progressBar.setVisibility(View.GONE);
                btnAddService.setEnabled(true);
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(ProviderOnboardingActivity.this, message, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (uploadCall != null) uploadCall.cancel();
        if (createCall != null) createCall.cancel();
        super.onDestroy();
    }

    private void renderSubmittedList() {
        tvSubmittedHeader.setText(getString(R.string.onboarding_added_header, submittedServices.size()));
        containerSubmitted.removeAllViews();
        for (Service svc : submittedServices) {
            TextView tv = new TextView(this);
            tv.setText("• " + svc.getTitle() + " — " + CurrencyFormatter.format(svc.getPrice(), svc.getCurrency(), svc.getPriceUnit()));
            tv.setTextColor(getColor(R.color.text_primary));
            tv.setTextSize(14f);
            tv.setPadding(0, 6, 0, 6);
            containerSubmitted.addView(tv);
        }
    }

    private void openDashboard() {
        Intent intent = new Intent(this, ProviderDashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
