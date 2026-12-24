package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.ModerationApiDtos;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for customer service listing reports, provider appeals, and admin moderation queue.
 */
public class ModerationRepository {

    public interface BasicCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface ProviderModerationCallback {
        void onSuccess(ModerationApiDtos.ProviderModerationResponse response);

        void onError(String message, int statusCode);
    }

    public interface AdminQueueCallback {
        void onSuccess(List<ModerationApiDtos.ModeratedServiceItem> services);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public ModerationRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(this.appContext).getApiService();
    }

    public void reportService(String serviceId, String reason, String details, String evidenceUrl, BasicCallback callback) {
        apiService.reportService(serviceId, new ModerationApiDtos.ReportServiceRequest(reason, details, evidenceUrl))
                .enqueue(new Callback<ModerationApiDtos.ReportResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ModerationApiDtos.ReportResponse> call,
                                           @NonNull Response<ModerationApiDtos.ReportResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getMessage());
                        } else {
                            callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ModerationApiDtos.ReportResponse> call, @NonNull Throwable t) {
                        callback.onError(appContext.getString(R.string.packages_network_error), 0);
                    }
                });
    }

    public void getProviderServiceModeration(String serviceId, ProviderModerationCallback callback) {
        apiService.getProviderServiceModeration(serviceId).enqueue(new Callback<ModerationApiDtos.ProviderModerationResponse>() {
            @Override
            public void onResponse(@NonNull Call<ModerationApiDtos.ProviderModerationResponse> call,
                                   @NonNull Response<ModerationApiDtos.ProviderModerationResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ModerationApiDtos.ProviderModerationResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        });
    }

    public void submitAppeal(String serviceId, String message, BasicCallback callback) {
        apiService.submitServiceAppeal(serviceId, new ModerationApiDtos.SubmitAppealRequest(message))
                .enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                                           @NonNull Response<CustomerApiResponses.BasicApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getMessage());
                        } else {
                            callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<CustomerApiResponses.BasicApiResponse> call, @NonNull Throwable t) {
                        callback.onError(appContext.getString(R.string.packages_network_error), 0);
                    }
                });
    }

    public void getAdminModerationQueue(String moderationStatus, AdminQueueCallback callback) {
        apiService.getAdminModerationQueue(moderationStatus).enqueue(new Callback<ModerationApiDtos.AdminQueueResponse>() {
            @Override
            public void onResponse(@NonNull Call<ModerationApiDtos.AdminQueueResponse> call,
                                   @NonNull Response<ModerationApiDtos.AdminQueueResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getServices());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<ModerationApiDtos.AdminQueueResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        });
    }

    public void decideAdminServiceModeration(String serviceId, String action, String reason, BasicCallback callback) {
        apiService.decideAdminServiceModeration(serviceId, new ModerationApiDtos.AdminServiceDecisionRequest(action, reason))
                .enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                                           @NonNull Response<CustomerApiResponses.BasicApiResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getMessage());
                        } else {
                            callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<CustomerApiResponses.BasicApiResponse> call, @NonNull Throwable t) {
                        callback.onError(appContext.getString(R.string.packages_network_error), 0);
                    }
                });
    }
}
