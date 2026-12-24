package com.servicelink.app.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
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
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.ProviderProfileUpdateRequest;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import retrofit2.Call;

/**
 * Allows an authenticated Service Provider to edit their profile details and upload a profile photo.
 */
public class EditProviderProfileActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private MediaRepository mediaRepository;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvUploadStatus;
    private MaterialButton btnChangePhoto;
    private MaterialButton btnSave;

    private TextInputLayout tilFullName;
    private TextInputLayout tilBusinessName;
    private TextInputLayout tilPhone;
    private TextInputLayout tilEmail;
    private TextInputLayout tilSpecialty;
    private TextInputLayout tilLocation;
    private TextInputLayout tilExperience;
    private TextInputLayout tilBio;

    private TextInputEditText etFullName;
    private TextInputEditText etBusinessName;
    private TextInputEditText etPhone;
    private TextInputEditText etEmail;
    private TextInputEditText etSpecialty;
    private TextInputEditText etLocation;
    private TextInputEditText etExperience;
    private TextInputEditText etBio;

    private String currentAvatarUrl = "";
    private String currentAvatarPublicId = "";
    private Call<ProviderApiResponses.ProfileResponse> loadCall;
    private Call<ProviderApiResponses.ProfileResponse> saveCall;
    private Call<MediaUploadResponse> uploadCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadAvatarImage(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_edit_provider_profile);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);
        mediaRepository = new MediaRepository(this);

        ImageButton btnBack = findViewById(R.id.btnEditProviderProfileBack);
        progressBar = findViewById(R.id.progressEditProviderProfile);
        cardError = findViewById(R.id.cardEditProviderProfileError);
        tvError = findViewById(R.id.tvEditProviderProfileError);
        tvInitials = findViewById(R.id.tvEditProviderInitials);
        ivAvatar = findViewById(R.id.ivEditProviderAvatar);
        tvUploadStatus = findViewById(R.id.tvUploadAvatarStatus);
        btnChangePhoto = findViewById(R.id.btnChangeProviderPhoto);
        btnSave = findViewById(R.id.btnSaveProviderProfile);

        tilFullName = findViewById(R.id.tilEditProviderFullName);
        tilBusinessName = findViewById(R.id.tilEditProviderBusinessName);
        tilPhone = findViewById(R.id.tilEditProviderPhone);
        tilEmail = findViewById(R.id.tilEditProviderEmail);
        tilSpecialty = findViewById(R.id.tilEditProviderSpecialty);
        tilLocation = findViewById(R.id.tilEditProviderLocation);
        tilExperience = findViewById(R.id.tilEditProviderExperience);
        tilBio = findViewById(R.id.tilEditProviderBio);

        etFullName = findViewById(R.id.etEditProviderFullName);
        etBusinessName = findViewById(R.id.etEditProviderBusinessName);
        etPhone = findViewById(R.id.etEditProviderPhone);
        etEmail = findViewById(R.id.etEditProviderEmail);
        etSpecialty = findViewById(R.id.etEditProviderSpecialty);
        etLocation = findViewById(R.id.etEditProviderLocation);
        etExperience = findViewById(R.id.etEditProviderExperience);
        etBio = findViewById(R.id.etEditProviderBio);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnChangePhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSave.setOnClickListener(v -> attemptSave());

        MaterialButton btnMapLocation = findViewById(R.id.btnEditProviderMapLocation);
        if (btnMapLocation != null) {
            btnMapLocation.setOnClickListener(v -> {
                Intent mapIntent = new Intent(this, ProviderMapActivity.class);
                mapIntent.putExtra(Constants.EXTRA_MAP_MODE, Constants.MAP_MODE_PROVIDER_PICKER);
                if (etLocation.getText() != null) {
                    mapIntent.putExtra("extra_location_name", etLocation.getText().toString().trim());
                }
                startActivity(mapIntent);
            });
        }

        Provider passedProvider = (Provider) getIntent().getSerializableExtra(Constants.EXTRA_PROVIDER);
        if (passedProvider != null) {
            populateForm(passedProvider, currentUser);
        } else {
            tvInitials.setText(currentUser.getInitials());
            etFullName.setText(currentUser.getFullName());
            etEmail.setText(currentUser.getEmail());
            etPhone.setText(currentUser.getPhone());
            fetchCurrentProfile(currentUser);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
    }

    private void fetchCurrentProfile(User fallbackUser) {
        if (loadCall != null) {
            loadCall.cancel();
        }
        progressBar.setVisibility(View.VISIBLE);
        loadCall = providerRepository.getMyProfile(new ProviderRepository.ProfileCallback() {
            @Override
            public void onSuccess(Provider provider, String message) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                populateForm(provider, fallbackUser);
            }

            @Override
            public void onError(String message, int statusCode) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void populateForm(Provider provider, User user) {
        tvInitials.setText(provider.getInitials());
        etFullName.setText(!provider.getFullName().isEmpty() ? provider.getFullName() : user.getFullName());
        etBusinessName.setText(provider.getBusinessName());
        etPhone.setText(!provider.getPhone().isEmpty() ? provider.getPhone() : user.getPhone());
        etEmail.setText(!provider.getEmail().isEmpty() ? provider.getEmail() : user.getEmail());
        etSpecialty.setText(provider.getSpecialty());
        etLocation.setText(provider.getLocation());
        if (provider.getYearsOfExperience() > 0) {
            etExperience.setText(String.valueOf(provider.getYearsOfExperience()));
        }
        etBio.setText(provider.getDescription());

        currentAvatarUrl = provider.getAvatarUrl() != null ? provider.getAvatarUrl() : "";
        currentAvatarPublicId = provider.getAvatarPublicId();
        if (currentAvatarPublicId.isEmpty() && user != null) {
            currentAvatarPublicId = user.getAvatarPublicId();
        }
        displayAvatar(currentAvatarUrl);
    }

    private void displayAvatar(String url) {
        if (url != null && !url.trim().isEmpty()) {
            ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(url)
                    .circleCrop()
                    .into(ivAvatar);
        } else {
            ivAvatar.setVisibility(View.GONE);
        }
    }

    private void uploadAvatarImage(Uri uri) {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        tvUploadStatus.setVisibility(View.VISIBLE);
        tvUploadStatus.setText(R.string.uploading_image);
        btnChangePhoto.setEnabled(false);
        btnSave.setEnabled(false);

        uploadCall = mediaRepository.uploadImage(
                uri,
                Constants.UPLOAD_FOLDER_AVATARS,
                currentAvatarPublicId,
                new MediaRepository.MediaUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String publicId) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
                        btnSave.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        currentAvatarUrl = imageUrl;
                        currentAvatarPublicId = publicId;
                        displayAvatar(imageUrl);
                        tvUploadStatus.setText(R.string.image_uploaded_success);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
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
            btnChangePhoto.setEnabled(true);
            btnSave.setEnabled(true);
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void attemptSave() {
        if (saveCall != null || uploadCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        tilFullName.setError(null);
        tilBusinessName.setError(null);
        tilPhone.setError(null);
        tilEmail.setError(null);
        tilLocation.setError(null);
        tilExperience.setError(null);

        String fullName = textOf(etFullName);
        String businessName = textOf(etBusinessName);
        String phone = textOf(etPhone);
        String email = textOf(etEmail);
        String specialty = textOf(etSpecialty);
        String location = textOf(etLocation);
        String yearsText = textOf(etExperience);
        String bio = textOf(etBio);

        boolean valid = true;
        if (!ValidationUtils.isValidName(fullName)) {
            tilFullName.setError(getString(R.string.error_name_required));
            valid = false;
        }
        if (!ValidationUtils.isValidName(businessName)) {
            tilBusinessName.setError(getString(R.string.error_business_name_required));
            valid = false;
        }
        if (!ValidationUtils.isValidPhone(phone)) {
            tilPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        }
        if (!ValidationUtils.isNonEmpty(location)) {
            tilLocation.setError(getString(R.string.error_location_area_required));
            valid = false;
        }
        if (!ValidationUtils.isValidYearsOfExperience(yearsText)) {
            tilExperience.setError(getString(R.string.error_experience_invalid));
            valid = false;
        }
        if (!valid) {
            return;
        }

        int years = yearsText.isEmpty() ? 0 : Integer.parseInt(yearsText);

        setSavingState(true);
        ProviderProfileUpdateRequest request = new ProviderProfileUpdateRequest(
                fullName,
                businessName,
                phone,
                email,
                bio,
                location,
                specialty,
                years,
                currentAvatarUrl,
                currentAvatarPublicId
        );

        saveCall = providerRepository.updateMyProfile(request, new ProviderRepository.ProfileCallback() {
            @Override
            public void onSuccess(Provider provider, String message) {
                saveCall = null;
                setSavingState(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(EditProviderProfileActivity.this, message, Toast.LENGTH_LONG).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onError(String message, int statusCode) {
                saveCall = null;
                setSavingState(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void setSavingState(boolean saving) {
        btnSave.setEnabled(!saving);
        btnChangePhoto.setEnabled(!saving);
        progressBar.setVisibility(saving ? View.VISIBLE : View.GONE);
    }

    private String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    @Override
    protected void onDestroy() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        if (saveCall != null) {
            saveCall.cancel();
        }
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        super.onDestroy();
    }
}
