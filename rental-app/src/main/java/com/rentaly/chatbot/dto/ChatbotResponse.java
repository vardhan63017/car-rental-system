package com.rentaly.chatbot.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Response returned by the chatbot endpoint.
 *
 * <p>{@code reply} is the assistant's message. {@code suggestions} optionally
 * contains short follow-up prompts the UI can show as one-click chips; it is
 * never {@code null} so the client can render it directly.</p>
 */
public class ChatbotResponse {

    private String reply;
    private List<String> suggestions = new ArrayList<>();

    public ChatbotResponse() {
    }

    public ChatbotResponse(String reply) {
        this.reply = reply;
    }

    public ChatbotResponse(String reply, List<String> suggestions) {
        this.reply = reply;
        if (suggestions != null) {
            this.suggestions = new ArrayList<>(suggestions);
        }
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public List<String> getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(List<String> suggestions) {
        this.suggestions = suggestions == null ? new ArrayList<>() : new ArrayList<>(suggestions);
    }
}
