package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AuthRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.SessionManager;
import com.servicelink.app.utils.ValidationUtils;

import retrofit2.Call;

/**
 * Registers Customer or Service Provider accounts against POST /api/auth/register.
 */
public class RegisterActivity extends AppCompatActivity {

    private MaterialCardView cardRoleCustomer;
    private MaterialCardView cardRoleProvider;
    private TextView tvRoleCustomerTitle;
    private TextView tvRoleProviderTitle;
    private String selectedRole = Constants.ROLE_CUSTOMER;
    private TextInputLayout tilName;
    private TextInputLayout tilUsername;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPhone;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirmPassword;
    private TextInputEditText etName;
    private TextInputEditText etUsername;
    private TextInputEditText etEmail;
    private TextInputEditText etPhone;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;
    private MaterialCheckBox cbTerms;
    private MaterialButton btnRegister;
    private LinearProgressIndicator progressRegister;
    private MaterialCardView cardRegisterError;
    private TextView tvRegisterError;
    private TextView tvGoToLogin;

    private AuthRepository authRepository;
    private SessionManager sessionManager;
    private Call<AuthResponse> activeRegisterCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        authRepository = new AuthRepository(this);
        sessionManager = new SessionManager(this);

        ImageButton btnBack = findViewById(R.id.btnRegisterBack);
        cardRoleCustomer = findViewById(R.id.cardRoleCustomer);
        cardRoleProvider = findViewById(R.id.cardRoleProvider);
        tvRoleCustomerTitle = findViewById(R.id.tvRoleCustomerTitle);
        tvRoleProviderTitle = findViewById(R.id.tvRoleProviderTitle);
        tilName = findViewById(R.id.tilRegisterName);
        tilUsername = findViewById(R.id.tilRegisterUsername);
        tilEmail = findViewById(R.id.tilRegisterEmail);
        tilPhone = findViewById(R.id.tilRegisterPhone);
        tilPassword = findViewById(R.id.tilRegisterPassword);
        tilConfirmPassword = findViewById(R.id.tilRegisterConfirmPassword);
        etName = findViewById(R.id.etRegisterName);
        etUsername = findViewById(R.id.etRegisterUsername);
        etEmail = findViewById(R.id.etRegisterEmail);
        etPhone = findViewById(R.id.etRegisterPhone);
        etPassword = findViewById(R.id.etRegisterPassword);
        etConfirmPassword = findViewById(R.id.etRegisterConfirmPassword);
        cbTerms = findViewById(R.id.cbAcceptTerms);
        btnRegister = findViewById(R.id.btnRegister);
        progressRegister = findViewById(R.id.progressRegister);
        cardRegisterError = findViewById(R.id.cardRegisterError);
        tvRegisterError = findViewById(R.id.tvRegisterError);

