package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.LoginRequest;
import com.servicelink.app.models.RegisterRequest;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NotificationHelper;
import com.servicelink.app.utils.SessionManager;
import com.servicelink.app.utils.ValidationUtils;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Coordinates authentication API calls, error parsing, and encrypted session persistence.
 */
public class AuthRepository {

    public interface AuthCallback {
        void onSuccess(User user, String message);

        void onError(String errorMessage, int statusCode);
    }

    public interface SimpleCallback {
        void onComplete(boolean success, String message);
    }

    private final Context appContext;
    private final ApiService apiService;
    private final SessionManager sessionManager;

    public AuthRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
        this.sessionManager = new SessionManager(appContext);
    }

    public Call<AuthResponse> login(String username, String password, boolean rememberMe, AuthCallback callback) {
        String normalizedUsername = ValidationUtils.normalizeUsername(username);
        LoginRequest request = new LoginRequest(normalizedUsername, password);
        Call<AuthResponse> call = apiService.login(request);
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful()) {
                    AuthResponse body = response.body();
                    if (body == null) {
                        callback.onError(appContext.getString(R.string.error_invalid_server_response), response.code());
                        return;
                    }
                    String token = body.getToken();
                    User user = body.getUser();
                    if (token == null || token.trim().isEmpty() || user == null) {
                        callback.onError(appContext.getString(R.string.error_invalid_server_response), response.code());
                        return;
                    }
                    String normalizedRole = Constants.normalizeRole(user.getRole());
                    if (!isSupportedRole(normalizedRole)) {
                        callback.onError(appContext.getString(R.string.error_unsupported_role), 403);
                        return;
                    }
                    if (SessionManager.isJwtExpired(token)) {
                        callback.onError(appContext.getString(R.string.error_session_expired), 401);
                        return;
                    }
                    if (!sessionManager.saveAuthSession(token, user)) {
                        callback.onError(appContext.getString(R.string.error_session_storage), 500);
                        return;
                    }
                    sessionManager.setRememberedUsername(rememberMe, normalizedUsername);
                    NotificationHelper.syncFcmTokenWithBackend(appContext);
                    String successMsg = body.getMessage() != null && !body.getMessage().isEmpty()
                            ? body.getMessage()
                            : appContext.getString(R.string.login_success_default);
                    callback.onSuccess(sessionManager.getCurrentUser(), successMsg);
                } else {
                    String errMsg = parseErrorMessage(response, appContext.getString(R.string.error_login_failed));
                    callback.onError(errMsg, response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(mapNetworkFailure(t), -1);
            }
        });
        return call;
    }

    public Call<AuthResponse> register(
            String fullName,
            String username,
            String email,
            String phone,
            String password,
            String confirmPassword,
            String role,
            AuthCallback callback
    ) {
        String normalizedRequestedRole = Constants.normalizeRole(role);
        if (!Constants.ROLE_CUSTOMER.equals(normalizedRequestedRole)
                && !Constants.ROLE_PROVIDER.equals(normalizedRequestedRole)) {
            callback.onError(appContext.getString(R.string.error_unsupported_role), 400);
            return null;
        }

        RegisterRequest request = new RegisterRequest(
                fullName.trim(),
                ValidationUtils.normalizeUsername(username),
                email.trim(),
                phone.trim(),
                password,
                confirmPassword,
                normalizedRequestedRole
        );

        Call<AuthResponse> call = apiService.register(request);
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful()) {
                    AuthResponse body = response.body();
                    if (body == null) {
                        callback.onError(appContext.getString(R.string.error_invalid_server_response), response.code());
                        return;
                    }
                    String token = body.getToken();
                    User user = body.getUser();
                    if (user == null) {
                        callback.onError(appContext.getString(R.string.error_invalid_server_response), response.code());
                        return;
                    }
                    if (token != null && !token.trim().isEmpty()
                            && isSupportedRole(Constants.normalizeRole(user.getRole()))
                            && !SessionManager.isJwtExpired(token)) {
                        sessionManager.saveAuthSession(token, user);
                        NotificationHelper.syncFcmTokenWithBackend(appContext);
                    }
                    String successMsg = body.getMessage() != null && !body.getMessage().isEmpty()
                            ? body.getMessage()
                            : appContext.getString(R.string.register_success_default);
                    callback.onSuccess(user, successMsg);
                } else {
                    String errMsg = parseErrorMessage(response, appContext.getString(R.string.error_register_failed));
                    callback.onError(errMsg, response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(mapNetworkFailure(t), -1);
            }
        });
        return call;
    }

    public Call<AuthResponse> verifyCurrentSession(AuthCallback callback) {
        if (!sessionManager.isLoggedIn()) {
            sessionManager.clearSession();
            callback.onError(appContext.getString(R.string.error_session_expired), 401);
            return null;
        }

        Call<AuthResponse> call = apiService.getCurrentUser();
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getUser() != null) {
                    User serverUser = response.body().getUser();
                    String normalizedRole = Constants.normalizeRole(serverUser.getRole());
                    if (!isSupportedRole(normalizedRole)) {
                        sessionManager.clearSession();
                        callback.onError(appContext.getString(R.string.error_unsupported_role), 403);
                        return;
                    }
                    sessionManager.updateUserProfile(serverUser);
                    NotificationHelper.syncFcmTokenWithBackend(appContext);
                    callback.onSuccess(sessionManager.getCurrentUser(), "Session verified");
                } else if (response.code() == 401 || response.code() == 403) {
                    sessionManager.clearSession();
                    callback.onError(parseErrorMessage(response, appContext.getString(R.string.error_session_expired)), response.code());
                } else {
                    callback.onError(parseErrorMessage(response, appContext.getString(R.string.error_server_unavailable)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(mapNetworkFailure(t), -1);
            }
        });
        return call;
    }

    public void logout(SimpleCallback callback) {
        NotificationHelper.unregisterFcmToken(appContext, () ->
                apiService.logout().enqueue(new Callback<AuthResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                        sessionManager.clearSession();
                        if (callback != null) {
                            callback.onComplete(true, appContext.getString(R.string.logout_success));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                        sessionManager.clearSession();
                        if (callback != null) {
                            callback.onComplete(true, appContext.getString(R.string.logout_success));
                        }
                    }
                })
        );
    }

    private boolean isSupportedRole(String role) {
        return Constants.ROLE_CUSTOMER.equals(role)
                || Constants.ROLE_PROVIDER.equals(role)
                || Constants.ROLE_ADMIN.equals(role);
    }

    private String parseErrorMessage(Response<?> response, String fallback) {
        return ApiErrorParser.parseErrorMessage(appContext, response, fallback, true);
    }

    private String mapNetworkFailure(Throwable t) {
        return ApiErrorParser.mapNetworkFailure(appContext, t);
    }
}
