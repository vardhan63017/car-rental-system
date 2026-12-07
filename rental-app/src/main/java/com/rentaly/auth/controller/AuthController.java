package com.rentaly.auth.controller;

import com.rentaly.auth.dto.AuthResponse;
import com.rentaly.auth.dto.RegistrationDto;
import com.rentaly.auth.dto.UserProfileDto;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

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

    /**
     * JSON registration (no driving-license upload). Kept for API clients and
     * tests; the web form uses the multipart variant below.
     */
    @PostMapping(value = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> registerJson(@Valid @RequestBody RegistrationDto dto) {
        return doRegister(dto, null);
    }

    /**
     * Multipart registration used by the web form so the driving license can
     * be uploaded together with the account details.
     */
    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> register(
            @RequestParam("fullName") String fullName,
            @RequestParam("email") String email,
            @RequestParam("phone") String phone,
            @RequestParam("password") String password,
            @RequestParam("confirmPassword") String confirmPassword,
            @RequestParam(value = "drivingLicense", required = false) MultipartFile drivingLicense
    ) {
        RegistrationDto dto = new RegistrationDto();
        dto.setFullName(fullName);
        dto.setEmail(email);
        dto.setPhone(phone);
        dto.setPassword(password);
        dto.setConfirmPassword(confirmPassword);
        return doRegister(dto, drivingLicense);
    }

    private ResponseEntity<?> doRegister(RegistrationDto dto, MultipartFile drivingLicense) {
        try {
            User user = userService.register(dto, drivingLicense);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new AuthResponse("Registration successful. Please log in.", null));
        } catch (BusinessException | IOException ex) {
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