package com.servicelink.app.repositories;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderAnalyticsResponse;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.ProviderProfileUpdateRequest;
import com.servicelink.app.models.Review;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.VerificationApiDtos;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.SessionManager;
import com.servicelink.app.utils.ValidationUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Service Provider dashboard, profile management, backend-mediated image uploads,
 * and read-only provider reviews.
 */
public class ProviderRepository {

    public interface DashboardCallback {
        void onSuccess(ProviderApiResponses.DashboardResponse dashboard);

        void onError(String message, int statusCode);
    }

    public interface ProfileCallback {
        void onSuccess(Provider provider, String message);

        void onError(String message, int statusCode);
    }

    public interface ImageUploadCallback {
        void onSuccess(String imageUrl, String publicId);

        void onError(String message, int statusCode);
    }

    public interface VerificationStatusCallback {
        void onSuccess(VerificationApiDtos.VerificationDetails details);

        void onError(String message, int statusCode);
    }

    public interface VerificationMutationCallback {
        void onSuccess(String message);

        void onError(String message, int statusCode);
    }

    public interface DocumentAccessCallback {
        void onSuccess(String accessUrl);

        void onError(String message, int statusCode);
    }

    public interface AnalyticsCallback {
        void onSuccess(ProviderAnalyticsResponse.AnalyticsData analytics);

        void onError(String message, int statusCode);
    }

    public interface ReviewsCallback {
        void onSuccess(List<Review> reviews, double averageRating, int totalReviews);

        void onError(String message, int statusCode);
    }

