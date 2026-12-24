package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Request and response DTOs for Stage 3 messaging REST endpoints.
 */
public final class MessagingApiDtos {

    private MessagingApiDtos() {
    }

    public static class CreateConversationRequest {
        @SerializedName("customer_id")
        private final String customerId;

        @SerializedName("provider_id")
        private final String providerId;

        @SerializedName("booking_id")
        private final String bookingId;

        public CreateConversationRequest(String customerId, String providerId, String bookingId) {
            this.customerId = customerId;
            this.providerId = providerId;
            this.bookingId = bookingId;
        }
    }

    public static class SendMessageRequest {
        @SerializedName("message_text")
        private final String messageText;

        @SerializedName("message_type")
        private final String messageType;

        public SendMessageRequest(String messageText) {
            this.messageText = messageText;
            this.messageType = "text";
        }
    }

    public static class ConversationResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("conversation")
        private Conversation conversation;

        public boolean isSuccess() {
            return success;
        }

        public Conversation getConversation() {
            return conversation;
        }
    }

    public static class ConversationsResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("conversations")
        private List<Conversation> conversations;

        public boolean isSuccess() {
            return success;
        }

        public List<Conversation> getConversations() {
            return conversations != null ? conversations : Collections.emptyList();
        }
    }

    public static class MessagesResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("conversation")
        private Conversation conversation;

        @SerializedName("messages")
        private List<ChatMessage> messages;

        public boolean isSuccess() {
            return success;
        }

        public Conversation getConversation() {
            return conversation;
        }

        public List<ChatMessage> getMessages() {
            return messages != null ? messages : Collections.emptyList();
        }
    }

    public static class SendMessageResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("message")
        private ChatMessage message;

        public boolean isSuccess() {
            return success;
        }

        public ChatMessage getMessage() {
            return message;
        }
    }

    public static class UnreadCountResponse {
        @SerializedName("success")
        private boolean success;

        @SerializedName("unread_count")
        private int unreadCount;

        public boolean isSuccess() {
            return success;
        }

        public int getUnreadCount() {
            return Math.max(0, unreadCount);
        }
    }
}
