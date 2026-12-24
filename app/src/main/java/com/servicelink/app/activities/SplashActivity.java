package com.servicelink.app.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.servicelink.app.R;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.AuthRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.SessionManager;

import retrofit2.Call;

/**
 * Branded launch screen that verifies active JWT sessions against GET /api/auth/me
 * before routing to the role-specific dashboard.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable navigateRunnable = this::checkSessionAndNavigate;
    private SessionManager sessionManager;
    private AuthRepository authRepository;
    private Call<AuthResponse> verifyCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        sessionManager = new SessionManager(this);
        authRepository = new AuthRepository(this);

        handler.postDelayed(navigateRunnable, Constants.SPLASH_DELAY_MS);
    }

    private void checkSessionAndNavigate() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (!sessionManager.isLoggedIn()) {
            sessionManager.clearSession();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        verifyCurrentSession();
    }

    private void verifyCurrentSession() {
        if (verifyCall != null) {
            verifyCall.cancel();
        }
        verifyCall = authRepository.verifyCurrentSession(new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(User user, String message) {
                verifyCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                NavigationHelper.openDashboardForRole(SplashActivity.this, user.getRole(), true);
            }

            @Override
            public void onError(String errorMessage, int statusCode) {
                verifyCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (statusCode == 401 || statusCode == 403) {
                    sessionManager.clearSession();
                    NavigationHelper.redirectToLoginWithNotice(SplashActivity.this, errorMessage);
                } else {
                    showOfflineOrServerErrorDialog(errorMessage);
                }
            }
        });
    }

    private void showOfflineOrServerErrorDialog(String errorMessage) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.auth_error_title)
                .setMessage(getString(R.string.offline_session_warning) + "\n\n" + errorMessage)
                .setCancelable(false)
                .setPositiveButton(R.string.action_retry, (dialog, which) -> verifyCurrentSession())
                .setNegativeButton(R.string.action_sign_in_again, (dialog, which) -> {
                    sessionManager.clearSession();
                    NavigationHelper.redirectToLoginWithNotice(this, null);
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(navigateRunnable);
        if (verifyCall != null) {
            verifyCall.cancel();
            verifyCall = null;
        }
        super.onDestroy();
    }
}
