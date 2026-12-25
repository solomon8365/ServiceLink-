package com.servicelink.app.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AdminRepository;
import com.servicelink.app.repositories.AuthRepository;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import retrofit2.Call;

/**
 * Administrator profile management screen (view/edit permitted profile info, change password, logout).
 * Never permits client-side role elevation.
 */
public class AdminProfileActivity extends AppCompatActivity {

    private AdminRepository adminRepository;
    private AuthRepository authRepository;
    private MediaRepository mediaRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvUploadStatus;
    private MaterialButton btnChangePhoto;
    private TextView tvNameDisplay;
    private TextView tvEmailDisplay;

    private TextInputLayout tilFullName;
    private TextInputLayout tilPhone;
    private TextInputEditText etFullName;
    private TextInputEditText etPhone;
    private MaterialButton btnSaveProfile;

    private TextInputLayout tilCurrentPassword;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirmPassword;
    private TextInputEditText etCurrentPassword;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirmPassword;
    private MaterialButton btnChangePassword;
    private MaterialButton btnLogout;

    private String currentAvatarPublicId = "";
    private Call<AdminApiResponses.UserDetailResponse> profileCall;
    private Call<AdminApiResponses.UserDetailResponse> updateCall;
    private Call<CustomerApiResponses.BasicApiResponse> passwordCall;
    private Call<MediaUploadResponse> uploadCall;
    private Call<AuthResponse> avatarUpdateCall;

    private final ActivityResultLauncher<String> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    uploadAdminAvatar(uri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_admin_profile);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        adminRepository = new AdminRepository(this);
        authRepository = new AuthRepository(this);
        mediaRepository = new MediaRepository(this);

        progressBar = findViewById(R.id.progressAdminProfile);
        cardError = findViewById(R.id.cardAdminProfileError);
        tvError = findViewById(R.id.tvAdminProfileError);

        tvInitials = findViewById(R.id.tvAdminProfileInitials);
        ivAvatar = findViewById(R.id.ivAdminProfileAvatar);
        tvUploadStatus = findViewById(R.id.tvAdminUploadStatus);
        btnChangePhoto = findViewById(R.id.btnChangeAdminPhoto);
        tvNameDisplay = findViewById(R.id.tvAdminProfileNameDisplay);
        tvEmailDisplay = findViewById(R.id.tvAdminProfileEmailDisplay);

        tilFullName = findViewById(R.id.tilAdminFullName);
        tilPhone = findViewById(R.id.tilAdminPhone);
        etFullName = findViewById(R.id.etAdminFullName);
        etPhone = findViewById(R.id.etAdminPhone);
        btnSaveProfile = findViewById(R.id.btnSaveAdminProfile);

        tilCurrentPassword = findViewById(R.id.tilAdminCurrentPassword);
        tilNewPassword = findViewById(R.id.tilAdminNewPassword);
        tilConfirmPassword = findViewById(R.id.tilAdminConfirmPassword);
        etCurrentPassword = findViewById(R.id.etAdminCurrentPassword);
        etNewPassword = findViewById(R.id.etAdminNewPassword);
        etConfirmPassword = findViewById(R.id.etAdminConfirmPassword);
        btnChangePassword = findViewById(R.id.btnChangeAdminPassword);
        btnLogout = findViewById(R.id.btnAdminProfileLogout);

        bindUser(currentUser);

        btnChangePhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSaveProfile.setOnClickListener(v -> saveProfile());
        btnChangePassword.setOnClickListener(v -> changePassword());
        MaterialButton btnSettings = findViewById(R.id.btnAdminOpenSettings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        }
        btnLogout.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performLogout())
                .setNegativeButton(R.string.action_dismiss, null)
                .show());

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavAdminProfile);
        NavigationHelper.setupBottomNavigation(this, bottomNav, Constants.ROLE_ADMIN, R.id.nav_admin_profile);

        loadProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void loadProfile() {
        if (profileCall != null) {
            profileCall.cancel();
        }
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        profileCall = adminRepository.getAdminProfile(new AdminRepository.ProfileCallback() {
            @Override
            public void onSuccess(User user, String message) {
                profileCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindUser(user);
            }

            @Override
            public void onError(String message, int statusCode) {
                profileCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindUser(User user) {
        if (user == null) {
            return;
        }
        tvInitials.setText(user.getInitials());
        tvNameDisplay.setText(user.getFullName());
        String emailText = !user.getEmail().isEmpty() ? user.getEmail() : "-";
        tvEmailDisplay.setText(!user.getUsername().isEmpty() ? "@" + user.getUsername() + " • " + emailText : emailText);
        etFullName.setText(user.getFullName());
        etPhone.setText(user.getPhone());

        currentAvatarPublicId = user.getAvatarPublicId();
        String avatarUrl = user.getAvatarUrl();
        if (!avatarUrl.isEmpty()) {
            ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(this).load(avatarUrl).circleCrop().into(ivAvatar);
        } else {
            ivAvatar.setVisibility(View.GONE);
        }
    }

    private void uploadAdminAvatar(Uri uri) {
        if (uploadCall != null || avatarUpdateCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        tvUploadStatus.setVisibility(View.VISIBLE);
        tvUploadStatus.setText(R.string.uploading_image);
        btnChangePhoto.setEnabled(false);

        uploadCall = mediaRepository.uploadImage(
                uri,
                Constants.UPLOAD_FOLDER_AVATARS,
                currentAvatarPublicId,
                new MediaRepository.MediaUploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String publicId) {
                        uploadCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        avatarUpdateCall = mediaRepository.updateMyAvatar(
                                imageUrl,
                                publicId,
                                new MediaRepository.ProfileUpdateCallback() {
                                    @Override
                                    public void onSuccess(User user, String message) {
                                        avatarUpdateCall = null;
                                        progressBar.setVisibility(View.GONE);
                                        btnChangePhoto.setEnabled(true);
                                        if (isFinishing() || isDestroyed()) {
                                            return;
                                        }
                                        bindUser(user);
                                        tvUploadStatus.setText(R.string.image_uploaded_success);
                                        Toast.makeText(AdminProfileActivity.this, message, Toast.LENGTH_SHORT).show();
                                    }

                                    @Override
                                    public void onError(String message, int statusCode) {
                                        avatarUpdateCall = null;
                                        progressBar.setVisibility(View.GONE);
                                        btnChangePhoto.setEnabled(true);
                                        if (isFinishing() || isDestroyed()) {
                                            return;
                                        }
                                        tvUploadStatus.setVisibility(View.GONE);
                                        tvError.setText(message);
                                        cardError.setVisibility(View.VISIBLE);
                                    }
                                }
                        );
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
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
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void saveProfile() {
        if (updateCall != null) {
            return;
        }
        tilFullName.setError(null);
        tilPhone.setError(null);
        cardError.setVisibility(View.GONE);

        String fullName = etFullName.getText() == null ? "" : etFullName.getText().toString().trim();
        String phone = etPhone.getText() == null ? "" : etPhone.getText().toString().trim();

        boolean valid = true;
        if (!ValidationUtils.isValidName(fullName)) {
            tilFullName.setError(getString(R.string.error_name_required));
            valid = false;
        }
        if (!phone.isEmpty() && !ValidationUtils.isValidPhone(phone)) {
            tilPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        }
        if (!valid) {
            return;
        }

        btnSaveProfile.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        updateCall = adminRepository.updateAdminProfile(fullName, phone, new AdminRepository.ProfileCallback() {
            @Override
            public void onSuccess(User user, String message) {
                updateCall = null;
                progressBar.setVisibility(View.GONE);
                btnSaveProfile.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindUser(user);
                Toast.makeText(AdminProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message, int statusCode) {
                updateCall = null;
                progressBar.setVisibility(View.GONE);
                btnSaveProfile.setEnabled(true);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void changePassword() {
        if (passwordCall != null) {
            return;
        }
        tilCurrentPassword.setError(null);
        tilNewPassword.setError(null);
        tilConfirmPassword.setError(null);
        cardError.setVisibility(View.GONE);

        String currentPass = etCurrentPassword.getText() == null ? "" : etCurrentPassword.getText().toString();
        String newPass = etNewPassword.getText() == null ? "" : etNewPassword.getText().toString();
        String confirmPass = etConfirmPassword.getText() == null ? "" : etConfirmPassword.getText().toString();

        boolean valid = true;
        if (!ValidationUtils.isNonEmpty(currentPass)) {
            tilCurrentPassword.setError(getString(R.string.error_current_password_required));
            valid = false;
        }
        if (!ValidationUtils.isValidPassword(newPass)) {
            tilNewPassword.setError(getString(R.string.error_password_short));
            valid = false;
        }
        if (!ValidationUtils.doPasswordsMatch(newPass, confirmPass)) {
            tilConfirmPassword.setError(getString(R.string.error_password_mismatch));
            valid = false;
        }
        if (!valid) {
            return;
        }

        btnChangePassword.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        passwordCall = adminRepository.changeAdminPassword(
                currentPass,
                newPass,
                confirmPass,
                new AdminRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String message) {
                        passwordCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePassword.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        etCurrentPassword.setText("");
                        etNewPassword.setText("");
                        etConfirmPassword.setText("");
                        Toast.makeText(AdminProfileActivity.this, message, Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        passwordCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePassword.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void performLogout() {
        btnLogout.setEnabled(false);
        authRepository.logout((success, message) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(AdminProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            NavigationHelper.logoutToLogin(AdminProfileActivity.this);
        });
    }

    @Override
    protected void onDestroy() {
        if (profileCall != null) {
            profileCall.cancel();
        }
        if (updateCall != null) {
            updateCall.cancel();
        }
        if (passwordCall != null) {
            passwordCall.cancel();
        }
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (avatarUpdateCall != null) {
            avatarUpdateCall.cancel();
        }
        super.onDestroy();
    }
}
