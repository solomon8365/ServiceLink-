package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.SettingsApiDtos;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for persisting user settings, password/email updates, session sign-out, and deletion requests.
 */
public class SettingsRepository {

    public interface SettingsCallback {
        void onSuccess(SettingsApiDtos.UserSettings settings, String message);

        void onError(String message, int statusCode);
    }

    public interface ActionCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface UserUpdateCallback {
        void onSuccess(AuthResponse response);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;
    private final SessionManager sessionManager;

    public SettingsRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
        this.sessionManager = new SessionManager(appContext);
    }

    public Call<SettingsApiDtos.UserSettingsResponse> getSettings(SettingsCallback callback) {
        Call<SettingsApiDtos.UserSettingsResponse> call = apiService.getUserSettings();
        call.enqueue(new Callback<SettingsApiDtos.UserSettingsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<SettingsApiDtos.UserSettingsResponse> call,
                    @NonNull Response<SettingsApiDtos.UserSettingsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getSettings() != null) {
                    callback.onSuccess(response.body().getSettings(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_settings)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<SettingsApiDtos.UserSettingsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<SettingsApiDtos.UserSettingsResponse> updateSettings(
            SettingsApiDtos.UpdateSettingsRequest request,
            SettingsCallback callback
    ) {
        Call<SettingsApiDtos.UserSettingsResponse> call = apiService.updateUserSettings(request);
        call.enqueue(new Callback<SettingsApiDtos.UserSettingsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<SettingsApiDtos.UserSettingsResponse> call,
                    @NonNull Response<SettingsApiDtos.UserSettingsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getSettings() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.settings_saved);
                    callback.onSuccess(response.body().getSettings(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_save_settings)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<SettingsApiDtos.UserSettingsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> changePassword(
            String currentPassword,
            String newPassword,
            String confirmPassword,
            ActionCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.changeUserPassword(
                new AdminApiRequests.ChangePasswordRequest(currentPassword, newPassword, confirmPassword)
        );
        enqueueBasic(call, appContext.getString(R.string.error_change_password), callback);
        return call;
    }

    public Call<AuthResponse> changeEmail(
            String currentPassword,
            String newEmail,
            UserUpdateCallback callback
    ) {
        Call<AuthResponse> call = apiService.changeUserEmail(
                new SettingsApiDtos.ChangeEmailRequest(currentPassword, newEmail)
        );
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    if (response.body().getUser() != null) {
                        sessionManager.updateUserProfile(response.body().getUser());
                    }
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_change_email)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> logoutAllDevices(ActionCallback callback) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.logoutAllDevices();
        enqueueBasic(call, appContext.getString(R.string.error_logout_all), callback);
        return call;
    }

    public Call<SettingsApiDtos.DeletionRequestResponse> requestAccountDeletion(
            String currentPassword,
            String reason,
            ActionCallback callback
    ) {
        Call<SettingsApiDtos.DeletionRequestResponse> call = apiService.requestAccountDeletion(
                new SettingsApiDtos.DeletionRequestPayload(currentPassword, reason)
        );
        call.enqueue(new Callback<SettingsApiDtos.DeletionRequestResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<SettingsApiDtos.DeletionRequestResponse> call,
                    @NonNull Response<SettingsApiDtos.DeletionRequestResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_deletion_request)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<SettingsApiDtos.DeletionRequestResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    private void enqueueBasic(
            Call<CustomerApiResponses.BasicApiResponse> call,
            String fallbackError,
            ActionCallback callback
    ) {
        call.enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                    @NonNull Response<CustomerApiResponses.BasicApiResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getMessage());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, fallbackError), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.BasicApiResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
    }
}
