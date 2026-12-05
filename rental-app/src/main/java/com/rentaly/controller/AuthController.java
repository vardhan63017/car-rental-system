package com.rentaly.controller;

import com.rentaly.dto.AuthResponse;
import com.rentaly.dto.RegistrationDto;
import com.rentaly.dto.UserProfileDto;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication APIs (registration + current user).
 * Login/logout are handled directly by Spring Security form login at
 * /api/auth/login and /api/auth/logout.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegistrationDto dto) {
        try {
            userService.register(dto);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new AuthResponse("Registration successful. Please log in.", null));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(new AuthResponse(ex.getMessage(), null));
        }
    }

    @GetMapping("/user")
    public ResponseEntity<UserProfileDto> currentUser(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(userService.findProfileByEmail(userDetails.getUsername()));
    }
}
