package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.CreateReviewRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Review;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for reading service/provider reviews and submitting booking reviews.
 */
public class ReviewRepository {

    public interface ReviewsCallback {
        void onSuccess(List<Review> reviews, double averageRating, int totalReviews);

        void onError(String message, int statusCode);
    }

    public interface SubmitReviewCallback {
        void onSuccess(Review review, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public ReviewRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<CustomerApiResponses.ReviewsResponse> getReviews(
            String serviceId,
            String providerId,
            Integer page,
            Integer limit,
            ReviewsCallback callback
    ) {
        String safeServiceId = (serviceId != null && !serviceId.trim().isEmpty()) ? serviceId.trim() : null;
        String safeProviderId = (providerId != null && !providerId.trim().isEmpty()) ? providerId.trim() : null;

        Call<CustomerApiResponses.ReviewsResponse> call = apiService.getReviews(safeServiceId, safeProviderId, page, limit);
        call.enqueue(new Callback<CustomerApiResponses.ReviewsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ReviewsResponse> call,
                    @NonNull Response<CustomerApiResponses.ReviewsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    CustomerApiResponses.ReviewsResponse body = response.body();
                    callback.onSuccess(body.getReviews(), body.getAverageRating(), body.getTotalReviews());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_reviews)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ReviewsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.ReviewResponse> submitReview(
            String bookingId,
            int rating,
            String comment,
            SubmitReviewCallback callback
    ) {
        CreateReviewRequest request = new CreateReviewRequest(bookingId, rating, comment.trim());
        Call<CustomerApiResponses.ReviewResponse> call = apiService.submitReview(request);
        call.enqueue(new Callback<CustomerApiResponses.ReviewResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ReviewResponse> call,
                    @NonNull Response<CustomerApiResponses.ReviewResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.review_submitted_success);
                    callback.onSuccess(response.body().getReview(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_submit_review)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ReviewResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
