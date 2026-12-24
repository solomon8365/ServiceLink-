package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Administrator user listing, user details, and account activation/deactivation.
 */
public class UserRepository {

    public interface UsersCallback {
        void onSuccess(List<User> users, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface UserDetailCallback {
        void onSuccess(User user, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public UserRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<AdminApiResponses.UsersResponse> getUsers(
            String search,
            String role,
            String status,
            Integer page,
            Integer limit,
            UsersCallback callback
    ) {
        String safeSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String safeRole = (role != null && !role.trim().isEmpty()) ? role.trim() : null;
        String safeStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;

        Call<AdminApiResponses.UsersResponse> call = apiService.getAdminUsers(
                safeSearch,
                safeRole,
                safeStatus,
                page,
                limit
        );
        call.enqueue(new Callback<AdminApiResponses.UsersResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.UsersResponse> call,
                    @NonNull Response<AdminApiResponses.UsersResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getUsers(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_users)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.UsersResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.UserDetailResponse> getUserDetails(
            String userId,
            UserDetailCallback callback
    ) {
        Call<AdminApiResponses.UserDetailResponse> call = apiService.getAdminUserDetails(userId);
        call.enqueue(new Callback<AdminApiResponses.UserDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.UserDetailResponse> call,
                    @NonNull Response<AdminApiResponses.UserDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getUser() != null) {
                    callback.onSuccess(response.body().getUser(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_user_details)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.UserDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.UserDetailResponse> updateUserStatus(
            String userId,
            boolean active,
            String reason,
            UserDetailCallback callback
    ) {
        Call<AdminApiResponses.UserDetailResponse> call = apiService.updateAdminUserStatus(
                userId,
                new AdminApiRequests.UserStatusRequest(active, reason != null ? reason.trim() : "")
        );
        call.enqueue(new Callback<AdminApiResponses.UserDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.UserDetailResponse> call,
                    @NonNull Response<AdminApiResponses.UserDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.user_status_updated_success);
                    callback.onSuccess(response.body().getUser(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_user_status)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.UserDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
