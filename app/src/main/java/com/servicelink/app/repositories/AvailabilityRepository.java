package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.Availability;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for loading and updating the authenticated Service Provider's availability schedule.
 */
public class AvailabilityRepository {

    public interface AvailabilityCallback {
        void onSuccess(Availability availability, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public AvailabilityRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<ProviderApiResponses.AvailabilityResponse> getAvailability(AvailabilityCallback callback) {
        Call<ProviderApiResponses.AvailabilityResponse> call = apiService.getProviderAvailability();
        call.enqueue(new Callback<ProviderApiResponses.AvailabilityResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.AvailabilityResponse> call,
                    @NonNull Response<ProviderApiResponses.AvailabilityResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getAvailability(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_availability)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.AvailabilityResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderApiResponses.AvailabilityResponse> updateAvailability(
            Availability availability,
            AvailabilityCallback callback
    ) {
        Call<ProviderApiResponses.AvailabilityResponse> call = apiService.updateProviderAvailability(availability);
        call.enqueue(new Callback<ProviderApiResponses.AvailabilityResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.AvailabilityResponse> call,
                    @NonNull Response<ProviderApiResponses.AvailabilityResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.availability_saved_success);
                    callback.onSuccess(response.body().getAvailability(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_save_availability)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.AvailabilityResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
