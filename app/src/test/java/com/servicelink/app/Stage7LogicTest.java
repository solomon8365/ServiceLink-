package com.servicelink.app;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.servicelink.app.models.AdminApiRequests;
import com.servicelink.app.models.Category;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.FcmTokenRequest;
import com.servicelink.app.models.MediaUploadResponse;
import com.servicelink.app.models.Notification;
import com.servicelink.app.models.Provider;
import com.servicelink.app.models.ProviderProfileUpdateRequest;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServiceUpsertRequest;
import com.servicelink.app.models.User;
import com.servicelink.app.models.UserProfileUpdateRequest;
import com.servicelink.app.utils.NotificationHelper;
import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 7 FCM notification routing, Cloudinary media DTOs,
 * image MIME validation, and user profile/avatar models.
 */
public class Stage7LogicTest {

    @Test
    public void resolveChannelId_routesBookingAccountAndGeneralCorrectly() {
        assertEquals(NotificationHelper.CHANNEL_BOOKINGS,
                NotificationHelper.resolveChannelId("booking_accepted", "booking"));
        assertEquals(NotificationHelper.CHANNEL_BOOKINGS,
                NotificationHelper.resolveChannelId("review_received", "review"));
        assertEquals(NotificationHelper.CHANNEL_ACCOUNT,
                NotificationHelper.resolveChannelId("provider_verified", "provider_verification"));
        assertEquals(NotificationHelper.CHANNEL_ACCOUNT,
                NotificationHelper.resolveChannelId("complaint_updated", "complaint"));
        assertEquals(NotificationHelper.CHANNEL_ACCOUNT,
                NotificationHelper.resolveChannelId("account_status", "account"));
        assertEquals(NotificationHelper.CHANNEL_GENERAL,
                NotificationHelper.resolveChannelId("system_announcement", "general"));
        assertEquals(NotificationHelper.CHANNEL_GENERAL,
                NotificationHelper.resolveChannelId(null, null));
    }

    @Test
    public void isAllowedImageMimeType_acceptsJpegPngWebpOnly() {
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/jpeg"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/jpg"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/png"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("image/webp"));
        assertTrue(ValidationUtils.isAllowedImageMimeType("IMAGE/JPEG"));

        assertFalse(ValidationUtils.isAllowedImageMimeType("image/gif"));
        assertFalse(ValidationUtils.isAllowedImageMimeType("image/svg+xml"));
        assertFalse(ValidationUtils.isAllowedImageMimeType("application/pdf"));
        assertFalse(ValidationUtils.isAllowedImageMimeType(""));
        assertFalse(ValidationUtils.isAllowedImageMimeType(null));
    }

    @Test
    public void mediaUploadResponse_andPublicIdModelsDeserializeCorrectly() {
        Gson gson = new Gson();

        String uploadJson = "{"
                + "\"success\":true,"
                + "\"message\":\"Image uploaded successfully\","
                + "\"secure_url\":\"https://res.cloudinary.com/demo/image/upload/v1/servicelink/services/sample.jpg\","
                + "\"public_id\":\"servicelink/services/sample\","
                + "\"width\":1200,"
                + "\"height\":800,"
                + "\"format\":\"jpg\""
                + "}";
        MediaUploadResponse upload = gson.fromJson(uploadJson, MediaUploadResponse.class);
        assertNotNull(upload);
        assertTrue(upload.isSuccess());
        assertEquals("https://res.cloudinary.com/demo/image/upload/v1/servicelink/services/sample.jpg", upload.getImageUrl());
        assertEquals("servicelink/services/sample", upload.getPublicId());
        assertEquals(Integer.valueOf(1200), upload.getWidth());
        assertEquals(Integer.valueOf(800), upload.getHeight());
        assertEquals("jpg", upload.getFormat());

        String serviceJson = "{\"id\":\"s-1\",\"title\":\"Drain Cleaning\",\"image_url\":\"https://res.cloudinary.com/demo/s.jpg\",\"image_public_id\":\"servicelink/services/s1\"}";
        Service service = gson.fromJson(serviceJson, Service.class);
        assertEquals("servicelink/services/s1", service.getImagePublicId());

        String providerJson = "{\"id\":\"p-1\",\"business_name\":\"Pro Plumbing\",\"avatar_url\":\"https://res.cloudinary.com/demo/p.jpg\",\"avatar_public_id\":\"servicelink/avatars/p1\"}";
        Provider provider = gson.fromJson(providerJson, Provider.class);
        assertEquals("servicelink/avatars/p1", provider.getAvatarPublicId());

        String categoryJson = "{\"id\":\"c-1\",\"name\":\"Plumbing\",\"image_url\":\"https://res.cloudinary.com/demo/c.jpg\",\"image_public_id\":\"servicelink/categories/c1\"}";
        Category category = gson.fromJson(categoryJson, Category.class);
        assertEquals("servicelink/categories/c1", category.getImagePublicId());

        String userJson = "{\"id\":\"u-1\",\"full_name\":\"Abusha\",\"email\":\"abusha@example.com\",\"role\":\"customer\",\"avatar_url\":\"https://res.cloudinary.com/demo/u.jpg\",\"avatar_public_id\":\"servicelink/avatars/u1\"}";
        User user = gson.fromJson(userJson, User.class);
        assertEquals("https://res.cloudinary.com/demo/u.jpg", user.getAvatarUrl());
        assertEquals("servicelink/avatars/u1", user.getAvatarPublicId());
    }

