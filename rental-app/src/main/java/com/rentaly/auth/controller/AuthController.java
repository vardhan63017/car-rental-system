package com.rentaly.auth.controller;

import com.rentaly.auth.dto.AuthResponse;
import com.rentaly.auth.dto.OtpVerifyRequest;
import com.rentaly.auth.dto.EmailVerificationRequest;
import com.rentaly.auth.dto.RegistrationDto;
import com.rentaly.auth.dto.ResendOtpRequest;
import com.rentaly.auth.dto.UserProfileDto;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.service.EmailVerificationService;
import com.rentaly.auth.service.UserService;
import com.rentaly.shared.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Authentication APIs (registration + current user).
 * Login/logout are handled directly by Spring Security form login at
 * /api/auth/login and /api/auth/logout.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final EmailVerificationService emailVerificationService;

    public AuthController(UserService userService, EmailVerificationService emailVerificationService) {
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
    }

    @PostMapping("/email-verification/send")
    public ResponseEntity<AuthResponse> sendEmailVerification(
            @Valid @RequestBody EmailVerificationRequest request
    ) {
        emailVerificationService.sendCode(request.getEmail());
        return ResponseEntity.ok(new AuthResponse(
                "Mail server accepted the verification request. Enter the code to confirm inbox access.", null));
    }

    @PostMapping("/email-verification/verify")
    public ResponseEntity<AuthResponse> verifyEmail(
            @Valid @RequestBody EmailVerificationRequest request
    ) {
        emailVerificationService.verifyCode(request.getEmail(), request.getCode());
        return ResponseEntity.ok(new AuthResponse("Email verified. You can create your account.", null));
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
                    .body(new AuthResponse(
                            "Registration successful. Please log in.", userService.toProfile(user)));
        } catch (BusinessException | IOException ex) {
            return ResponseEntity.badRequest().body(new AuthResponse(ex.getMessage(), null));
        }
    }

    /**
     * Compatibility endpoint for clients using the earlier pending-registration
     * flow. The current web form verifies the email before calling /register.
     */
    @PostMapping(value = "/register/pending", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> registerPendingJson(@Valid @RequestBody RegistrationDto dto) {
        return startPendingRegistration(dto, null);
    }

    @PostMapping(value = "/register/pending", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> registerPending(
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
        return startPendingRegistration(dto, drivingLicense);
    }

    private ResponseEntity<?> startPendingRegistration(RegistrationDto dto, MultipartFile drivingLicense) {
        try {
            userService.initiateRegistration(dto, drivingLicense);
            String email = dto.getEmail() == null ? "" : dto.getEmail().trim().toLowerCase();
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(new AuthResponse("We sent a 6-digit verification code to " + email + ".", null));
        } catch (BusinessException | IOException ex) {
            return ResponseEntity.badRequest().body(new AuthResponse(ex.getMessage(), null));
        }
    }

    /**
     * Confirms the email OTP and only then creates the real user account.
     */
    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody OtpVerifyRequest request,
                                       HttpServletRequest httpRequest) {
        try {
            User user = userService.verifyRegistrationOtp(request.getEmail(), request.getOtp());
            signIn(user, httpRequest);
            return ResponseEntity.ok(new AuthResponse(
                    "Email verified successfully. Your account has been created.",
                    userService.toProfile(user)));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(new AuthResponse(ex.getMessage(), null));
        }
    }

    /**
     * Starts an authenticated session right after OTP verification so the
     * customer can continue into the app without typing their password again.
     */
    private void signIn(User user, HttpServletRequest request) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        user.getEmail(),
                        null,
                        List.of(new SimpleGrantedAuthority(user.getRole().authority())));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        request.getSession(true).setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    }

    /**
     * Sends a fresh OTP to a pending registration.
     */
    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        try {
            userService.resendRegistrationOtp(request.getEmail());
            return ResponseEntity.ok(new AuthResponse(
                    "A new verification code has been sent to your email.", null));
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