package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Administrator service category CRUD operations.
 */
public class CategoryRepository {

    public interface CategoriesCallback {
        void onSuccess(List<Category> categories);

        void onError(String message, int statusCode);
    }

    public interface CategoryMutationCallback {
        void onSuccess(Category category, String message);

        void onError(String message, int statusCode);
    }

    public interface DeleteCategoryCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public CategoryRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<CustomerApiResponses.CategoriesResponse> getAdminCategories(CategoriesCallback callback) {
        Call<CustomerApiResponses.CategoriesResponse> call = apiService.getAdminCategories();
        call.enqueue(new Callback<CustomerApiResponses.CategoriesResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.CategoriesResponse> call,
                    @NonNull Response<CustomerApiResponses.CategoriesResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getCategories());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_categories)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.CategoriesResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.CategoryMutationResponse> createCategory(
            AdminApiRequests.CategoryUpsertRequest request,
            CategoryMutationCallback callback
    ) {
        Call<AdminApiResponses.CategoryMutationResponse> call = apiService.createAdminCategory(request);
        enqueueMutationCall(
                call,
                appContext.getString(R.string.error_create_category),
                appContext.getString(R.string.category_created_success),
                callback
        );
        return call;
    }

    public Call<AdminApiResponses.CategoryMutationResponse> updateCategory(
            String categoryId,
            AdminApiRequests.CategoryUpsertRequest request,
            CategoryMutationCallback callback
    ) {
        Call<AdminApiResponses.CategoryMutationResponse> call = apiService.updateAdminCategory(categoryId, request);
        enqueueMutationCall(
                call,
                appContext.getString(R.string.error_update_category),
                appContext.getString(R.string.category_updated_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> deleteCategory(
            String categoryId,
            DeleteCategoryCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.deleteAdminCategory(categoryId);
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
                            : appContext.getString(R.string.category_deleted_success);
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_delete_category)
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

    private void enqueueMutationCall(
            Call<AdminApiResponses.CategoryMutationResponse> call,
            String fallbackError,
            String defaultSuccessMessage,
            CategoryMutationCallback callback
    ) {
        call.enqueue(new Callback<AdminApiResponses.CategoryMutationResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.CategoryMutationResponse> call,
                    @NonNull Response<AdminApiResponses.CategoryMutationResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : defaultSuccessMessage;
                    callback.onSuccess(response.body().getCategory(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, fallbackError),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.CategoryMutationResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
    }
}
