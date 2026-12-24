package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.ChatMessage;
import com.servicelink.app.models.Conversation;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.MessagingApiDtos;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Stage 3 customer-provider conversations, message history, and unread counts.
 */
public class MessagingRepository {

    public interface ConversationCallback {
        void onSuccess(Conversation conversation);

        void onError(String message, int statusCode);
    }

    public interface ConversationsCallback {
        void onSuccess(List<Conversation> conversations);

        void onError(String message, int statusCode);
    }

    public interface MessagesCallback {
        void onSuccess(Conversation conversation, List<ChatMessage> messages);

        void onError(String message, int statusCode);
    }

    public interface SendMessageCallback {
        void onSuccess(ChatMessage message);

        void onError(String message, int statusCode);
    }

    public interface SimpleCallback {
        void onSuccess();

        void onError(String message, int statusCode);
    }

    public interface UnreadCountCallback {
        void onSuccess(int unreadCount);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public MessagingRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<MessagingApiDtos.ConversationResponse> createOrGetConversation(
            String customerId,
            String providerId,
            String bookingId,
            ConversationCallback callback
    ) {
        MessagingApiDtos.CreateConversationRequest request =
                new MessagingApiDtos.CreateConversationRequest(customerId, providerId, bookingId);
        Call<MessagingApiDtos.ConversationResponse> call = apiService.createOrGetConversation(request);
        call.enqueue(new Callback<MessagingApiDtos.ConversationResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MessagingApiDtos.ConversationResponse> call,
                    @NonNull Response<MessagingApiDtos.ConversationResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getConversation() != null) {
                    callback.onSuccess(response.body().getConversation());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_load)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessagingApiDtos.ConversationResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<MessagingApiDtos.ConversationsResponse> getConversations(ConversationsCallback callback) {
        Call<MessagingApiDtos.ConversationsResponse> call = apiService.getConversations();
        call.enqueue(new Callback<MessagingApiDtos.ConversationsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MessagingApiDtos.ConversationsResponse> call,
                    @NonNull Response<MessagingApiDtos.ConversationsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getConversations());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_load)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessagingApiDtos.ConversationsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<MessagingApiDtos.MessagesResponse> getMessages(
            String conversationId,
            Integer limit,
            MessagesCallback callback
    ) {
        Call<MessagingApiDtos.MessagesResponse> call = apiService.getConversationMessages(conversationId, limit);
        call.enqueue(new Callback<MessagingApiDtos.MessagesResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MessagingApiDtos.MessagesResponse> call,
                    @NonNull Response<MessagingApiDtos.MessagesResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getConversation(), response.body().getMessages());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_load)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessagingApiDtos.MessagesResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<MessagingApiDtos.SendMessageResponse> sendMessage(
            String conversationId,
            String messageText,
            SendMessageCallback callback
    ) {
        Call<MessagingApiDtos.SendMessageResponse> call = apiService.sendConversationMessage(
                conversationId,
                new MessagingApiDtos.SendMessageRequest(messageText)
        );
        call.enqueue(new Callback<MessagingApiDtos.SendMessageResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MessagingApiDtos.SendMessageResponse> call,
                    @NonNull Response<MessagingApiDtos.SendMessageResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getMessage() != null) {
                    callback.onSuccess(response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_send)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessagingApiDtos.SendMessageResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> markRead(
            String conversationId,
            SimpleCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.markConversationRead(conversationId);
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
                    if (callback != null) callback.onSuccess();
                } else if (callback != null) {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_load)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.BasicApiResponse> call, @NonNull Throwable t) {
                if (!call.isCanceled() && callback != null) {
                    callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
                }
            }
        });
        return call;
    }

    public Call<MessagingApiDtos.UnreadCountResponse> getUnreadCount(UnreadCountCallback callback) {
        Call<MessagingApiDtos.UnreadCountResponse> call = apiService.getUnreadMessageCount();
        call.enqueue(new Callback<MessagingApiDtos.UnreadCountResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MessagingApiDtos.UnreadCountResponse> call,
                    @NonNull Response<MessagingApiDtos.UnreadCountResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getUnreadCount());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.messaging_error_load)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessagingApiDtos.UnreadCountResponse> call, @NonNull Throwable t) {
                if (!call.isCanceled()) {
                    callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
                }
            }
        });
        return call;
    }
}
