package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Notification;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for loading user notifications and updating read state via REST API.
 */
public class NotificationRepository {

    public interface NotificationsCallback {
        void onSuccess(List<Notification> notifications, int unreadCount);

        void onError(String message, int statusCode);
    }

    public interface UnreadCountCallback {
        void onSuccess(int unreadCount);

        void onError(String message, int statusCode);
    }

    public interface ActionCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public NotificationRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<CustomerApiResponses.NotificationsResponse> getNotifications(NotificationsCallback callback) {
        Call<CustomerApiResponses.NotificationsResponse> call = apiService.getNotifications();
        call.enqueue(new Callback<CustomerApiResponses.NotificationsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.NotificationsResponse> call,
                    @NonNull Response<CustomerApiResponses.NotificationsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getNotifications(), response.body().getUnreadCount());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_notifications)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.NotificationsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.UnreadCountResponse> getUnreadCount(UnreadCountCallback callback) {
        Call<CustomerApiResponses.UnreadCountResponse> call = apiService.getUnreadNotificationCount();
        call.enqueue(new Callback<CustomerApiResponses.UnreadCountResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.UnreadCountResponse> call,
                    @NonNull Response<CustomerApiResponses.UnreadCountResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getUnreadCount());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_notifications)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.UnreadCountResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> markAsRead(String notificationId, ActionCallback callback) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.markNotificationRead(notificationId);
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
                    String msg = response.body() != null ? response.body().getMessage() : "";
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_mark_notification_read)),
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

    public Call<CustomerApiResponses.BasicApiResponse> markAllRead(ActionCallback callback) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.markAllNotificationsRead();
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
                    String msg = response.body() != null && !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.notifications_marked_read);
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_mark_notification_read)),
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

    public Call<CustomerApiResponses.BasicApiResponse> deleteNotification(String notificationId, ActionCallback callback) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.deleteNotification(notificationId);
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
                    String msg = response.body() != null && !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.notification_deleted_success);
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_delete_notification)),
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
