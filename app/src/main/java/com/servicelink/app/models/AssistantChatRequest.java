package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

/**
 * Request body for POST /api/assistant/chat.
 */
public class AssistantChatRequest {

    @SerializedName("message")
    private final String message;

    @SerializedName("conversation_id")
    private final String conversationId;

    @SerializedName("reset_context")
    private final boolean resetContext;

    public AssistantChatRequest(String message, String conversationId, boolean resetContext) {
        this.message = message;
        this.conversationId = conversationId;
        this.resetContext = resetContext;
    }

    public String getMessage() {
        return message;
    }

    public String getConversationId() {
        return conversationId;
    }

    public boolean isResetContext() {
        return resetContext;
    }
}
