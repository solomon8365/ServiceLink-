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
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AuthRepository;
import com.servicelink.app.repositories.MediaRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import retrofit2.Call;

/**
 * Authenticated user profile screen supporting Cloudinary avatar upload,
 * profile updates, and secure sign-out.
 */
public class ProfileActivity extends AppCompatActivity {

    private AuthRepository authRepository;
    private MediaRepository mediaRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvInitials;
    private ImageView ivAvatar;
    private TextView tvUploadStatus;
    private TextView tvName;
    private TextView tvRoleBadge;
    private TextView tvEmail;
    private TextView tvPhone;

    private TextInputLayout tilFullName;
    private TextInputLayout tilPhone;
    private TextInputEditText etFullName;
    private TextInputEditText etPhone;

    private View btnChangePhoto;
    private MaterialButton btnSaveProfile;
    private View btnLogout;

    private String currentAvatarUrl = "";
    private String currentAvatarPublicId = "";
    private Call<MediaUploadResponse> uploadCall;
    private Call<AuthResponse> updateCall;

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

        User user = NavigationHelper.requireAuthenticatedRole(this);
        if (user == null) {
            return;
        }

        setContentView(R.layout.activity_profile);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        authRepository = new AuthRepository(this);
        mediaRepository = new MediaRepository(this);
        String role = Constants.normalizeRole(user.getRole());

        progressBar = findViewById(R.id.progressProfile);
        cardError = findViewById(R.id.cardProfileError);
        tvError = findViewById(R.id.tvProfileError);
        tvInitials = findViewById(R.id.tvProfileInitials);
        ivAvatar = findViewById(R.id.ivProfileAvatar);
        tvUploadStatus = findViewById(R.id.tvProfileUploadStatus);
        tvName = findViewById(R.id.tvProfileName);
        tvRoleBadge = findViewById(R.id.tvProfileRoleBadge);
        tvEmail = findViewById(R.id.tvProfileEmail);
        tvPhone = findViewById(R.id.tvProfilePhone);

        tilFullName = findViewById(R.id.tilProfileFullName);
        tilPhone = findViewById(R.id.tilProfilePhone);
        etFullName = findViewById(R.id.etProfileFullName);
        etPhone = findViewById(R.id.etProfilePhone);

        btnChangePhoto = findViewById(R.id.btnChangeProfilePhoto);
        btnSaveProfile = findViewById(R.id.btnSaveCustomerProfile);
        btnLogout = findViewById(R.id.rowProfileLogout);

        bindUser(user);

        View frameAvatar = findViewById(R.id.frameProfileAvatar);
        if (frameAvatar != null) {
            frameAvatar.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        }
        btnChangePhoto.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnSaveProfile.setOnClickListener(v -> attemptSaveProfile());

        View rowSettings = findViewById(R.id.rowProfileSettings);
        if (rowSettings != null) {
            rowSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        }
        View rowNotifications = findViewById(R.id.rowProfileNotifications);
        if (rowNotifications != null) {
            rowNotifications.setOnClickListener(v -> startActivity(new Intent(this, NotificationsActivity.class)));
        }
        View rowAccount = findViewById(R.id.rowProfileAccount);
        View cardAccountDetails = findViewById(R.id.cardAccountDetails);
        if (rowAccount != null && cardAccountDetails != null) {
            rowAccount.setOnClickListener(v -> cardAccountDetails.setVisibility(
                    cardAccountDetails.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        }
        View rowSupport = findViewById(R.id.rowProfileSupport);
        if (rowSupport != null) {
            rowSupport.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        }
        btnLogout.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.confirm_action_yes, (dialog, which) -> performLogout())
                .setNegativeButton(R.string.action_dismiss, null)
                .show());

