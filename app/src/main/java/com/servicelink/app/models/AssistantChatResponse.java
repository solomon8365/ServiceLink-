package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Response DTO for POST /api/assistant/chat.
 */
public class AssistantChatResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("message")
    private String message;

    @SerializedName("needs_clarification")
    private boolean needsClarification;

    @SerializedName("intent")
    private ParsedIntent intent;

    @SerializedName("recommendations")
    private List<ServiceRecommendation> recommendations;

    @SerializedName("suggestions")
    private List<String> suggestions;

    @SerializedName("conversation_id")
    private String conversationId;

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message != null ? message : "";
    }

    public boolean isNeedsClarification() {
        return needsClarification;
    }

    public ParsedIntent getIntent() {
        return intent;
    }

    public List<ServiceRecommendation> getRecommendations() {
        return recommendations != null ? recommendations : Collections.emptyList();
    }

    public List<String> getSuggestions() {
        return suggestions != null ? suggestions : Collections.emptyList();
    }

    public String getConversationId() {
        return conversationId != null ? conversationId : "";
    }

    public static class ParsedIntent {
        @SerializedName("category")
        private String category;

        @SerializedName("categoryId")
        private String categoryId;

        @SerializedName("location")
        private String location;

        @SerializedName("minPrice")
        private Double minPrice;

        @SerializedName("maxPrice")
        private Double maxPrice;

        @SerializedName("currency")
        private String currency;

        @SerializedName("requestedDate")
        private String requestedDate;

        public String getCategory() {
            return category != null ? category : "";
        }

        public String getCategoryId() {
            return categoryId != null ? categoryId : "";
        }

        public String getLocation() {
            return location != null ? location : "";
        }

        public Double getMinPrice() {
            return minPrice;
        }

        public Double getMaxPrice() {
            return maxPrice;
        }

        public String getCurrency() {
            return currency != null ? currency : "";
        }

        public String getRequestedDate() {
            return requestedDate != null ? requestedDate : "";
        }
    }
}
