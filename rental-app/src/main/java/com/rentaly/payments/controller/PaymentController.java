package com.rentaly.payments.controller;

import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.payments.dto.PaymentResponse;
import com.rentaly.payments.dto.PaymentSubmitRequest;
import com.rentaly.auth.entity.User;
import com.rentaly.payments.service.PaymentService;
import com.rentaly.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Simulated mock QR payment endpoints for authenticated customers.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final UserService userService;

    public PaymentController(PaymentService paymentService, UserService userService) {
        this.paymentService = paymentService;
        this.userService = userService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<PaymentResponse> initiate(
            @Valid @RequestBody BookingDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.initiatePayment(user, dto));
    }

    @PostMapping("/retry/{bookingId}")
    public ResponseEntity<PaymentResponse> retry(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.retryPayment(user, bookingId));
    }

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> get(
            @PathVariable Long paymentId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.getPaymentForUser(paymentId, user));
    }

    @PostMapping("/{paymentId}/submit")
    public ResponseEntity<PaymentResponse> submit(
            @PathVariable Long paymentId,
            @Valid @RequestBody PaymentSubmitRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.submitPayment(paymentId, user, request));
    }

    @PostMapping("/{paymentId}/cancel")
    public ResponseEntity<PaymentResponse> cancel(
            @PathVariable Long paymentId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.cancelPayment(paymentId, user));
    }

    @PostMapping("/{paymentId}/expire")
    public ResponseEntity<PaymentResponse> expire(
            @PathVariable Long paymentId,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return ResponseEntity.ok(paymentService.expirePayment(paymentId, user));
    }
}
