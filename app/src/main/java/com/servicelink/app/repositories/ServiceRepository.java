package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AssistantChatRequest;
import com.servicelink.app.models.AssistantChatResponse;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.LocationApiDtos;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.models.ServiceUpsertRequest;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for categories, customer service discovery/details, provider profile lookup,
 * and authenticated provider service CRUD operations.
 */
public class ServiceRepository {

    public interface CategoriesCallback {
        void onSuccess(List<Category> categories);

        void onError(String message, int statusCode);
    }

    public interface ServicesCallback {
        void onSuccess(List<Service> services, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface ServiceDetailCallback {
        void onSuccess(CustomerApiResponses.ServiceDetailResponse detail);

        void onError(String message, int statusCode);
    }

    public interface ServiceMutationCallback {
        void onSuccess(Service service, String message);

        void onError(String message, int statusCode);
    }

    public interface DeleteServiceCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface AvailabilityCallback {
        void onSuccess(CustomerApiResponses.AvailabilityResponse availability);

        void onError(String message, int statusCode);
    }

    public interface CalendarAvailabilityCallback {
        void onSuccess(CustomerApiResponses.CalendarAvailabilityResponse calendar);

        void onError(String message, int statusCode);
    }

    public interface ProvidersCallback {
        void onSuccess(List<Provider> providers);

        void onError(String message, int statusCode);
    }

    public interface ProviderDetailCallback {
        void onSuccess(CustomerApiResponses.ProviderDetailResponse detail);

        void onError(String message, int statusCode);
    }

    public interface AssistantChatCallback {
        void onSuccess(AssistantChatResponse response);

        void onError(String message, int statusCode);
    }

    public interface NearbyProvidersCallback {
        void onSuccess(List<Provider> providers);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public ServiceRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<CustomerApiResponses.CategoriesResponse> getCategories(CategoriesCallback callback) {
        Call<CustomerApiResponses.CategoriesResponse> call = apiService.getCategories();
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
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_categories)),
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

    public Call<CustomerApiResponses.ServicesResponse> getServices(
            String search,
            String categoryId,
            String categoryName,
            Double minPrice,
            Double maxPrice,
            String sort,
            Integer page,
            Integer limit,
            Boolean popular,
            ServicesCallback callback
    ) {
        String safeSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String safeCategoryId = (categoryId != null && !categoryId.trim().isEmpty()) ? categoryId.trim() : null;
        String safeCategoryName = (categoryName != null && !categoryName.trim().isEmpty()) ? categoryName.trim() : null;
        String safeSort = (sort != null && !sort.trim().isEmpty()) ? sort.trim() : null;

        Call<CustomerApiResponses.ServicesResponse> call = apiService.getServices(
                safeSearch,
                safeCategoryId,
                safeCategoryName,
                minPrice,
                maxPrice,
                safeSort,
                page,
                limit,
                popular
        );
        call.enqueue(new Callback<CustomerApiResponses.ServicesResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ServicesResponse> call,
                    @NonNull Response<CustomerApiResponses.ServicesResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getServices(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_services)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ServicesResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.ServicesResponse> getProviderServices(
            Integer page,
            Integer limit,
            ServicesCallback callback
    ) {
        Call<CustomerApiResponses.ServicesResponse> call = apiService.getProviderServices(page, limit);
        call.enqueue(new Callback<CustomerApiResponses.ServicesResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ServicesResponse> call,
                    @NonNull Response<CustomerApiResponses.ServicesResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getServices(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_services)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ServicesResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderApiResponses.ServiceResponse> createProviderService(
            ServiceUpsertRequest request,
            ServiceMutationCallback callback
    ) {
        Call<ProviderApiResponses.ServiceResponse> call = apiService.createProviderService(request);
        call.enqueue(new Callback<ProviderApiResponses.ServiceResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.ServiceResponse> call,
                    @NonNull Response<ProviderApiResponses.ServiceResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.service_created_success);
                    callback.onSuccess(response.body().getService(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_create_service)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.ServiceResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderApiResponses.ServiceResponse> updateProviderService(
            String serviceId,
            ServiceUpsertRequest request,
            ServiceMutationCallback callback
    ) {
        Call<ProviderApiResponses.ServiceResponse> call = apiService.updateProviderService(serviceId, request);
        call.enqueue(new Callback<ProviderApiResponses.ServiceResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.ServiceResponse> call,
                    @NonNull Response<ProviderApiResponses.ServiceResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.service_updated_success);
                    callback.onSuccess(response.body().getService(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_update_service)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.ServiceResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.BasicApiResponse> deleteProviderService(
            String serviceId,
            DeleteServiceCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.deleteProviderService(serviceId);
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
                            : appContext.getString(R.string.service_deleted_success);
                    callback.onSuccess(msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_delete_service)),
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

    public Call<CustomerApiResponses.ServiceDetailResponse> getServiceDetails(String serviceId, ServiceDetailCallback callback) {
        Call<CustomerApiResponses.ServiceDetailResponse> call = apiService.getServiceDetails(serviceId);
        call.enqueue(new Callback<CustomerApiResponses.ServiceDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ServiceDetailResponse> call,
                    @NonNull Response<CustomerApiResponses.ServiceDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getService() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_service_details)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ServiceDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.AvailabilityResponse> getServiceAvailability(
            String serviceId,
            String date,
            AvailabilityCallback callback
    ) {
        String safeDate = (date != null && !date.trim().isEmpty()) ? date.trim() : null;
        Call<CustomerApiResponses.AvailabilityResponse> call = apiService.getServiceAvailability(serviceId, safeDate);
        call.enqueue(new Callback<CustomerApiResponses.AvailabilityResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.AvailabilityResponse> call,
                    @NonNull Response<CustomerApiResponses.AvailabilityResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_availability)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.AvailabilityResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.CalendarAvailabilityResponse> getServiceAvailabilityCalendar(
            String serviceId,
            String month,
            CalendarAvailabilityCallback callback
    ) {
        String safeMonth = (month != null && !month.trim().isEmpty()) ? month.trim() : null;
        Call<CustomerApiResponses.CalendarAvailabilityResponse> call =
                apiService.getServiceAvailabilityCalendar(serviceId, safeMonth);
        call.enqueue(new Callback<CustomerApiResponses.CalendarAvailabilityResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.CalendarAvailabilityResponse> call,
                    @NonNull Response<CustomerApiResponses.CalendarAvailabilityResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_availability)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.CalendarAvailabilityResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public interface RecommendationsCallback {
        void onSuccess(List<ServiceRecommendation> recommendations);

        void onError(String message, int statusCode);
    }

    public Call<CustomerApiResponses.RecommendationsResponse> getRecommendations(
            String categoryId,
            String location,
            Double minPrice,
            Double maxPrice,
            Integer limit,
            RecommendationsCallback callback
    ) {
        String safeCategoryId = (categoryId != null && !categoryId.trim().isEmpty()) ? categoryId.trim() : null;
        String safeLocation = (location != null && !location.trim().isEmpty()) ? location.trim() : null;
        Integer safeLimit = (limit != null && limit > 0) ? Math.min(limit, 20) : 10;
        Call<CustomerApiResponses.RecommendationsResponse> call =
                apiService.getRecommendations(safeCategoryId, safeLocation, minPrice, maxPrice, safeLimit);
        call.enqueue(new Callback<CustomerApiResponses.RecommendationsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.RecommendationsResponse> call,
                    @NonNull Response<CustomerApiResponses.RecommendationsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getRecommendations());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_recommendations)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.RecommendationsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.ProvidersResponse> getRecommendedProviders(ProvidersCallback callback) {
        Call<CustomerApiResponses.ProvidersResponse> call = apiService.getRecommendedProviders(true);
        call.enqueue(new Callback<CustomerApiResponses.ProvidersResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ProvidersResponse> call,
                    @NonNull Response<CustomerApiResponses.ProvidersResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getProviders());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_providers)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ProvidersResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.ProviderDetailResponse> getProviderProfile(
            String providerId,
            ProviderDetailCallback callback
    ) {
        Call<CustomerApiResponses.ProviderDetailResponse> call = apiService.getProviderProfile(providerId);
        call.enqueue(new Callback<CustomerApiResponses.ProviderDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.ProviderDetailResponse> call,
                    @NonNull Response<CustomerApiResponses.ProviderDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getProvider() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_provider_profile)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.ProviderDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AssistantChatResponse> chatWithAssistant(
            String message,
            String conversationId,
            boolean resetContext,
            AssistantChatCallback callback
    ) {
        AssistantChatRequest request = new AssistantChatRequest(message, conversationId, resetContext);
        Call<AssistantChatResponse> call = apiService.chatWithAssistant(request);
        call.enqueue(new Callback<AssistantChatResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AssistantChatResponse> call,
                    @NonNull Response<AssistantChatResponse> response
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
                                    appContext.getString(R.string.assistant_error_generic)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AssistantChatResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<LocationApiDtos.NearbyProvidersResponse> getNearbyProviders(
            double latitude,
            double longitude,
            double radiusKm,
            String categoryId,
            String search,
            NearbyProvidersCallback callback
    ) {
        Call<LocationApiDtos.NearbyProvidersResponse> call = apiService.getNearbyProviders(
                latitude, longitude, radiusKm, categoryId, search);
        call.enqueue(new Callback<LocationApiDtos.NearbyProvidersResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<LocationApiDtos.NearbyProvidersResponse> call,
                    @NonNull Response<LocationApiDtos.NearbyProvidersResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getProviders());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.map_error_load)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<LocationApiDtos.NearbyProvidersResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
