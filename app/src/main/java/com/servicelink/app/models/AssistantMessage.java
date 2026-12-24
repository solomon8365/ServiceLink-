package com.servicelink.app.models;

import java.util.Collections;
import java.util.List;

/**
 * Local UI model representing a single message in the Service Assistant conversation.
 */
public class AssistantMessage {

    public static final int TYPE_USER = 1;
    public static final int TYPE_ASSISTANT = 2;

    private final int type;
    private final String text;
    private final List<ServiceRecommendation> recommendations;
    private final List<String> suggestions;

    public AssistantMessage(
            int type,
            String text,
            List<ServiceRecommendation> recommendations,
            List<String> suggestions
    ) {
        this.type = type;
        this.text = text != null ? text : "";
        this.recommendations = recommendations != null ? recommendations : Collections.emptyList();
        this.suggestions = suggestions != null ? suggestions : Collections.emptyList();
    }

    public static AssistantMessage user(String text) {
        return new AssistantMessage(TYPE_USER, text, null, null);
    }

    public static AssistantMessage assistant(
            String text,
            List<ServiceRecommendation> recommendations,
            List<String> suggestions
    ) {
        return new AssistantMessage(TYPE_ASSISTANT, text, recommendations, suggestions);
    }

    public int getType() {
        return type;
    }

    public String getText() {
        return text;
    }

    public List<ServiceRecommendation> getRecommendations() {
        return recommendations;
    }

    public List<String> getSuggestions() {
        return suggestions;
    }
}
