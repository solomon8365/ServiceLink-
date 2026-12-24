package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Report;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Administrator system reports from GET /api/admin/reports.
 */
public class ReportRepository {

    public interface ReportCallback {
        void onSuccess(Report report);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public ReportRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<AdminApiResponses.ReportResponse> getReports(
            String startDate,
            String endDate,
            ReportCallback callback
    ) {
        String safeStart = (startDate != null && !startDate.trim().isEmpty()) ? startDate.trim() : null;
        String safeEnd = (endDate != null && !endDate.trim().isEmpty()) ? endDate.trim() : null;

        Call<AdminApiResponses.ReportResponse> call = apiService.getAdminReports(safeStart, safeEnd);
        call.enqueue(new Callback<AdminApiResponses.ReportResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ReportResponse> call,
                    @NonNull Response<AdminApiResponses.ReportResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getReport() != null) {
                    callback.onSuccess(response.body().getReport());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_reports)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ReportResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
