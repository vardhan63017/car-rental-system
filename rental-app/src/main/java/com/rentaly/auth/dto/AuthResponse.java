package com.rentaly.auth.dto;

/**
 * Simple message + optional user payload returned by auth endpoints.
 */
public class AuthResponse {

    private String message;
    private UserProfileDto user;

    public AuthResponse() {
    }

    public AuthResponse(String message, UserProfileDto user) {
        this.message = message;
        this.user = user;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public UserProfileDto getUser() {
        return user;
    }

    public void setUser(UserProfileDto user) {
        this.user = user;
    }
}
