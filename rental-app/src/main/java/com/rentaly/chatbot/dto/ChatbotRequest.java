package com.rentaly.chatbot.dto;

/**
 * Request sent to the chatbot endpoint.
 */
public class ChatbotRequest {

    private String message;
    private String userEmail;

    public ChatbotRequest() {
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }
}
