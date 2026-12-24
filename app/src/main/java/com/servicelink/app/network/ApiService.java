package com.servicelink.app.network;

import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.AssistantChatRequest;
import com.servicelink.app.models.AssistantChatResponse;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.Availability;
import com.servicelink.app.models.CancelBookingRequest;
import com.servicelink.app.models.CreateBookingRequest;
import com.servicelink.app.models.DisputeApiDtos;
import com.servicelink.app.models.CreateReviewRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.FcmTokenRequest;
import com.servicelink.app.models.LocationApiDtos;
import com.servicelink.app.models.LoginRequest;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.MessagingApiDtos;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.models.ModerationApiDtos;
import com.servicelink.app.models.PackageApiDtos;
import com.servicelink.app.models.ProviderAnalyticsResponse;
import com.servicelink.app.models.ProviderBookingActionRequest;
import com.servicelink.app.models.ProviderProfileUpdateRequest;
import com.servicelink.app.models.RegisterRequest;
import com.servicelink.app.models.RescheduleBookingRequest;
import com.servicelink.app.models.ServiceUpsertRequest;
import com.servicelink.app.models.SettingsApiDtos;
import com.servicelink.app.models.UserProfileUpdateRequest;
import com.servicelink.app.models.VerificationApiDtos;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Retrofit REST API interface matching the Node.js + Express backend contract.
 */
public interface ApiService {

    // Stage 3 Authentication
    @POST("auth/register")
    Call<AuthResponse> register(@Body RegisterRequest request);

    @POST("auth/login")
    Call<AuthResponse> login(@Body LoginRequest request);

    @GET("auth/me")
    Call<AuthResponse> getCurrentUser();

    @POST("auth/logout")
    Call<AuthResponse> logout();

    // Stage 4 Customer Discovery, Categories & Providers
    @GET("categories")
    Call<CustomerApiResponses.CategoriesResponse> getCategories();

    @GET("services")
    Call<CustomerApiResponses.ServicesResponse> getServices(
            @Query("search") String search,
            @Query("category_id") String categoryId,
            @Query("category") String categoryName,
            @Query("min_price") Double minPrice,
            @Query("max_price") Double maxPrice,
            @Query("sort") String sort,
            @Query("page") Integer page,
            @Query("limit") Integer limit,
            @Query("popular") Boolean popular
    );

    @GET("recommendations")
    Call<CustomerApiResponses.RecommendationsResponse> getRecommendations(
            @Query("categoryId") String categoryId,
            @Query("location") String location,
            @Query("minPrice") Double minPrice,
            @Query("maxPrice") Double maxPrice,
            @Query("limit") Integer limit
    );

    @POST("assistant/chat")
    Call<AssistantChatResponse> chatWithAssistant(@Body AssistantChatRequest request);

    // Stage 3 Real-Time Messaging
    @POST("conversations")
    Call<MessagingApiDtos.ConversationResponse> createOrGetConversation(
            @Body MessagingApiDtos.CreateConversationRequest request
    );

    @GET("conversations")
    Call<MessagingApiDtos.ConversationsResponse> getConversations();

    @GET("conversations/{id}/messages")
    Call<MessagingApiDtos.MessagesResponse> getConversationMessages(
            @Path("id") String conversationId,
            @Query("limit") Integer limit
    );

    @POST("conversations/{id}/messages")
    Call<MessagingApiDtos.SendMessageResponse> sendConversationMessage(
            @Path("id") String conversationId,
            @Body MessagingApiDtos.SendMessageRequest request
    );

    @PATCH("conversations/{id}/read")
    Call<CustomerApiResponses.BasicApiResponse> markConversationRead(@Path("id") String conversationId);

    @GET("messages/unread-count")
    Call<MessagingApiDtos.UnreadCountResponse> getUnreadMessageCount();

    // Stage 4 GPS Location & Nearby Discovery
    @GET("providers/nearby")
    Call<LocationApiDtos.NearbyProvidersResponse> getNearbyProviders(
            @Query("latitude") double latitude,
            @Query("longitude") double longitude,
            @Query("radius") double radiusKm,
            @Query("category_id") String categoryId,
            @Query("search") String search
    );

    @PUT("provider/location")
    Call<LocationApiDtos.UpdateLocationResponse> updateProviderLocation(
            @Body LocationApiDtos.UpdateLocationRequest request
    );

