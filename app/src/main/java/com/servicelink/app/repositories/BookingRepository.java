package com.servicelink.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;

import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CancelBookingRequest;
import com.servicelink.app.models.CreateBookingRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.models.ProviderBookingActionRequest;
import com.servicelink.app.models.RescheduleBookingRequest;
import com.servicelink.app.network.ApiClient;
import com.servicelink.app.network.ApiService;
import com.servicelink.app.utils.ApiErrorParser;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Repository for customer bookings and provider booking lifecycle operations.
 */
public class BookingRepository {

    public interface BookingsCallback {
        void onSuccess(List<Booking> bookings, CustomerApiResponses.PaginationInfo pagination);

        void onError(String message, int statusCode);
    }

    public interface BookingActionCallback {
        void onSuccess(Booking booking, String message);

        void onError(String message, int statusCode);
    }

    private final Context appContext;
    private final ApiService apiService;

    public BookingRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.apiService = ApiClient.getInstance(appContext).getApiService();
    }

    public Call<CustomerApiResponses.BookingDetailResponse> createBooking(
            String serviceId,
            String bookingDate,
            String preferredTime,
            String location,
            String notes,
            BookingActionCallback callback
    ) {
        CreateBookingRequest request = new CreateBookingRequest(
                serviceId,
                bookingDate.trim(),
                preferredTime.trim(),
                location.trim(),
                notes.trim()
        );
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.createBooking(request);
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
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : appContext.getString(R.string.booking_created_success);
                    callback.onSuccess(response.body().getBooking(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_create_booking)),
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

    public Call<CustomerApiResponses.BookingsResponse> getMyBookings(
            String status,
            Integer page,
            Integer limit,
            BookingsCallback callback
    ) {
        String safeStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;
        Call<CustomerApiResponses.BookingsResponse> call = apiService.getMyBookings(safeStatus, page, limit);
        enqueueBookingsListCall(call, callback);
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> getBookingDetails(
            String bookingId,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.getBookingDetails(bookingId);
        enqueueBookingDetailCall(call, appContext.getString(R.string.error_load_booking_details), "", callback);
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> cancelBooking(
            String bookingId,
            String reason,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.cancelBooking(
                bookingId,
                new CancelBookingRequest(reason != null ? reason.trim() : "")
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_cancel_booking),
                appContext.getString(R.string.booking_cancelled_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> rescheduleBooking(
            String bookingId,
            String bookingDate,
            String preferredTime,
            String reason,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.rescheduleBooking(
                bookingId,
                new RescheduleBookingRequest(
                        bookingDate != null ? bookingDate.trim() : "",
                        preferredTime != null ? preferredTime.trim() : "",
                        reason != null ? reason.trim() : ""
                )
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_reschedule_booking),
                appContext.getString(R.string.booking_rescheduled_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> cancelProviderBooking(
            String bookingId,
            String reason,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.cancelProviderBooking(
                bookingId,
                new CancelBookingRequest(reason != null ? reason.trim() : "")
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_cancel_booking),
                appContext.getString(R.string.booking_cancelled_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingsResponse> getProviderBookings(
            String status,
            Integer page,
            Integer limit,
            BookingsCallback callback
    ) {
        String safeStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;
        Call<CustomerApiResponses.BookingsResponse> call = apiService.getProviderBookings(safeStatus, page, limit);
        enqueueBookingsListCall(call, callback);
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> getProviderBookingDetails(
            String bookingId,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.getProviderBookingDetails(bookingId);
        enqueueBookingDetailCall(call, appContext.getString(R.string.error_load_booking_details), "", callback);
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> acceptProviderBooking(
            String bookingId,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.acceptProviderBooking(bookingId);
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_accept_booking),
                appContext.getString(R.string.booking_accepted_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> rejectProviderBooking(
            String bookingId,
            String reason,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.rejectProviderBooking(
                bookingId,
                ProviderBookingActionRequest.reject(reason != null ? reason.trim() : "")
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_reject_booking),
                appContext.getString(R.string.booking_rejected_success),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> updateProviderBookingStatus(
            String bookingId,
            String nextStatus,
            String note,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.updateProviderBookingStatus(
                bookingId,
                ProviderBookingActionRequest.statusUpdate(nextStatus, note != null ? note.trim() : "")
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_update_booking_status),
                appContext.getString(R.string.booking_status_updated_success, nextStatus),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> completeBookingWithEvidence(
            String bookingId,
            String completionNote,
            List<DisputeApiDtos.EvidencePayload> evidence,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.updateProviderBookingStatus(
                bookingId,
                ProviderBookingActionRequest.completeWithEvidence(
                        completionNote != null ? completionNote.trim() : "",
                        evidence
                )
        );
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_update_booking_status),
                appContext.getString(R.string.booking_status_updated_success, "Completed"),
                callback
        );
        return call;
    }

    public Call<CustomerApiResponses.BookingDetailResponse> confirmBookingCompletion(
            String bookingId,
            BookingActionCallback callback
    ) {
        Call<CustomerApiResponses.BookingDetailResponse> call = apiService.confirmBookingCompletion(bookingId);
        enqueueBookingDetailCall(
                call,
                appContext.getString(R.string.error_confirm_completion),
                appContext.getString(R.string.quality_confirmed_success),
                callback
        );
        return call;
    }

    private void enqueueBookingsListCall(
            Call<CustomerApiResponses.BookingsResponse> call,
            BookingsCallback callback
    ) {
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
                            ApiErrorParser.parseErrorMessage(appContext, response, appContext.getString(R.string.error_load_bookings)),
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
    }

    private void enqueueBookingDetailCall(
            Call<CustomerApiResponses.BookingDetailResponse> call,
            String fallbackError,
            String defaultSuccessMessage,
            BookingActionCallback callback
    ) {
        call.enqueue(new Callback<CustomerApiResponses.BookingDetailResponse>() {
            @Override
            public void onResponse(
                    @NonNull Call<CustomerApiResponses.BookingDetailResponse> call,
                    @NonNull Response<CustomerApiResponses.BookingDetailResponse> response
            ) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    String msg = !response.body().getMessage().isEmpty()
                            ? response.body().getMessage()
                            : defaultSuccessMessage;
                    callback.onSuccess(response.body().getBooking(), msg);
                } else {
                    callback.onError(
                            ApiErrorParser.parseErrorMessage(appContext, response, fallbackError),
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
    }
}