    public interface AdminProvidersCallback {
        void onSuccess(List<Provider> providers, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface AdminProviderDetailCallback {
        void onSuccess(
                Provider provider,
                List<Service> services,
                List<AdminApiResponses.VerificationDecisionItem> history,
                String message
        );

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;
    private final SessionManager sessionManager;

    public ProviderRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
        this.sessionManager = new SessionManager(appContext);
    }

    public Call<ProviderApiResponses.DashboardResponse> getDashboard(DashboardCallback callback) {
        Call<ProviderApiResponses.DashboardResponse> call = apiService.getProviderDashboard();
        call.enqueue(new Callback<ProviderApiResponses.DashboardResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.DashboardResponse> call,
                    @NonNull Response<ProviderApiResponses.DashboardResponse> response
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
                                    appContext.getString(R.string.error_load_provider_dashboard)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.DashboardResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderApiResponses.ProfileResponse> getMyProfile(ProfileCallback callback) {
        Call<ProviderApiResponses.ProfileResponse> call = apiService.getMyProviderProfile();
        call.enqueue(new Callback<ProviderApiResponses.ProfileResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.ProfileResponse> call,
                    @NonNull Response<ProviderApiResponses.ProfileResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getProvider() != null) {
                    if (response.body().getUser() != null) {
                        sessionManager.updateUserProfile(response.body().getUser());
                    }
                    callback.onSuccess(response.body().getProvider(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_provider_profile)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.ProfileResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public interface LocationUpdateCallback {
        void onSuccess(com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse response);

        void onError(String message, int statusCode);
    }

    public Call<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse> updateLocation(
            double latitude,
            double longitude,
            String location,
            LocationUpdateCallback callback
    ) {
        Call<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse> call =
                apiService.updateProviderLocation(
                        new com.servicelink.app.models.LocationApiDtos.UpdateLocationRequest(latitude, longitude, location)
                );
        call.enqueue(new Callback<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse> call,
                    @NonNull Response<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse> response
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
                                    appContext.getString(R.string.map_error_save)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call<com.servicelink.app.models.LocationApiDtos.UpdateLocationResponse> call,
                    @NonNull Throwable t
            ) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderApiResponses.ProfileResponse> updateMyProfile(
            ProviderProfileUpdateRequest request,
            ProfileCallback callback
    ) {
        Call<ProviderApiResponses.ProfileResponse> call = apiService.updateMyProviderProfile(request);
        call.enqueue(new Callback<ProviderApiResponses.ProfileResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.ProfileResponse> call,
                    @NonNull Response<ProviderApiResponses.ProfileResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getProvider() != null) {
                    if (response.body().getUser() != null) {
                        sessionManager.updateUserProfile(response.body().getUser());
                    }
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.profile_updated_success);
                    callback.onSuccess(response.body().getProvider(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_provider_profile)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.ProfileResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    /**
     * Validates image MIME type and max 5 MB size, then uploads via the Express API
     * (which handles Cloudinary storage on the server without exposing secrets to Android).
     */
    public Call<ProviderApiResponses.ImageUploadResponse> uploadImage(
            Uri imageUri,
            String folder,
            ImageUploadCallback callback
    ) {
        if (imageUri == null) {
            callback.onError(appContext.getString(R.string.error_image_read), -1);
            return null;
        }

        ContentResolver resolver = appContext.getContentResolver();
        String mimeType = resolver.getType(imageUri);
        if (!ValidationUtils.isAllowedImageMimeType(mimeType)) {
            callback.onError(appContext.getString(R.string.error_image_invalid_type), -1);
            return null;
        }

        long reportedSize = queryContentSize(resolver, imageUri);
        if (reportedSize > Constants.MAX_IMAGE_UPLOAD_BYTES) {
            callback.onError(appContext.getString(R.string.error_image_too_large), -1);
            return null;
        }

        byte[] bytes;
        try {
            bytes = readLimitedBytes(resolver, imageUri, Constants.MAX_IMAGE_UPLOAD_BYTES);
        } catch (IllegalStateException tooLarge) {
            callback.onError(appContext.getString(R.string.error_image_too_large), -1);
            return null;
        } catch (IOException e) {
            callback.onError(appContext.getString(R.string.error_image_read), -1);
            return null;
        }

        String fileName = queryDisplayName(resolver, imageUri);
        MediaType mediaType = MediaType.parse(mimeType);
        RequestBody fileBody = RequestBody.create(bytes, mediaType);
        MultipartBody.Part imagePart = MultipartBody.Part.createFormData("image", fileName, fileBody);
        String safeFolder = (folder != null && !folder.trim().isEmpty()) ? folder.trim() : Constants.UPLOAD_FOLDER_SERVICES;
        RequestBody folderBody = RequestBody.create(safeFolder, MediaType.parse("text/plain"));

        Call<ProviderApiResponses.ImageUploadResponse> call = apiService.uploadImage(imagePart, folderBody);
        call.enqueue(new Callback<ProviderApiResponses.ImageUploadResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderApiResponses.ImageUploadResponse> call,
                    @NonNull Response<ProviderApiResponses.ImageUploadResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && !response.body().getImageUrl().isEmpty()) {
                    callback.onSuccess(response.body().getImageUrl(), response.body().getPublicId());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_upload_image)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderApiResponses.ImageUploadResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<CustomerApiResponses.ReviewsResponse> getProviderReviews(
            Integer page,
            Integer limit,
            ReviewsCallback callback
    ) {
        Call<CustomerApiResponses.ReviewsResponse> call = apiService.getProviderReviews(page, limit);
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
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_reviews)
                            ),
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

    public Call<AdminApiResponses.ProvidersListResponse> getAdminProviders(
            String search,
            String verificationStatus,
            Integer page,
            Integer limit,
            AdminProvidersCallback callback
    ) {
        String safeSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String safeStatus = (verificationStatus != null && !verificationStatus.trim().isEmpty())
                ? verificationStatus.trim() : null;
        Call<AdminApiResponses.ProvidersListResponse> call = apiService.getAdminProviders(
                safeSearch,
                safeStatus,
                page,
                limit
        );
        call.enqueue(new Callback<AdminApiResponses.ProvidersListResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ProvidersListResponse> call,
                    @NonNull Response<AdminApiResponses.ProvidersListResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getProviders(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_admin_providers)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ProvidersListResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.AdminProviderDetailResponse> getAdminProviderDetails(
            String providerId,
            AdminProviderDetailCallback callback
    ) {
        Call<AdminApiResponses.AdminProviderDetailResponse> call = apiService.getAdminProviderDetails(providerId);
        call.enqueue(new Callback<AdminApiResponses.AdminProviderDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.AdminProviderDetailResponse> call,
                    @NonNull Response<AdminApiResponses.AdminProviderDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getProvider() != null) {
                    AdminApiResponses.AdminProviderDetailResponse body = response.body();
                    callback.onSuccess(
                            body.getProvider(),
                            body.getServices(),
                            body.getVerificationHistory(),
                            body.getMessage()
                    );
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_provider_profile)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.AdminProviderDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.AdminProviderDetailResponse> verifyProvider(
            String providerId,
            String decision,
            String reason,
            String note,
            AdminProviderDetailCallback callback
    ) {
        Call<AdminApiResponses.AdminProviderDetailResponse> call = apiService.verifyAdminProvider(
                providerId,
                new AdminApiRequests.ProviderVerifyRequest(
                        decision,
                        reason != null ? reason.trim() : "",
                        note != null ? note.trim() : ""
                )
        );
        call.enqueue(new Callback<AdminApiResponses.AdminProviderDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.AdminProviderDetailResponse> call,
                    @NonNull Response<AdminApiResponses.AdminProviderDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getProvider() != null) {
                    AdminApiResponses.AdminProviderDetailResponse body = response.body();
                    String msg = !body.getMessage().isEmpty()
                            ? body.getMessage()
                            : appContext.getString(R.string.provider_verified_success);
                    callback.onSuccess(body.getProvider(), body.getServices(), body.getVerificationHistory(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_verify_provider)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.AdminProviderDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    private long queryContentSize(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    return cursor.getLong(idx);
                }
            }
        } catch (Exception ignored) {
        }
        return -1L;
    }

    private String queryDisplayName(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.trim().isEmpty()) {
                        return name.trim();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "upload_image.jpg";
    }

    private byte[] readLimitedBytes(ContentResolver resolver, Uri uri, long maxBytes) throws IOException {
        try (InputStream inputStream = resolver.openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Unable to open input stream");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            long total = 0L;
            int read;
            while ((read = inputStream.read(chunk)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new IllegalStateException("File exceeds maximum upload limit");
                }
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        }
    }

    public Call<VerificationApiDtos.VerificationStatusResponse> getProviderVerification(
            VerificationStatusCallback callback
    ) {
        Call<VerificationApiDtos.VerificationStatusResponse> call = apiService.getProviderVerification();
        call.enqueue(new Callback<VerificationApiDtos.VerificationStatusResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<VerificationApiDtos.VerificationStatusResponse> call,
                    @NonNull Response<VerificationApiDtos.VerificationStatusResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getVerification() != null) {
                    callback.onSuccess(response.body().getVerification());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_verification)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<VerificationApiDtos.VerificationStatusResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<VerificationApiDtos.DocumentUploadResponse> uploadAndAttachVerificationDocument(
            Uri documentUri,
            String documentType,
            String title,
            VerificationMutationCallback callback
    ) {
        if (documentUri == null) {
            callback.onError(appContext.getString(R.string.error_select_document), 400);
            return null;
        }
        ContentResolver resolver = appContext.getContentResolver();
        String mimeType = resolver.getType(documentUri);
        if (mimeType == null || mimeType.trim().isEmpty()) {
            mimeType = "image/jpeg";
        }
        String normalizedMime = mimeType.toLowerCase(java.util.Locale.US);
        boolean allowed = normalizedMime.equals("image/jpeg")
                || normalizedMime.equals("image/jpg")
                || normalizedMime.equals("image/png")
                || normalizedMime.equals("image/webp")
                || normalizedMime.equals("application/pdf");
        if (!allowed) {
            callback.onError(appContext.getString(R.string.error_invalid_document_type), 400);
            return null;
        }

        long size = queryContentSize(resolver, documentUri);
        if (size > Constants.MAX_IMAGE_UPLOAD_BYTES) {
            callback.onError(appContext.getString(R.string.error_document_too_large), 413);
            return null;
        }

        byte[] bytes;
        try {
            bytes = readLimitedBytes(resolver, documentUri, Constants.MAX_IMAGE_UPLOAD_BYTES);
        } catch (IllegalStateException tooLarge) {
            callback.onError(appContext.getString(R.string.error_document_too_large), 413);
            return null;
        } catch (IOException ioEx) {
            callback.onError(appContext.getString(R.string.error_read_document), -1);
            return null;
        }

        String fileName = queryDisplayName(resolver, documentUri);
        RequestBody body = RequestBody.create(bytes, MediaType.parse(normalizedMime));
        MultipartBody.Part part = MultipartBody.Part.createFormData("document", fileName, body);

        Call<VerificationApiDtos.DocumentUploadResponse> uploadCall = apiService.uploadVerificationDocument(part);
        uploadCall.enqueue(new Callback<VerificationApiDtos.DocumentUploadResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<VerificationApiDtos.DocumentUploadResponse> call,
                    @NonNull Response<VerificationApiDtos.DocumentUploadResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    VerificationApiDtos.DocumentUploadResponse uploaded = response.body();
                    VerificationApiDtos.AttachVerificationDocumentRequest req =
                            new VerificationApiDtos.AttachVerificationDocumentRequest(
                                    documentType,
                                    title,
                                    uploaded.getFileUrl(),
                                    uploaded.getPublicId(),
                                    uploaded.getResourceType(),
                                    uploaded.getMimeType()
                            );
                    apiService.attachVerificationDocument(req).enqueue(new Callback<VerificationApiDtos.AttachVerificationDocumentResponse>() {
                        @Override
                        public void onResponse(
                                @NonNull Call<VerificationApiDtos.AttachVerificationDocumentResponse> attachCall,
                                @NonNull Response<VerificationApiDtos.AttachVerificationDocumentResponse> attachResp
                        ) {
                            if (attachResp.isSuccessful() && attachResp.body() != null) {
                                callback.onSuccess(attachResp.body().getMessage());
                            } else {
                                callback.onError(
                                        ApiErrorParser.parseErrorMessage(appContext, attachResp, appContext.getString(R.string.error_upload_document)),
                                        attachResp.code()
                                );
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<VerificationApiDtos.AttachVerificationDocumentResponse> attachCall, @NonNull Throwable t) {
                            callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
                        }
                    });
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_upload_document)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<VerificationApiDtos.DocumentUploadResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return uploadCall;
    }

    public Call<CustomerApiResponses.BasicApiResponse> deleteVerificationDocument(
            String docId,
            VerificationMutationCallback callback
    ) {
        Call<CustomerApiResponses.BasicApiResponse> call = apiService.deleteVerificationDocument(docId);
        call.enqueue(new Callback<CustomerApiResponses.BasicApiResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BasicApiResponse> call,
                    @NonNull Response<CustomerApiResponses.BasicApiResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_delete_document)),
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

    public Call<VerificationApiDtos.SubmitVerificationResponse> submitProviderVerification(
            String note,
            VerificationMutationCallback callback
    ) {
        Call<VerificationApiDtos.SubmitVerificationResponse> call = apiService.submitProviderVerification(
                new VerificationApiDtos.SubmitVerificationRequest(note != null ? note.trim() : "")
        );
        call.enqueue(new Callback<VerificationApiDtos.SubmitVerificationResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<VerificationApiDtos.SubmitVerificationResponse> call,
                    @NonNull Response<VerificationApiDtos.SubmitVerificationResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_submit_verification)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<VerificationApiDtos.SubmitVerificationResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<VerificationApiDtos.DocumentAccessResponse> getVerificationDocumentAccess(
            String docId,
            DocumentAccessCallback callback
    ) {
        Call<VerificationApiDtos.DocumentAccessResponse> call = apiService.getVerificationDocumentAccess(docId);
        call.enqueue(new Callback<VerificationApiDtos.DocumentAccessResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<VerificationApiDtos.DocumentAccessResponse> call,
                    @NonNull Response<VerificationApiDtos.DocumentAccessResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && !response.body().getAccessUrl().isEmpty()) {
                    callback.onSuccess(response.body().getAccessUrl());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_open_document)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<VerificationApiDtos.DocumentAccessResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<ProviderAnalyticsResponse> getProviderAnalytics(
            String period,
            String startDate,
            String endDate,
            AnalyticsCallback callback
    ) {
        Call<ProviderAnalyticsResponse> call = apiService.getProviderAnalytics(period, startDate, endDate);
        call.enqueue(new Callback<ProviderAnalyticsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<ProviderAnalyticsResponse> call,
                    @NonNull Response<ProviderAnalyticsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getAnalytics() != null) {
                    callback.onSuccess(response.body().getAnalytics());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_analytics)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<ProviderAnalyticsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