    @GET("services/{id}")
    Call<CustomerApiResponses.ServiceDetailResponse> getServiceDetails(@Path("id") String serviceId);

    @GET("services/{id}/availability")
    Call<CustomerApiResponses.AvailabilityResponse> getServiceAvailability(
            @Path("id") String serviceId,
            @Query("date") String date
    );

    @GET("services/{id}/availability/calendar")
    Call<CustomerApiResponses.CalendarAvailabilityResponse> getServiceAvailabilityCalendar(
            @Path("id") String serviceId,
            @Query("month") String month
    );

    @GET("providers")
    Call<CustomerApiResponses.ProvidersResponse> getRecommendedProviders(
            @Query("recommended") Boolean recommended
    );

    @GET("providers/{id}")
    Call<CustomerApiResponses.ProviderDetailResponse> getProviderProfile(@Path("id") String providerId);

    // Stage 4 Customer Bookings
    @POST("bookings")
    Call<CustomerApiResponses.BookingDetailResponse> createBooking(@Body CreateBookingRequest request);

    @GET("bookings/my")
    Call<CustomerApiResponses.BookingsResponse> getMyBookings(
            @Query("status") String status,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("bookings/{id}")
    Call<CustomerApiResponses.BookingDetailResponse> getBookingDetails(@Path("id") String bookingId);

    @PATCH("bookings/{id}/cancel")
    Call<CustomerApiResponses.BookingDetailResponse> cancelBooking(
            @Path("id") String bookingId,
            @Body CancelBookingRequest request
    );

    @PATCH("bookings/{id}/reschedule")
    Call<CustomerApiResponses.BookingDetailResponse> rescheduleBooking(
            @Path("id") String bookingId,
            @Body RescheduleBookingRequest request
    );

    // Stage 4 Ratings & Reviews
    @GET("reviews")
    Call<CustomerApiResponses.ReviewsResponse> getReviews(
            @Query("service_id") String serviceId,
            @Query("provider_id") String providerId,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @POST("reviews")
    Call<CustomerApiResponses.ReviewResponse> submitReview(@Body CreateReviewRequest request);

    // Stage 4, 5 & 7 Notifications + FCM Device Tokens
    @POST("v1/devices/fcm-token")
    Call<CustomerApiResponses.BasicApiResponse> registerFcmToken(@Body FcmTokenRequest request);

    @DELETE("v1/devices/fcm-token")
    Call<CustomerApiResponses.BasicApiResponse> unregisterFcmToken(@Query("fcm_token") String fcmToken);

    @GET("v1/notifications")
    Call<CustomerApiResponses.NotificationsResponse> getNotifications();

    @GET("v1/notifications/unread-count")
    Call<CustomerApiResponses.UnreadCountResponse> getUnreadNotificationCount();

    @PATCH("v1/notifications/{id}/read")
    Call<CustomerApiResponses.BasicApiResponse> markNotificationRead(@Path("id") String notificationId);

    @PATCH("v1/notifications/read-all")
    Call<CustomerApiResponses.BasicApiResponse> markAllNotificationsRead();

    @DELETE("v1/notifications/{id}")
    Call<CustomerApiResponses.BasicApiResponse> deleteNotification(@Path("id") String notificationId);

    // Stage 7 Authenticated User Profile & Avatar
    @PUT("v1/users/me/profile")
    Call<AuthResponse> updateMyUserProfile(@Body UserProfileUpdateRequest request);

    @PUT("v1/users/me/avatar")
    Call<AuthResponse> updateMyUserAvatar(@Body UserProfileUpdateRequest request);

    // Stage 5 Provider Dashboard & Profile Management
    @GET("provider/dashboard")
    Call<ProviderApiResponses.DashboardResponse> getProviderDashboard();

    @GET("provider/profile")
    Call<ProviderApiResponses.ProfileResponse> getMyProviderProfile();

    @PUT("provider/profile")
    Call<ProviderApiResponses.ProfileResponse> updateMyProviderProfile(@Body ProviderProfileUpdateRequest request);

    // Stage 5 & 7 Backend-Mediated Image Upload (Cloudinary hosted on Node.js server)
    @Multipart
    @POST("v1/media/images")
    Call<MediaUploadResponse> uploadMediaImage(
            @Part MultipartBody.Part image,
            @Part("folder") RequestBody folder,
            @Part("old_public_id") RequestBody oldPublicId
    );

    @Multipart
    @POST("uploads/image")
    Call<ProviderApiResponses.ImageUploadResponse> uploadImage(
            @Part MultipartBody.Part image,
            @Part("folder") RequestBody folder
    );

    // Stage 5 Provider Service CRUD
    @GET("provider/services")
    Call<CustomerApiResponses.ServicesResponse> getProviderServices(
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @POST("provider/services")
    Call<ProviderApiResponses.ServiceResponse> createProviderService(@Body ServiceUpsertRequest request);

    @PUT("provider/services/{id}")
    Call<ProviderApiResponses.ServiceResponse> updateProviderService(
            @Path("id") String serviceId,
            @Body ServiceUpsertRequest request
    );

    @DELETE("provider/services/{id}")
    Call<CustomerApiResponses.BasicApiResponse> deleteProviderService(@Path("id") String serviceId);

    // Stage 5 Provider Availability Management
    @GET("provider/availability")
    Call<ProviderApiResponses.AvailabilityResponse> getProviderAvailability();

    @PUT("provider/availability")
    Call<ProviderApiResponses.AvailabilityResponse> updateProviderAvailability(@Body Availability availability);

    // Stage 5 Provider Booking Requests & Lifecycle
    @GET("provider/bookings")
    Call<CustomerApiResponses.BookingsResponse> getProviderBookings(
            @Query("status") String status,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("provider/bookings/{id}")
    Call<CustomerApiResponses.BookingDetailResponse> getProviderBookingDetails(@Path("id") String bookingId);

    @PATCH("provider/bookings/{id}/accept")
    Call<CustomerApiResponses.BookingDetailResponse> acceptProviderBooking(@Path("id") String bookingId);

    @PATCH("provider/bookings/{id}/reject")
    Call<CustomerApiResponses.BookingDetailResponse> rejectProviderBooking(
            @Path("id") String bookingId,
            @Body ProviderBookingActionRequest request
    );

    @PATCH("provider/bookings/{id}/status")
    Call<CustomerApiResponses.BookingDetailResponse> updateProviderBookingStatus(
            @Path("id") String bookingId,
            @Body ProviderBookingActionRequest request
    );

    @PATCH("provider/bookings/{id}/cancel")
    Call<CustomerApiResponses.BookingDetailResponse> cancelProviderBooking(
            @Path("id") String bookingId,
            @Body CancelBookingRequest request
    );

    // Stage 5 Provider Reviews (Read-Only)
    @GET("provider/reviews")
    Call<CustomerApiResponses.ReviewsResponse> getProviderReviews(
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    // Stage 6 Administrator Dashboard, Profile & Monitoring
    @GET("admin/dashboard")
    Call<AdminApiResponses.DashboardResponse> getAdminDashboard();

    @GET("admin/users")
    Call<AdminApiResponses.UsersResponse> getAdminUsers(
            @Query("search") String search,
            @Query("role") String role,
            @Query("status") String status,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("admin/users/{id}")
    Call<AdminApiResponses.UserDetailResponse> getAdminUserDetails(@Path("id") String userId);

    @PATCH("admin/users/{id}/status")
    Call<AdminApiResponses.UserDetailResponse> updateAdminUserStatus(
            @Path("id") String userId,
            @Body AdminApiRequests.UserStatusRequest request
    );

    @GET("admin/providers")
    Call<AdminApiResponses.ProvidersListResponse> getAdminProviders(
            @Query("search") String search,
            @Query("verification_status") String verificationStatus,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("admin/providers/{id}")
    Call<AdminApiResponses.AdminProviderDetailResponse> getAdminProviderDetails(@Path("id") String providerId);

    @PATCH("admin/providers/{id}/verify")
    Call<AdminApiResponses.AdminProviderDetailResponse> verifyAdminProvider(
            @Path("id") String providerId,
            @Body AdminApiRequests.ProviderVerifyRequest request
    );

    @GET("admin/categories")
    Call<CustomerApiResponses.CategoriesResponse> getAdminCategories();

    @POST("admin/categories")
    Call<AdminApiResponses.CategoryMutationResponse> createAdminCategory(
            @Body AdminApiRequests.CategoryUpsertRequest request
    );

    @PUT("admin/categories/{id}")
    Call<AdminApiResponses.CategoryMutationResponse> updateAdminCategory(
            @Path("id") String categoryId,
            @Body AdminApiRequests.CategoryUpsertRequest request
    );

    @DELETE("admin/categories/{id}")
    Call<CustomerApiResponses.BasicApiResponse> deleteAdminCategory(@Path("id") String categoryId);

    @GET("admin/complaints")
    Call<AdminApiResponses.ComplaintsResponse> getAdminComplaints(
            @Query("status") String status,
            @Query("search") String search,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("admin/complaints/{id}")
    Call<AdminApiResponses.ComplaintDetailResponse> getAdminComplaintDetails(@Path("id") String complaintId);

    @PATCH("admin/complaints/{id}")
    Call<AdminApiResponses.ComplaintDetailResponse> updateAdminComplaint(
            @Path("id") String complaintId,
            @Body AdminApiRequests.ComplaintUpdateRequest request
    );

    @GET("admin/bookings")
    Call<CustomerApiResponses.BookingsResponse> getAdminBookings(
            @Query("search") String search,
            @Query("status") String status,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("admin/bookings/{id}")
    Call<CustomerApiResponses.BookingDetailResponse> getAdminBookingDetails(@Path("id") String bookingId);

    @GET("admin/reports")
    Call<AdminApiResponses.ReportResponse> getAdminReports(
            @Query("start_date") String startDate,
            @Query("end_date") String endDate
    );

    @GET("admin/profile")
    Call<AdminApiResponses.UserDetailResponse> getAdminProfile();

    @PUT("admin/profile")
    Call<AdminApiResponses.UserDetailResponse> updateAdminProfile(
            @Body AdminApiRequests.AdminProfileUpdateRequest request
    );

    @PATCH("admin/profile/password")
    Call<CustomerApiResponses.BasicApiResponse> changeAdminPassword(
            @Body AdminApiRequests.ChangePasswordRequest request
    );

    // Provider Verification & Trust System
    @GET("provider/verification")
    Call<VerificationApiDtos.VerificationStatusResponse> getProviderVerification();

    @Multipart
    @POST("v1/media/documents")
    Call<VerificationApiDtos.DocumentUploadResponse> uploadVerificationDocument(
            @Part MultipartBody.Part document
    );

    @GET("v1/media/documents/{docId}/access")
    Call<VerificationApiDtos.DocumentAccessResponse> getVerificationDocumentAccess(
            @Path("docId") String docId
    );

    @POST("provider/verification/documents")
    Call<VerificationApiDtos.AttachVerificationDocumentResponse> attachVerificationDocument(
            @Body VerificationApiDtos.AttachVerificationDocumentRequest request
    );

    @DELETE("provider/verification/documents/{docId}")
    Call<CustomerApiResponses.BasicApiResponse> deleteVerificationDocument(
            @Path("docId") String docId
    );

    @POST("provider/verification/submit")
    Call<VerificationApiDtos.SubmitVerificationResponse> submitProviderVerification(
            @Body VerificationApiDtos.SubmitVerificationRequest request
    );

    // Advanced Settings & Personalization
    @GET("users/me/settings")
    Call<SettingsApiDtos.UserSettingsResponse> getUserSettings();

    @PUT("users/me/settings")
    Call<SettingsApiDtos.UserSettingsResponse> updateUserSettings(
            @Body SettingsApiDtos.UpdateSettingsRequest request
    );

    @PATCH("users/me/password")
    Call<CustomerApiResponses.BasicApiResponse> changeUserPassword(
            @Body AdminApiRequests.ChangePasswordRequest request
    );

    @PATCH("users/me/email")
    Call<AuthResponse> changeUserEmail(
            @Body SettingsApiDtos.ChangeEmailRequest request
    );

    @POST("users/me/logout-all")
    Call<CustomerApiResponses.BasicApiResponse> logoutAllDevices();

    @POST("users/me/deletion-request")
    Call<SettingsApiDtos.DeletionRequestResponse> requestAccountDeletion(
            @Body SettingsApiDtos.DeletionRequestPayload request
    );

    // Service Quality & Dispute Resolution
    @Multipart
    @POST("v1/media/evidence")
    Call<DisputeApiDtos.EvidenceUploadResponse> uploadEvidenceImage(
            @Part MultipartBody.Part image
    );

    @POST("bookings/{id}/confirm-completion")
    Call<CustomerApiResponses.BookingDetailResponse> confirmBookingCompletion(
            @Path("id") String bookingId
    );

    @POST("complaints")
    Call<AdminApiResponses.ComplaintDetailResponse> createDispute(
            @Body DisputeApiDtos.CreateDisputeRequest request
    );

    @GET("complaints/my")
    Call<AdminApiResponses.ComplaintsResponse> getMyDisputes(
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("complaints/{id}")
    Call<AdminApiResponses.ComplaintDetailResponse> getDisputeDetails(
            @Path("id") String complaintId
    );

    @GET("provider/disputes")
    Call<AdminApiResponses.ComplaintsResponse> getProviderDisputes(
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("provider/analytics")
    Call<ProviderAnalyticsResponse> getProviderAnalytics(
            @Query("period") String period,
            @Query("start_date") String startDate,
            @Query("end_date") String endDate
    );

    // Smart Service Packages & Bundles
    @GET("provider/packages")
    Call<PackageApiDtos.PackageListResponse> getProviderPackages();

    @POST("provider/packages")
    Call<PackageApiDtos.PackageDetailResponse> createProviderPackage(
            @Body PackageApiDtos.PackageUpsertRequest request
    );

    @PUT("provider/packages/{id}")
    Call<PackageApiDtos.PackageDetailResponse> updateProviderPackage(
            @Path("id") String packageId,
            @Body PackageApiDtos.PackageUpsertRequest request
    );

    @PATCH("provider/packages/{id}/status")
    Call<PackageApiDtos.PackageDetailResponse> updateProviderPackageStatus(
            @Path("id") String packageId,
            @Body PackageApiDtos.PackageStatusRequest request
    );

    @DELETE("provider/packages/{id}")
    Call<CustomerApiResponses.BasicApiResponse> deleteProviderPackage(@Path("id") String packageId);

    @GET("packages")
    Call<PackageApiDtos.PackageListResponse> getPackages(
            @Query("search") String search,
            @Query("location") String location,
            @Query("min_price") Double minPrice,
            @Query("max_price") Double maxPrice,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @GET("packages/{id}")
    Call<PackageApiDtos.PackageDetailResponse> getPackageDetails(@Path("id") String packageId);

    @GET("packages/{id}/availability")
    Call<CustomerApiResponses.AvailabilityResponse> getPackageAvailability(
            @Path("id") String packageId,
            @Query("date") String date
    );

    @POST("packages/{id}/book")
    Call<CustomerApiResponses.BookingDetailResponse> createPackageBooking(
            @Path("id") String packageId,
            @Body CreateBookingRequest request
    );

    @GET("admin/packages")
    Call<PackageApiDtos.PackageListResponse> getAdminPackages(
            @Query("moderation_status") String moderationStatus,
            @Query("search") String search,
            @Query("page") Integer page,
            @Query("limit") Integer limit
    );

    @PATCH("admin/packages/{id}/moderate")
    Call<PackageApiDtos.PackageDetailResponse> moderateAdminPackage(
            @Path("id") String packageId,
            @Body PackageApiDtos.PackageModerateRequest request
    );

    // Smart Service Moderation & Auto-Suspension
    @POST("services/{id}/report")
    Call<ModerationApiDtos.ReportResponse> reportService(
            @Path("id") String serviceId,
            @Body ModerationApiDtos.ReportServiceRequest request
    );

    @GET("provider/services/{id}/moderation")
    Call<ModerationApiDtos.ProviderModerationResponse> getProviderServiceModeration(
            @Path("id") String serviceId
    );

    @POST("provider/services/{id}/appeal")
    Call<CustomerApiResponses.BasicApiResponse> submitServiceAppeal(
            @Path("id") String serviceId,
            @Body ModerationApiDtos.SubmitAppealRequest request
    );

    @GET("admin/moderation/services")
    Call<ModerationApiDtos.AdminQueueResponse> getAdminModerationQueue(
            @Query("moderation_status") String moderationStatus
    );

    @PATCH("admin/moderation/services/{id}")
    Call<CustomerApiResponses.BasicApiResponse> decideAdminServiceModeration(
            @Path("id") String serviceId,
            @Body ModerationApiDtos.AdminServiceDecisionRequest request
    );
}
