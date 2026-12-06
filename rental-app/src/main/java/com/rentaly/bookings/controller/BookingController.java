package com.rentaly.bookings.controller;

import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.bookings.dto.BookingResponse;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.payments.entity.Payment;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.payments.repository.PaymentRepository;
import com.rentaly.bookings.service.BookingService;
import com.rentaly.payments.service.PaymentService;
import com.rentaly.auth.service.UserService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

/**
 * Customer booking APIs.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final UserService userService;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;

    public BookingController(BookingService bookingService,
                             UserService userService,
                             PaymentRepository paymentRepository,
                             PaymentService paymentService) {
        this.bookingService = bookingService;
        this.userService = userService;
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody BookingDto dto,
                                    @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        try {
            return ResponseEntity.ok(toResponse(bookingService.createBooking(user, dto), null));
        } catch (BusinessException | ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping
    public List<BookingResponse> myBookings(@AuthenticationPrincipal UserDetails userDetails) {
        paymentService.expireOverdueSessions();
        User user = userService.findByEmail(userDetails.getUsername());
        List<Booking> bookings = bookingService.getBookingsForUser(user);
        Map<Long, Payment> latestByBooking = latestPayments(bookings);
        return bookings.stream()
                .map(b -> toResponse(b, latestByBooking.get(b.getId())))
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        paymentService.expireOverdueSessions();
        User user = userService.findByEmail(userDetails.getUsername());
        try {
            Booking b = bookingService.getBookingForUser(id, user);
            Payment p = paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(b.getId()).orElse(null);
            return ResponseEntity.ok(toResponse(b, p));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        try {
            bookingService.cancelBooking(id, user);
            return ResponseEntity.ok("Booking cancelled.");
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    private Map<Long, Payment> latestPayments(List<Booking> bookings) {
        Map<Long, Payment> map = new HashMap<>();
        if (bookings.isEmpty()) {
            return map;
        }
        List<Long> ids = bookings.stream().map(Booking::getId).toList();
        for (Payment p : paymentRepository.findByBookingIdInOrderByCreatedAtDesc(ids)) {
            map.putIfAbsent(p.getBooking().getId(), p);
        }
        return map;
    }

    private BookingResponse toResponse(Booking b, Payment p) {
        BookingResponse r = new BookingResponse();
        r.setId(b.getId());
        r.setCarId(b.getCar().getId());
        r.setCarName(b.getCar().getCarName());
        r.setCarBrand(b.getCar().getBrand());
        r.setCarModel(b.getCar().getModel());
        r.setCarImageUrl(b.getCar().getImageUrl());
        r.setUserEmail(b.getUser().getEmail());
        r.setPickupDatetime(b.getPickupDatetime());
        r.setReturnDatetime(b.getReturnDatetime());
        r.setTotalHours(b.getTotalHours());
        r.setBillableHours(b.getBillableHours());
        r.setPricePerHourSnapshot(b.getPricePerHourSnapshot());
        r.setTotalPrice(b.getTotalPrice());
        r.setBookingStatus(b.getBookingStatus().name());
        if (p != null) {
            r.setPaymentId(p.getId());
            r.setPaymentStatus(p.getPaymentStatus().name());
            r.setTransactionId(p.getTransactionId());
            r.setUpiReferenceId(p.getUpiReferenceId());
        }
        r.setCreatedAt(b.getCreatedAt());
        return r;
    }
}