        TextView tvViewTerms = findViewById(R.id.tvViewTerms);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        tvViewTerms.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.terms_title)
                .setMessage(R.string.terms_summary)
                .setPositiveButton(R.string.action_dismiss, null)
                .show());

        tvGoToLogin.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
            finish();
        });

        cardRoleCustomer.setOnClickListener(v -> selectRole(Constants.ROLE_CUSTOMER));
        cardRoleProvider.setOnClickListener(v -> selectRole(Constants.ROLE_PROVIDER));
        selectRole(Constants.ROLE_CUSTOMER);

        btnRegister.setOnClickListener(v -> attemptRegistration());
        etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptRegistration();
                return true;
            }
            return false;
        });
    }

    private void selectRole(String role) {
        if (activeRegisterCall != null) {
            return;
        }
        selectedRole = Constants.ROLE_PROVIDER.equals(role) ? Constants.ROLE_PROVIDER : Constants.ROLE_CUSTOMER;
        boolean isCustomer = Constants.ROLE_CUSTOMER.equals(selectedRole);

        int selectedBg = ContextCompat.getColor(this, R.color.forest_soft_mint);
        int defaultBg = ContextCompat.getColor(this, R.color.white);
        int selectedStroke = ContextCompat.getColor(this, R.color.forest_green);
        int defaultStroke = ContextCompat.getColor(this, R.color.border_subtle);
        int selectedText = ContextCompat.getColor(this, R.color.forest_deep);
        int defaultText = ContextCompat.getColor(this, R.color.forest_charcoal);
        int stroke2dp = Math.round(2 * getResources().getDisplayMetrics().density);
        int stroke1dp = Math.round(1 * getResources().getDisplayMetrics().density);

        cardRoleCustomer.setCardBackgroundColor(isCustomer ? selectedBg : defaultBg);
        cardRoleCustomer.setStrokeColor(isCustomer ? selectedStroke : defaultStroke);
        cardRoleCustomer.setStrokeWidth(isCustomer ? stroke2dp : stroke1dp);
        tvRoleCustomerTitle.setTextColor(isCustomer ? selectedText : defaultText);

        cardRoleProvider.setCardBackgroundColor(!isCustomer ? selectedBg : defaultBg);
        cardRoleProvider.setStrokeColor(!isCustomer ? selectedStroke : defaultStroke);
        cardRoleProvider.setStrokeWidth(!isCustomer ? stroke2dp : stroke1dp);
        tvRoleProviderTitle.setTextColor(!isCustomer ? selectedText : defaultText);
    }

    private void attemptRegistration() {
        if (activeRegisterCall != null) {
            return;
        }

        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        String username = etUsername.getText() == null ? "" : ValidationUtils.normalizeUsername(etUsername.getText().toString());
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        String phone = etPhone.getText() == null ? "" : etPhone.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText() == null ? "" : etConfirmPassword.getText().toString();

        tilName.setError(null);
        tilUsername.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
        cardRegisterError.setVisibility(View.GONE);

        boolean hasError = false;
        if (!ValidationUtils.isValidName(name)) {
            tilName.setError(getString(R.string.error_name_required));
            hasError = true;
        }
        if (!ValidationUtils.isValidUsername(username)) {
            tilUsername.setError(getString(R.string.error_username_invalid));
            hasError = true;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            tilEmail.setError(getString(R.string.error_email_invalid));
            hasError = true;
        }
        if (!ValidationUtils.isValidPhone(phone)) {
            tilPhone.setError(getString(R.string.error_phone_invalid));
            hasError = true;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            tilPassword.setError(getString(R.string.error_password_short));
            hasError = true;
        }
        if (!ValidationUtils.doPasswordsMatch(password, confirmPassword)) {
            tilConfirmPassword.setError(getString(R.string.error_password_mismatch));
            hasError = true;
        }
        if (!cbTerms.isChecked()) {
            Toast.makeText(this, R.string.error_terms_required, Toast.LENGTH_SHORT).show();
            hasError = true;
        }
        if (hasError) {
            return;
        }

        String roleToRegister = selectedRole;

        setLoading(true);
        activeRegisterCall = authRepository.register(
                name,
                username,
                email,
                phone,
                password,
                confirmPassword,
                roleToRegister,
                new AuthRepository.AuthCallback() {
                    @Override
                    public void onSuccess(User user, String message) {
                        activeRegisterCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        if (sessionManager.isLoggedIn() && user != null) {
                            Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_SHORT).show();
                            if (Constants.ROLE_PROVIDER.equals(Constants.normalizeRole(user.getRole()))) {
                                Intent onboarding = new Intent(RegisterActivity.this, ProviderOnboardingActivity.class);
                                onboarding.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(onboarding);
                                finish();
                            } else {
                                NavigationHelper.openDashboardForRole(RegisterActivity.this, user.getRole(), true);
                            }
                        } else {
                            Toast.makeText(RegisterActivity.this, R.string.register_success_login_prompt, Toast.LENGTH_LONG).show();
                            Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                            startActivity(intent);
                            finish();
                        }
                    }

                    @Override
                    public void onError(String errorMessage, int statusCode) {
                        activeRegisterCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        tvRegisterError.setText(errorMessage);
                        cardRegisterError.setVisibility(View.VISIBLE);
                        if (statusCode == 409) {
                            if (errorMessage != null && errorMessage.toLowerCase(java.util.Locale.US).contains("username")) {
                                tilUsername.setError(errorMessage);
                            } else {
                                tilEmail.setError(errorMessage);
                            }
                        }
                    }
                }
        );
    }

    private void setLoading(boolean loading) {
        btnRegister.setEnabled(!loading);
        cardRoleCustomer.setEnabled(!loading);
        cardRoleProvider.setEnabled(!loading);
        etName.setEnabled(!loading);
        etUsername.setEnabled(!loading);
        etEmail.setEnabled(!loading);
        etPhone.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        etConfirmPassword.setEnabled(!loading);
        cbTerms.setEnabled(!loading);
        tvGoToLogin.setEnabled(!loading);
        btnRegister.setText(loading ? R.string.creating_account_progress : R.string.register_button);
        progressRegister.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (activeRegisterCall != null) {
            activeRegisterCall.cancel();
            activeRegisterCall = null;
        }
        super.onDestroy();
    }
}
