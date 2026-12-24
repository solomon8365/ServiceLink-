package com.servicelink.app;

import com.google.gson.Gson;
import com.servicelink.app.adapters.ServiceRecommendationAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.ServiceRecommendation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class Stage1RecommendationsTest {

    private final Gson gson = new Gson();

    @Test
    public void recommendationsResponse_parsesFieldsAndFallbacks() {
        String json = "{\n"
                + "  \"success\": true,\n"
                + "  \"recommendations\": [\n"
                + "    {\n"
                + "      \"recommendation_score\": 92.5,\n"
                + "      \"recommendation_reason\": \"Recommended because this provider matches your selected Plumbing category, serves your area (Bole).\",\n"
                + "      \"service\": {\n"
                + "        \"id\": \"svc-1\",\n"
                + "        \"title\": \"Emergency Pipe & Leak Repair\",\n"
                + "        \"price\": 45.0,\n"
                + "        \"price_unit\": \"/ visit\",\n"
                + "        \"rating\": 4.8,\n"
                + "        \"review_count\": 14,\n"
                + "        \"provider_verified\": true\n"
                + "      },\n"
                + "      \"provider\": {\n"
                + "        \"id\": \"prov-1\",\n"
                + "        \"name\": \"Samuel K. Plumbing\",\n"
                + "        \"is_verified\": true,\n"
                + "        \"rating\": 4.9,\n"
                + "        \"review_count\": 14\n"
                + "      },\n"
                + "      \"category\": {\n"
                + "        \"id\": \"cat-1\",\n"
                + "        \"name\": \"Plumbing\"\n"
                + "      },\n"
                + "      \"price\": 45.0,\n"
                + "      \"price_unit\": \"/ visit\",\n"
                + "      \"provider_rating\": 4.9,\n"
                + "      \"provider_review_count\": 14,\n"
                + "      \"verification_status\": \"verified\",\n"
                + "      \"is_verified\": true,\n"
                + "      \"availability_summary\": \"Mon-Sat 08:00-18:00\",\n"
                + "      \"availability\": {\n"
                + "        \"is_accepting_bookings\": true,\n"
                + "        \"has_schedule\": true,\n"
                + "        \"available_day_count\": 6,\n"
                + "        \"is_unavailable_today\": false\n"
                + "      }\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        CustomerApiResponses.RecommendationsResponse response =
                gson.fromJson(json, CustomerApiResponses.RecommendationsResponse.class);

        assertNotNull(response);
        assertTrue(response.isSuccess());
        assertEquals(1, response.getRecommendations().size());

        ServiceRecommendation rec = response.getRecommendations().get(0);
        assertEquals(92.5, rec.getRecommendationScore(), 0.01);
        assertTrue(rec.getRecommendationReason().startsWith("Recommended because"));
        assertEquals("svc-1", rec.getServiceId());
        assertEquals("Emergency Pipe & Leak Repair", rec.getServiceTitle());
        assertEquals("Samuel K. Plumbing", rec.getProviderName());
        assertEquals("Plumbing", rec.getCategoryName());
        assertEquals(45.0, rec.getPrice(), 0.01);
        assertEquals("/ visit", rec.getPriceUnit());
        assertEquals(4.9, rec.getProviderRating(), 0.01);
        assertEquals(14, rec.getProviderReviewCount());
        assertTrue(rec.isVerified());
        assertNotNull(rec.getAvailability());
        assertTrue(rec.getAvailability().isAcceptingBookings());
        assertFalse(rec.getAvailability().isUnavailableToday());
    }

    @Test
    public void recommendationsResponse_handlesEmptyAndMissingListsSafely() {
        CustomerApiResponses.RecommendationsResponse empty =
                gson.fromJson("{\"success\":true}", CustomerApiResponses.RecommendationsResponse.class);

        assertNotNull(empty);
        assertTrue(empty.isSuccess());
        assertNotNull(empty.getRecommendations());
        assertTrue(empty.getRecommendations().isEmpty());
    }

    @Test
    public void formatPrice_neverInventsDollarSignWithoutUsdCurrency() {
        assertEquals("45.00 / visit", ServiceRecommendationAdapter.formatPrice(45.0, "/ visit", ""));
        assertEquals("45.00 / visit", ServiceRecommendationAdapter.formatPrice(45.0, "/ visit", null));
        assertEquals("ETB 45.00 / visit", ServiceRecommendationAdapter.formatPrice(45.0, "/ visit", "ETB"));
        assertEquals("$45.00 / visit", ServiceRecommendationAdapter.formatPrice(45.0, "/ visit", "USD"));
    }
}
