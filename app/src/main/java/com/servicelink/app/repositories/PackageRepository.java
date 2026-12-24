package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CreateBookingRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.PackageApiDtos;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for provider, customer, and admin Smart Service Packages & Bundles operations.
 */
public class PackageRepository {

    public interface PackagesCallback {
        void onSuccess(List<ServicePackage> packages);

        void onError(String message, int statusCode);
    }

    public interface PackageDetailCallback {
        void onSuccess(ServicePackage servicePackage, String message);

        void onError(String message, int statusCode);
    }

    public interface BasicCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface AvailabilityCallback {
        void onSuccess(CustomerApiResponses.AvailabilityResponse availability);

        void onError(String message, int statusCode);
    }

    public interface BookingCallback {
        void onSuccess(Booking booking, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public PackageRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(this.appContext).getApiService();
    }

    public void getProviderPackages(PackagesCallback callback) {
        apiService.getProviderPackages().enqueue(new Callback<PackageApiDtos.PackageListResponse>() {
            @Override
            public void onResponse(@NonNull Call<PackageApiDtos.PackageListResponse> call,
                                   @NonNull Response<PackageApiDtos.PackageListResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body().getPackages());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_packages)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<PackageApiDtos.PackageListResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        });
    }

    public void createProviderPackage(PackageApiDtos.PackageUpsertRequest request, PackageDetailCallback callback) {
        apiService.createProviderPackage(request).enqueue(wrapDetailCallback(callback));
    }

    public void updateProviderPackage(String packageId, PackageApiDtos.PackageUpsertRequest request, PackageDetailCallback callback) {
        apiService.updateProviderPackage(packageId, request).enqueue(wrapDetailCallback(callback));
    }

    public void updateProviderPackageStatus(String packageId, boolean isActive, PackageDetailCallback callback) {
        apiService.updateProviderPackageStatus(packageId, new PackageApiDtos.PackageStatusRequest(isActive))
                .enqueue(wrapDetailCallback(callback));
    }

    public void deleteProviderPackage(String packageId, BasicCallback callback) {
        apiService.deleteProviderPackage(packageId).enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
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

    public void getPackages(String search, String location, Double minPrice, Double maxPrice, PackagesCallback callback) {
        apiService.getPackages(search, location, minPrice, maxPrice, 1, 50)
                .enqueue(new Callback<PackageApiDtos.PackageListResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<PackageApiDtos.PackageListResponse> call,
                                           @NonNull Response<PackageApiDtos.PackageListResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getPackages());
                        } else {
                            callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_packages)), response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<PackageApiDtos.PackageListResponse> call, @NonNull Throwable t) {
                        callback.onError(appContext.getString(R.string.packages_network_error), 0);
                    }
                });
    }

    public void getPackageDetails(String packageId, PackageDetailCallback callback) {
        apiService.getPackageDetails(packageId).enqueue(wrapDetailCallback(callback));
    }

    public void getPackageAvailability(String packageId, String date, AvailabilityCallback callback) {
        apiService.getPackageAvailability(packageId, date).enqueue(new Callback<CustomerApiResponses.AvailabilityResponse>() {
            @Override
            public void onResponse(@NonNull Call<CustomerApiResponses.AvailabilityResponse> call,
                                   @NonNull Response<CustomerApiResponses.AvailabilityResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_packages)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.AvailabilityResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        });
    }

    public void createPackageBooking(String packageId, CreateBookingRequest request, BookingCallback callback) {
        apiService.createPackageBooking(packageId, request).enqueue(new Callback<CustomerApiResponses.BookingDetailResponse>() {
            @Override
            public void onResponse(@NonNull Call<CustomerApiResponses.BookingDetailResponse> call,
                                   @NonNull Response<CustomerApiResponses.BookingDetailResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess() && response.body().getBooking() != null) {
                    callback.onSuccess(response.body().getBooking(), response.body().getMessage());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<CustomerApiResponses.BookingDetailResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        });
    }

    public void getAdminPackages(String moderationStatus, String search, PackagesCallback callback) {
        apiService.getAdminPackages(moderationStatus, search, 1, 50)
                .enqueue(new Callback<PackageApiDtos.PackageListResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<PackageApiDtos.PackageListResponse> call,
                                           @NonNull Response<PackageApiDtos.PackageListResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            callback.onSuccess(response.body().getPackages());
                        } else {
                            callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_packages)), response.code());
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<PackageApiDtos.PackageListResponse> call, @NonNull Throwable t) {
                        callback.onError(appContext.getString(R.string.packages_network_error), 0);
                    }
                });
    }

    public void moderateAdminPackage(String packageId, String moderationStatus, String moderationReason, PackageDetailCallback callback) {
        apiService.moderateAdminPackage(packageId, new PackageApiDtos.PackageModerateRequest(moderationStatus, moderationReason))
                .enqueue(wrapDetailCallback(callback));
    }

    private Callback<PackageApiDtos.PackageDetailResponse> wrapDetailCallback(PackageDetailCallback callback) {
        return new Callback<PackageApiDtos.PackageDetailResponse>() {
            @Override
            public void onResponse(@NonNull Call<PackageApiDtos.PackageDetailResponse> call,
                                   @NonNull Response<PackageApiDtos.PackageDetailResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess() && response.body().getServicePackage() != null) {
                    callback.onSuccess(response.body().getServicePackage(), response.body().getMessage());
                } else {
                    callback.onError(ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.packages_action_error)), response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<PackageApiDtos.PackageDetailResponse> call, @NonNull Throwable t) {
                callback.onError(appContext.getString(R.string.packages_network_error), 0);
            }
        };
    }
}
