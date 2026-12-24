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
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.repositories.CategoryRepository;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.IconMapper;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Allows Administrators to create a new service category with duplicate name validation
 * and optional backend-mediated image upload.
 */
public class AddCategoryActivity extends AppCompatActivity {

    private static final String[] ICON_KEYS = new String[]{
            "plumbing", "electrical", "cleaning", "painting",
            "carpentry", "transportation", "beauty", "computer_repair", "other"
    };

    private static final String[] ICON_LABELS = new String[]{
            "Plumbing", "Electrical", "Cleaning", "Painting",
            "Carpentry", "Transportation", "Beauty & Care", "Computer Repair", "General / Other"
    };

    private CategoryRepository categoryRepository;
    private MediaRepository mediaRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private ImageView ivPreview;
    private TextView tvUploadStatus;
    private MaterialButton btnUploadImage;
    private MaterialButton btnSave;

    private TextInputLayout tilName;
    private TextInputEditText etName;
    private AutoCompleteTextView actvIcon;
    private TextInputEditText etDescription;
    private MaterialSwitch switchActive;

    private final List<String> existingNames = new ArrayList<>();
    private String selectedIconKey = "other";
    private String uploadedImageUrl = "";
    private String uploadedImagePublicId = "";

    private Call<MediaUploadResponse> uploadCall;
    private Call<AdminApiResponses.CategoryMutationResponse> createCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadCategoryImage(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_add_category);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        categoryRepository = new CategoryRepository(this);
        mediaRepository = new MediaRepository(this);

        ArrayList<String> passedNames = getIntent().getStringArrayListExtra(
                AdminCategoriesActivity.EXTRA_EXISTING_CATEGORY_NAMES
        );
        if (passedNames != null) {
            existingNames.addAll(passedNames);
        }

        ImageButton btnBack = findViewById(R.id.btnAddCategoryBack);
        progressBar = findViewById(R.id.progressAddCategory);
        cardError = findViewById(R.id.cardAddCategoryError);
        tvError = findViewById(R.id.tvAddCategoryError);
        ivPreview = findViewById(R.id.ivAddCategoryPreview);
        tvUploadStatus = findViewById(R.id.tvAddCategoryUploadStatus);
        btnUploadImage = findViewById(R.id.btnUploadCategoryImage);
        btnSave = findViewById(R.id.btnSaveNewCategory);

        tilName = findViewById(R.id.tilAddCategoryName);
        etName = findViewById(R.id.etAddCategoryName);
        actvIcon = findViewById(R.id.actvAddCategoryIcon);
        etDescription = findViewById(R.id.etAddCategoryDescription);
        switchActive = findViewById(R.id.switchAddCategoryActive);

        ArrayAdapter<String> iconAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                ICON_LABELS
        );
        actvIcon.setAdapter(iconAdapter);
        actvIcon.setText(ICON_LABELS[ICON_LABELS.length - 1], false);
        actvIcon.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < ICON_KEYS.length) {
                selectedIconKey = ICON_KEYS[position];
                if (uploadedImageUrl.isEmpty()) {
                    ivPreview.setImageResource(IconMapper.resolveCategoryIcon(selectedIconKey, ""));
                }
            }
        });

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnUploadImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSave.setOnClickListener(v -> attemptSave());
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void uploadCategoryImage(Uri uri) {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        tvUploadStatus.setVisibility(View.VISIBLE);
        tvUploadStatus.setText(R.string.uploading_image);
        btnUploadImage.setEnabled(false);
        btnSave.setEnabled(false);

        uploadCall = mediaRepository.uploadImage(
                uri,
                Constants.UPLOAD_FOLDER_CATEGORIES,
                uploadedImagePublicId,
                new MediaRepository.MediaUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String publicId) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnSave.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        uploadedImageUrl = imageUrl;
                        uploadedImagePublicId = publicId;
                        ivPreview.setPadding(0, 0, 0, 0);
                        Glide.with(AddCategoryActivity.this)
                                .load(imageUrl)
                                .circleCrop()
                                .into(ivPreview);
                        tvUploadStatus.setText(R.string.image_uploaded_success);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnUploadImage.setEnabled(true);
                        btnSave.setEnabled(true);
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
            btnSave.setEnabled(true);
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void attemptSave() {
        if (createCall != null || uploadCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        tilName.setError(null);

        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        String description = etDescription.getText() == null ? "" : etDescription.getText().toString().trim();

        if (!ValidationUtils.isValidCategoryName(name)) {
            tilName.setError(getString(R.string.error_category_name_required));
            return;
        }
        if (isDuplicateName(name)) {
            tilName.setError(getString(R.string.error_category_duplicate));
            return;
        }

        btnSave.setEnabled(false);
        btnUploadImage.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        AdminApiRequests.CategoryUpsertRequest request = new AdminApiRequests.CategoryUpsertRequest(
                name,
                description,
                selectedIconKey,
                uploadedImageUrl,
                uploadedImagePublicId,
                switchActive.isChecked()
        );

        createCall = categoryRepository.createCategory(request, new CategoryRepository.CategoryMutationCallback() {
            @Override
            public void onSuccess(Category category, String message) {
                createCall = null;
                progressBar.setVisibility(View.GONE);
                btnSave.setEnabled(true);
                btnUploadImage.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(AddCategoryActivity.this, message, Toast.LENGTH_SHORT).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String message, int statusCode) {
                createCall = null;
                progressBar.setVisibility(View.GONE);
                btnSave.setEnabled(true);
                btnUploadImage.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private boolean isDuplicateName(String candidate) {
        for (String existing : existingNames) {
            if (existing.equalsIgnoreCase(candidate.trim())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (createCall != null) {
            createCall.cancel();
        }
        super.onDestroy();
    }
}
