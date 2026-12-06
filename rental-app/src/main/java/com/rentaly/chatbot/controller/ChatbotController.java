package com.rentaly.chatbot.controller;

import com.rentaly.chatbot.dto.ChatbotRequest;
import com.rentaly.chatbot.dto.ChatbotResponse;
import com.rentaly.chatbot.service.ChatbotService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

/**
 * Rule-based chatbot backed by live database queries.
 */
@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final ChatbotService chatbotService;

    public ChatbotController(ChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping("/message")
    public ChatbotResponse message(@Valid @RequestBody ChatbotRequest request,
                                   @AuthenticationPrincipal UserDetails userDetails) {
        String userEmail = (userDetails == null) ? null : userDetails.getUsername();
        // Let the authenticated user's own email take precedence for privacy.
        if (userEmail != null) {
            request.setUserEmail(userEmail);
        }
        return chatbotService.handle(request);
    }
}
