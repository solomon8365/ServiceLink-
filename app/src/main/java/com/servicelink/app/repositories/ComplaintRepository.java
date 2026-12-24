package com.servicelink.app.repositories;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Complaint;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.Constants;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for Administrator complaint listing, detail inspection, and status/notes updates.
 */
public class ComplaintRepository {

    public interface ComplaintsCallback {
        void onSuccess(List<Complaint> complaints, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface ComplaintDetailCallback {
        void onSuccess(Complaint complaint, String message);

        void onError(String message, int statusCode);
    }

    public interface EvidenceUploadCallback {
        void onSuccess(DisputeApiDtos.EvidencePayload payload);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public ComplaintRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<AdminApiResponses.ComplaintsResponse> getComplaints(
            String status,
            String search,
            Integer page,
            Integer limit,
            ComplaintsCallback callback
    ) {
        String safeStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;
        String safeSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;

        Call<AdminApiResponses.ComplaintsResponse> call = apiService.getAdminComplaints(
                safeStatus,
                safeSearch,
                page,
                limit
        );
        call.enqueue(new Callback<AdminApiResponses.ComplaintsResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ComplaintsResponse> call,
                    @NonNull Response<AdminApiResponses.ComplaintsResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getComplaints(), response.body().getPagination());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_complaints)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ComplaintsResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.ComplaintDetailResponse> getComplaintDetails(
            String complaintId,
            ComplaintDetailCallback callback
    ) {
        Call<AdminApiResponses.ComplaintDetailResponse> call = apiService.getAdminComplaintDetails(complaintId);
        call.enqueue(new Callback<AdminApiResponses.ComplaintDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ComplaintDetailResponse> call,
                    @NonNull Response<AdminApiResponses.ComplaintDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().getComplaint() != null) {
                    callback.onSuccess(response.body().getComplaint(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_load_complaint_details)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ComplaintDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.ComplaintDetailResponse> updateComplaint(
            String complaintId,
            String status,
            String adminNotes,
            String resolutionSummary,
            ComplaintDetailCallback callback
    ) {
        Call<AdminApiResponses.ComplaintDetailResponse> call = apiService.updateAdminComplaint(
                complaintId,
                new AdminApiRequests.ComplaintUpdateRequest(
                        status,
                        adminNotes != null ? adminNotes.trim() : "",
                        resolutionSummary != null ? resolutionSummary.trim() : ""
                )
        );
        call.enqueue(new Callback<AdminApiResponses.ComplaintDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ComplaintDetailResponse> call,
                    @NonNull Response<AdminApiResponses.ComplaintDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.complaint_updated_success);
                    callback.onSuccess(response.body().getComplaint(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(
                                    appContext,
                                    response,
                                    appContext.getString(R.string.error_update_complaint)
                            ),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ComplaintDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<DisputeApiDtos.EvidenceUploadResponse> uploadEvidenceImage(
            Uri imageUri,
            String caption,
            EvidenceUploadCallback callback
    ) {
        if (imageUri == null) {
            callback.onError(appContext.getString(R.string.error_select_document), 400);
            return null;
        }
        ContentResolver resolver = appContext.getContentResolver();
        String mimeType = resolver.getType(imageUri);
        if (mimeType == null || mimeType.trim().isEmpty()) {
            mimeType = "image/jpeg";
        }
        String normalized = mimeType.toLowerCase(Locale.US);
        if (!normalized.equals("image/jpeg") && !normalized.equals("image/jpg")
                && !normalized.equals("image/png") && !normalized.equals("image/webp")) {
            callback.onError("Only JPEG, PNG, or WEBP images are supported.", 400);
            return null;
        }

        byte[] bytes;
        try (InputStream is = resolver.openInputStream(imageUri)) {
            if (is == null) {
                callback.onError("Unable to read selected image.", -1);
                return null;
            }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            long total = 0;
            int read;
            while ((read = is.read(chunk)) != -1) {
                total += read;
                if (total > Constants.MAX_IMAGE_UPLOAD_BYTES) {
                    callback.onError(appContext.getString(R.string.error_image_too_large), 413);
                    return null;
                }
                buf.write(chunk, 0, read);
            }
            bytes = buf.toByteArray();
        } catch (IOException e) {
            callback.onError("Unable to read selected image.", -1);
            return null;
        }

        RequestBody body = RequestBody.create(bytes, MediaType.parse(normalized));
        MultipartBody.Part part = MultipartBody.Part.createFormData("image", "evidence.jpg", body);
        Call<DisputeApiDtos.EvidenceUploadResponse> call = apiService.uploadEvidenceImage(part);
        call.enqueue(new Callback<DisputeApiDtos.EvidenceUploadResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<DisputeApiDtos.EvidenceUploadResponse> call,
                    @NonNull Response<DisputeApiDtos.EvidenceUploadResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    DisputeApiDtos.EvidenceUploadResponse res = response.body();
                    callback.onSuccess(new DisputeApiDtos.EvidencePayload(
                            res.getFileUrl(),
                            res.getPublicId(),
                            res.getMimeType(),
                            caption != null ? caption.trim() : ""
                    ));
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_upload_image)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<DisputeApiDtos.EvidenceUploadResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }

    public Call<AdminApiResponses.ComplaintDetailResponse> createDispute(
            String bookingId,
            String category,
            String subject,
            String description,
            List<DisputeApiDtos.EvidencePayload> evidence,
            ComplaintDetailCallback callback
    ) {
        Call<AdminApiResponses.ComplaintDetailResponse> call = apiService.createDispute(
                new DisputeApiDtos.CreateDisputeRequest(bookingId, category, subject, description, evidence)
        );
        call.enqueue(new Callback<AdminApiResponses.ComplaintDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<AdminApiResponses.ComplaintDetailResponse> call,
                    @NonNull Response<AdminApiResponses.ComplaintDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body().getComplaint(), response.body().getMessage());
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_submit_dispute)),
                            response.code()
                    );
                }
            }

            @Override
            public void onFailure(@NonNull Call<AdminApiResponses.ComplaintDetailResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(ApiErrorParser.mapNetworkFailure(appContext, t), -1);
            }
        });
        return call;
    }
}
