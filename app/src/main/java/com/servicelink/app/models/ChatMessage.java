package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

/**
 * Single persisted chat message in a customer-provider conversation.
 */
public class ChatMessage implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("conversation_id")
    private String conversationId;

    @SerializedName("sender_id")
    private String senderId;

    @SerializedName("sender_name")
    private String senderName;

    @SerializedName("message_text")
    private String messageText;

    @SerializedName("message_type")
    private String messageType;

    @SerializedName("is_read")
    private boolean read;

    @SerializedName("created_at")
    private String createdAt;

    public String getId() {
        return id != null ? id : "";
    }

    public String getConversationId() {
        return conversationId != null ? conversationId : "";
    }

    public String getSenderId() {
        return senderId != null ? senderId : "";
    }

    public String getSenderName() {
        return senderName != null ? senderName : "";
    }

    public String getMessageText() {
        return messageText != null ? messageText : "";
    }

    public String getMessageType() {
        return messageType != null ? messageType : "text";
    }

    public boolean isRead() {
        return read;
    }

    public String getCreatedAt() {
        return createdAt != null ? createdAt : "";
    }
}
