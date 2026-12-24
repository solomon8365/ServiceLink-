package com.servicelink.app.utils;

import com.servicelink.app.BuildConfig;

import java.util.Locale;

/**
 * Centralized API configuration, role names, booking statuses, sort keys, upload rules, and intent keys.
 */
public final class Constants {

    private Constants() {
    }

    // Centralized REST API base URL injected via BuildConfig (gradle.properties)
    public static final String BASE_URL = BuildConfig.API_BASE_URL;
    // Network timeouts (seconds)
    public static final long CONNECT_TIMEOUT_SEC = 15L;
    public static final long READ_TIMEOUT_SEC = 20L;
    public static final long WRITE_TIMEOUT_SEC = 30L;

    // User roles matching PostgreSQL users.role
    public static final String ROLE_CUSTOMER = "customer";
    public static final String ROLE_PROVIDER = "provider";
    public static final String ROLE_ADMIN = "admin";

    // Provider verification statuses
    public static final String VERIFICATION_VERIFIED = "verified";
    public static final String VERIFICATION_PENDING = "pending";
    public static final String VERIFICATION_REJECTED = "rejected";

    // Booking statuses
    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_ACCEPTED = "Accepted";
    public static final String STATUS_REJECTED = "Rejected";
    public static final String STATUS_IN_PROGRESS = "In Progress";
    public static final String STATUS_COMPLETED = "Completed";
    public static final String STATUS_CANCELLED = "Cancelled";

    // Complaint statuses
    public static final String COMPLAINT_OPEN = "Open";
    public static final String COMPLAINT_UNDER_REVIEW = "Under Review";
    public static final String COMPLAINT_RESOLVED = "Resolved";
    public static final String COMPLAINT_REJECTED = "Rejected";

    // Service sort options
    public static final String SORT_POPULAR = "popular";
    public static final String SORT_PRICE_ASC = "price_asc";
    public static final String SORT_PRICE_DESC = "price_desc";
    public static final String SORT_RATING = "rating";

    // Pagination & debounce
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final long SEARCH_DEBOUNCE_MS = 400L;

    // Image upload validation constraints (5 MB max, backend-mediated Cloudinary upload)
    public static final long MAX_IMAGE_UPLOAD_BYTES = 5L * 1024L * 1024L;
    public static final String UPLOAD_FOLDER_SERVICES = "services";
    public static final String UPLOAD_FOLDER_AVATARS = "avatars";
    public static final String UPLOAD_FOLDER_CATEGORIES = "categories";

    // Intent extra keys
    public static final String EXTRA_SERVICE = "extra_service";
    public static final String EXTRA_SERVICE_ID = "extra_service_id";
    public static final String EXTRA_PACKAGE = "extra_package";
    public static final String EXTRA_PACKAGE_ID = "extra_package_id";
    public static final String EXTRA_PROVIDER = "extra_provider";
    public static final String EXTRA_PROVIDER_ID = "extra_provider_id";
    public static final String EXTRA_PROVIDER_SELF_MODE = "extra_provider_self_mode";
    public static final String EXTRA_BOOKING = "extra_booking";
    public static final String EXTRA_BOOKING_ID = "extra_booking_id";
    public static final String EXTRA_USER = "extra_user";
    public static final String EXTRA_USER_ID = "extra_user_id";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_COMPLAINT = "extra_complaint";
    public static final String EXTRA_COMPLAINT_ID = "extra_complaint_id";
    public static final String EXTRA_READ_ONLY = "extra_read_only";
    public static final String EXTRA_CATEGORY_ID = "extra_category_id";
    public static final String EXTRA_CATEGORY_NAME = "extra_category_name";
    public static final String EXTRA_SEARCH_QUERY = "extra_search_query";
    public static final String EXTRA_BOOKING_MODE = "extra_booking_mode";
    public static final String EXTRA_ADMIN_SECTION = "extra_admin_section";
    public static final String EXTRA_CONVERSATION_ID = "extra_conversation_id";
    public static final String EXTRA_CONVERSATION_TITLE = "extra_conversation_title";
    public static final String EXTRA_CUSTOMER_ID = "extra_customer_id";
    public static final String EXTRA_MAP_MODE = "extra_map_mode";
    public static final String MAP_MODE_CUSTOMER_NEARBY = "customer_nearby";
    public static final String MAP_MODE_PROVIDER_PICKER = "provider_picker";
    public static final String EXTRA_AUTH_NOTICE = "extra_auth_notice";

    // Booking history display modes
    public static final String MODE_CUSTOMER_BOOKINGS = "customer_bookings";
    public static final String MODE_PROVIDER_BOOKINGS = "provider_bookings";

    // Admin section keys
    public static final String ADMIN_SECTION_USERS = "users";
    public static final String ADMIN_SECTION_PROVIDERS = "providers";
    public static final String ADMIN_SECTION_CATEGORIES = "categories";
    public static final String ADMIN_SECTION_COMPLAINTS = "complaints";

    // Splash delay
    public static final long SPLASH_DELAY_MS = 1200L;

    /**
     * Normalizes backend role strings safely without inventing elevated permissions.
     */
    public static String normalizeRole(String rawRole) {
        if (rawRole == null) {
            return "";
        }
        String normalized = rawRole.trim().toLowerCase(Locale.ROOT);
        if ("service_provider".equals(normalized) || "service provider".equals(normalized)) {
            return ROLE_PROVIDER;
        }
        if ("administrator".equals(normalized)) {
            return ROLE_ADMIN;
        }
        return normalized;
    }
}