    @Test
    public void notificationAndStage7Requests_serializeAndDeserializeCorrectly() {
        Gson gson = new Gson();

        String notifJson = "{"
                + "\"id\":\"n-1\","
                + "\"title\":\"Booking Accepted\","
                + "\"message\":\"Your booking was accepted.\","
                + "\"type\":\"booking_accepted\","
                + "\"category_tag\":\"booking\","
                + "\"reference_id\":\"b-99\","
                + "\"is_read\":false,"
                + "\"created_at\":\"2026-12-15T12:00:00Z\""
                + "}";
        Notification notification = gson.fromJson(notifJson, Notification.class);
        assertEquals("n-1", notification.getId());
        assertEquals("booking_accepted", notification.getType());
        assertEquals("booking", notification.getCategoryTag());
        assertEquals("b-99", notification.getReferenceId());
        assertFalse(notification.isRead());

        CustomerApiResponses.UnreadCountResponse countResponse =
                gson.fromJson("{\"success\":true,\"unread_count\":7}", CustomerApiResponses.UnreadCountResponse.class);
        assertTrue(countResponse.isSuccess());
        assertEquals(7, countResponse.getUnreadCount());

        CustomerApiResponses.BasicApiResponse basicResponse =
                gson.fromJson("{\"success\":true,\"message\":\"Deleted\",\"unread_count\":4}",
                        CustomerApiResponses.BasicApiResponse.class);
        assertEquals(Integer.valueOf(4), basicResponse.getUnreadCount());

        JsonObject fcmJson = JsonParser.parseString(
                gson.toJson(new FcmTokenRequest("fcm-abc-123", "android", "Pixel 8"))
        ).getAsJsonObject();
        assertEquals("fcm-abc-123", fcmJson.get("fcm_token").getAsString());
        assertEquals("android", fcmJson.get("platform").getAsString());
        assertEquals("Pixel 8", fcmJson.get("device_name").getAsString());

        JsonObject avatarReq = JsonParser.parseString(
                gson.toJson(UserProfileUpdateRequest.forAvatar("https://res.cloudinary.com/a.jpg", "servicelink/avatars/a"))
        ).getAsJsonObject();
        assertEquals("https://res.cloudinary.com/a.jpg", avatarReq.get("avatar_url").getAsString());
        assertEquals("servicelink/avatars/a", avatarReq.get("avatar_public_id").getAsString());

        JsonObject serviceReq = JsonParser.parseString(
                gson.toJson(new ServiceUpsertRequest("AC Tune-Up", "cat-1", "Full check", 49.0, "/ visit",
                        "https://res.cloudinary.com/s.jpg", "servicelink/services/s", "Mon-Fri", true))
        ).getAsJsonObject();
        assertEquals("servicelink/services/s", serviceReq.get("image_public_id").getAsString());

        JsonObject providerReq = JsonParser.parseString(
                gson.toJson(new ProviderProfileUpdateRequest("Sam K", "Sam Plumbing", "0911223344",
                        "sam@example.com", "Bio", "Addis", "Plumbing", 5,
                        "https://res.cloudinary.com/p.jpg", "servicelink/avatars/p"))
        ).getAsJsonObject();
        assertEquals("servicelink/avatars/p", providerReq.get("avatar_public_id").getAsString());

        JsonObject catReq = JsonParser.parseString(
                gson.toJson(new AdminApiRequests.CategoryUpsertRequest("Plumbing", "Pipes", "plumbing",
                        "https://res.cloudinary.com/c.jpg", "servicelink/categories/c", true))
        ).getAsJsonObject();
        assertEquals("servicelink/categories/c", catReq.get("image_public_id").getAsString());
    }
}