        BottomNavigationView bottomNav = findViewById(R.id.bottomNavProfile);
        int selectedMenu = R.id.nav_customer_profile;
        if (Constants.ROLE_PROVIDER.equals(role)) {
            selectedMenu = R.id.nav_provider_profile;
        } else if (Constants.ROLE_ADMIN.equals(role)) {
            selectedMenu = R.id.nav_admin_profile;
        }
        NavigationHelper.setupBottomNavigation(this, bottomNav, role, selectedMenu);
    }

    @Override
    protected void onResume() {
        super.onResume();
        User user = NavigationHelper.requireAuthenticatedRole(this);
        if (user != null) {
            bindUser(user);
        }
    }

    private void bindUser(User user) {
        if (user == null) {
            return;
        }
        String role = Constants.normalizeRole(user.getRole());
        tvInitials.setText(user.getInitials());
        tvName.setText(user.getFullName());
        tvRoleBadge.setText(formatRoleLabel(role));
        String emailText = user.getEmail() != null && !user.getEmail().isEmpty() ? user.getEmail() : "-";
        String usernameText = user.getUsername() != null && !user.getUsername().isEmpty()
                ? "@" + user.getUsername() + " • " + emailText
                : emailText;
        tvEmail.setText(usernameText);
        tvPhone.setText(getString(R.string.profile_phone_prefix, user.getPhone() != null && !user.getPhone().isEmpty() ? user.getPhone() : "-"));

        etFullName.setText(user.getFullName());
        etPhone.setText(user.getPhone());

        currentAvatarUrl = user.getAvatarUrl();
        currentAvatarPublicId = user.getAvatarPublicId();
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
        if (uploadCall != null || updateCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        tvUploadStatus.setVisibility(View.VISIBLE);
        tvUploadStatus.setText(R.string.uploading_image);
        btnChangePhoto.setEnabled(false);
        btnSaveProfile.setEnabled(false);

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
                        persistAvatarToBackend(imageUrl, publicId);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        uploadCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
                        btnSaveProfile.setEnabled(true);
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
            btnSaveProfile.setEnabled(true);
            tvUploadStatus.setVisibility(View.GONE);
        }
    }

    private void persistAvatarToBackend(String imageUrl, String publicId) {
        updateCall = mediaRepository.updateMyAvatar(
                imageUrl,
                publicId,
                new MediaRepository.ProfileUpdateCallback() {
                    @Override
                    public void onSuccess(User user, String message) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
                        btnSaveProfile.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        bindUser(user);
                        tvUploadStatus.setText(R.string.image_uploaded_success);
                        Toast.makeText(ProfileActivity.this, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnChangePhoto.setEnabled(true);
                        btnSaveProfile.setEnabled(true);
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

    private void attemptSaveProfile() {
        if (updateCall != null || uploadCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);
        tilFullName.setError(null);
        tilPhone.setError(null);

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

        progressBar.setVisibility(View.VISIBLE);
        btnSaveProfile.setEnabled(false);
        btnChangePhoto.setEnabled(false);

        updateCall = mediaRepository.updateMyProfile(
                fullName,
                phone,
                currentAvatarUrl,
                currentAvatarPublicId,
                new MediaRepository.ProfileUpdateCallback() {
                    @Override
                    public void onSuccess(User user, String message) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSaveProfile.setEnabled(true);
                        btnChangePhoto.setEnabled(true);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        bindUser(user);
                        Toast.makeText(ProfileActivity.this, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        updateCall = null;
                        progressBar.setVisibility(View.GONE);
                        btnSaveProfile.setEnabled(true);
                        btnChangePhoto.setEnabled(true);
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
            Toast.makeText(ProfileActivity.this, message, Toast.LENGTH_SHORT).show();
            NavigationHelper.logoutToLogin(ProfileActivity.this);
        });
    }

    private String formatRoleLabel(String role) {
        if (Constants.ROLE_PROVIDER.equals(role)) {
            return getString(R.string.role_provider);
        } else if (Constants.ROLE_ADMIN.equals(role)) {
            return getString(R.string.role_admin);
        }
        return getString(R.string.role_customer);
    }

    @Override
    protected void onDestroy() {
        if (uploadCall != null) {
            uploadCall.cancel();
        }
        if (updateCall != null) {
            updateCall.cancel();
        }
        super.onDestroy();
    }
}
