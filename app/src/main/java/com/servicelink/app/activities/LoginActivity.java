package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.BuildConfig;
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
 * Authenticates users against POST /api/auth/login and routes strictly by backend role.
 */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilUsername;
    private TextInputLayout tilPassword;
    private TextInputEditText etUsername;
    private TextInputEditText etPassword;
    private MaterialCheckBox cbRememberMe;
    private MaterialButton btnLogin;
    private LinearProgressIndicator progressLogin;
    private MaterialCardView cardLoginError;
    private TextView tvLoginError;
    private TextView tvGoToRegister;

    private SessionManager sessionManager;
    private AuthRepository authRepository;
    private Call<AuthResponse> activeLoginCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        sessionManager = new SessionManager(this);
        authRepository = new AuthRepository(this);

        if (sessionManager.isLoggedIn()) {
            NavigationHelper.openDashboardForRole(this, sessionManager.getRole(), true);
            return;
        }

        tilUsername = findViewById(R.id.tilLoginUsername);
        tilPassword = findViewById(R.id.tilLoginPassword);
        etUsername = findViewById(R.id.etLoginUsername);
        etPassword = findViewById(R.id.etLoginPassword);
        cbRememberMe = findViewById(R.id.cbRememberMe);
        btnLogin = findViewById(R.id.btnLogin);
        progressLogin = findViewById(R.id.progressLogin);
        cardLoginError = findViewById(R.id.cardLoginError);
        tvLoginError = findViewById(R.id.tvLoginError);

        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvGoToRegister = findViewById(R.id.tvGoToRegister);
        TextView tvApiInfo = findViewById(R.id.tvLoginApiInfo);

        if (BuildConfig.DEBUG) {
            tvApiInfo.setVisibility(View.VISIBLE);
            tvApiInfo.setText(getString(R.string.auth_server_info, Constants.BASE_URL));
        } else {
            tvApiInfo.setVisibility(View.GONE);
        }

        if (sessionManager.isRememberMeEnabled()) {
            cbRememberMe.setChecked(true);
            etUsername.setText(sessionManager.getSavedUsername());
        }

        String notice = getIntent().getStringExtra(Constants.EXTRA_AUTH_NOTICE);
        if (notice != null && !notice.trim().isEmpty()) {
            showBannerError(notice);
        }

        btnLogin.setOnClickListener(v -> attemptLogin());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });

        tvForgotPassword.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.forgot_password_title)
                .setMessage(R.string.forgot_password_message)
                .setPositiveButton(R.string.action_dismiss, null)
                .show());

        tvGoToRegister.setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class))
        );
    }

    private void attemptLogin() {
        if (activeLoginCall != null) {
            return;
        }

        String username = etUsername.getText() == null ? "" : ValidationUtils.normalizeUsername(etUsername.getText().toString());
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        tilUsername.setError(null);
        tilPassword.setError(null);
        hideBannerError();

        boolean hasError = false;
        if (!ValidationUtils.isValidUsername(username)) {
            tilUsername.setError(getString(R.string.error_username_invalid));
            hasError = true;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            tilPassword.setError(getString(R.string.error_password_short));
            hasError = true;
        }
        if (hasError) {
            return;
        }

        setLoading(true);
        activeLoginCall = authRepository.login(
                username,
                password,
                cbRememberMe.isChecked(),
                new AuthRepository.AuthCallback() {
                    @Override
                    public void onSuccess(User user, String message) {
                        activeLoginCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_SHORT).show();
                        NavigationHelper.openDashboardForRole(LoginActivity.this, user.getRole(), true);
                    }

                    @Override
                    public void onError(String errorMessage, int statusCode) {
                        activeLoginCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        showBannerError(errorMessage);
                        if (statusCode == 401) {
                            tilPassword.setError(errorMessage);
                        }
                    }
                }
        );
    }

    private void showBannerError(String message) {
        tvLoginError.setText(message);
        cardLoginError.setVisibility(View.VISIBLE);
    }

    private void hideBannerError() {
        cardLoginError.setVisibility(View.GONE);
    }

    private void setLoading(boolean loading) {
        btnLogin.setEnabled(!loading);
        etUsername.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        cbRememberMe.setEnabled(!loading);
        tvGoToRegister.setEnabled(!loading);
        btnLogin.setText(loading ? R.string.signing_in_progress : R.string.login_button);
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (activeLoginCall != null) {
            activeLoginCall.cancel();
            activeLoginCall = null;
        }
        super.onDestroy();
    }
}
