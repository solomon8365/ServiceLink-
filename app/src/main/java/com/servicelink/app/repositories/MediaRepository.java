package com.servicelink.app.repositories;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.models.UserProfileUpdateRequest;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.SessionManager;
import com.servicelink.app.utils.ValidationUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Centralized repository for Cloudinary-backed image uploads via Express API
 * and authenticated user profile/avatar updates.
 */
public class MediaRepository {

    public interface MediaUploadCallback {
        void onSuccess(String imageUrl, String publicId);

        void onError(String message, int statusCode);
    }

    public interface ProfileUpdateCallback {
        void onSuccess(User user, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;
    private final SessionManager sessionManager;

    public MediaRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
        this.sessionManager = new SessionManager(appContext);
    }

    /**
     * Validates MIME type (JPEG/PNG/WEBP) and max 5 MB size, then uploads via
     * POST /api/v1/media/images. Optional oldPublicId triggers cleanup of the previous asset.
     */
    public Call<MediaUploadResponse> uploadImage(
            Uri imageUri,
            String folder,
            String oldPublicId,
            MediaUploadCallback callback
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

        String safeFolder = (folder != null && !folder.trim().isEmpty())
                ? folder.trim()
                : Constants.UPLOAD_FOLDER_SERVICES;
        RequestBody folderBody = RequestBody.create(safeFolder, MediaType.parse("text/plain"));

        RequestBody oldPublicIdBody = null;
        if (oldPublicId != null && !oldPublicId.trim().isEmpty()) {
            oldPublicIdBody = RequestBody.create(oldPublicId.trim(), MediaType.parse("text/plain"));
        }

        Call<MediaUploadResponse> call = apiService.uploadMediaImage(imagePart, folderBody, oldPublicIdBody);
        call.enqueue(new Callback<MediaUploadResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<MediaUploadResponse> call,
                    @NonNull Response<MediaUploadResponse> response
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
            public void onFailure(@NonNull Call<MediaUploadResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AuthResponse> updateMyProfile(
            String fullName,
            String phone,
            String avatarUrl,
            String avatarPublicId,
            ProfileUpdateCallback callback
    ) {
        UserProfileUpdateRequest request = new UserProfileUpdateRequest(
                fullName,
                phone,
                avatarUrl,
                avatarPublicId
        );
        Call<AuthResponse> call = apiService.updateMyUserProfile(request);
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getUser() != null) {
                    User updatedUser = response.body().getUser();
                    sessionManager.updateUserProfile(updatedUser);
                    String msg = response.body().getMessage() != null && !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.profile_updated_success);
                    callback.onSuccess(updatedUser, msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_customer_profile)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AuthResponse> updateMyAvatar(
            String avatarUrl,
            String avatarPublicId,
            ProfileUpdateCallback callback
    ) {
        UserProfileUpdateRequest request = UserProfileUpdateRequest.forAvatar(avatarUrl, avatarPublicId);
        Call<AuthResponse> call = apiService.updateMyUserAvatar(request);
        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthResponse> call, @NonNull Response<AuthResponse> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getUser() != null) {
                    User updatedUser = response.body().getUser();
                    sessionManager.updateUserProfile(updatedUser);
                    String msg = response.body().getMessage() != null && !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.image_uploaded_success);
                    callback.onSuccess(updatedUser, msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_customer_profile)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthResponse> call, @NonNull Throwable t) {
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
}
