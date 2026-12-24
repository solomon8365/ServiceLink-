package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.SessionManager;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Administrator dashboard, profile/password management, and read-only system booking monitoring.
 */
public class AdminRepository {

    public interface DashboardCallback {
        void onSuccess(AdminApiResponses.DashboardResponse dashboard);

        void onError(String message, int statusCode);
    }

    public interface ProfileCallback {
        void onSuccess(User user, String message);

        void onError(String message, int statusCode);
    }

    public interface ActionCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface BookingsCallback {
        void onSuccess(List<Booking> bookings, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface BookingDetailCallback {
        void onSuccess(Booking booking);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;
    private final SessionManager sessionManager;

    public AdminRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
        this.sessionManager = new SessionManager(appContext);
    }

    public Call<AdminApiResponses.DashboardResponse> getDashboard(DashboardCallback callback) {
        Call<AdminApiResponses.DashboardResponse> call = apiService.getAdminDashboard();
        call.enqueue(new Callback<AdminApiResponses.DashboardResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.DashboardResponse> call,
                    @NonNull Response<AdminApiResponses.DashboardResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_admin_dashboard)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.DashboardResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BookingsResponse> getAdminBookings(
            String search,
            String status,
            Integer page,
            Integer limit,
            BookingsCallback callback
    ) {
        String safeSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String safeStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;
        Call<CustomerApiResponses.BookingsResponse> call = apiService.getAdminBookings(safeSearch, safeStatus, page, limit);
        call.enqueue(new Callback<CustomerApiResponses.BookingsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BookingsResponse> call,
                    @NonNull Response<CustomerApiResponses.BookingsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getBookings(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_bookings)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.BookingsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> getAdminBookingDetails(
            String bookingId,
            BookingDetailCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.getAdminBookingDetails(bookingId);
        call.enqueue(new Callback<CustomerApiResponses.BookingDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BookingDetailResponse> call,
                    @NonNull Response<CustomerApiResponses.BookingDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getBooking() != null) {
                    callback.onSuccess(response.body().getBooking());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_booking_details)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.BookingDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.UserDetailResponse> getAdminProfile(ProfileCallback callback) {
        Call<AdminApiResponses.UserDetailResponse> call = apiService.getAdminProfile();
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
                    sessionManager.updateUserProfile(response.body().getUser());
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

    public Call<AdminApiResponses.UserDetailResponse> updateAdminProfile(
            String fullName,
            String phone,
            ProfileCallback callback
    ) {
        Call<AdminApiResponses.UserDetailResponse> call = apiService.updateAdminProfile(
                new AdminApiRequests.AdminProfileUpdateRequest(fullName.trim(), phone.trim())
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
                if (response.isSuccessful() && response.body() != null && response.body().getUser() != null) {
                    sessionManager.updateUserProfile(response.body().getUser());
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.admin_profile_updated_success);
                    callback.onSuccess(response.body().getUser(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_admin_profile)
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

    public Call<CustomerApiResponses.BasicApiResponse> changeAdminPassword(
            String currentPassword,
            String newPassword,
            String confirmPassword,
            ActionCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.changeAdminPassword(
                new AdminApiRequests.ChangePasswordRequest(currentPassword, newPassword, confirmPassword)
        );
        call.enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                    @NonNull Response<CustomerApiResponses.BasicApiResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful()) {
                    String msg = (response.body() != null && !response.body().getMessage().isEmpty())
                            ? response.body().getMessage()
                            : appContext.getString(R.string.password_changed_success);
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_change_password)
                            ),
                            response.code()
                    );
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
        return call;
    }
}
