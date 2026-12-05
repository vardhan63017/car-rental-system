package com.rentaly.controller;

import com.rentaly.dto.BookingDto;
import com.rentaly.dto.BookingResponse;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.exception.ResourceNotFoundException;
import com.rentaly.service.BookingService;
import com.rentaly.service.UserService;
import java.util.List;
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

    public BookingController(BookingService bookingService, UserService userService) {
        this.bookingService = bookingService;
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody BookingDto dto,
                                    @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        try {
            return ResponseEntity.ok(toResponse(bookingService.createBooking(user, dto)));
        } catch (BusinessException | ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping
    public List<BookingResponse> myBookings(@AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        return bookingService.getBookingsForUser(user).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        try {
            return ResponseEntity.ok(toResponse(bookingService.getBookingForUser(id, user)));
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

    private BookingResponse toResponse(com.rentaly.entity.Booking b) {
        BookingResponse r = new BookingResponse();
        r.setId(b.getId());
        r.setCarId(b.getCar().getId());
        r.setCarName(b.getCar().getCarName());
        r.setCarBrand(b.getCar().getBrand());
        r.setCarModel(b.getCar().getModel());
        r.setUserEmail(b.getUser().getEmail());
        r.setPickupDatetime(b.getPickupDatetime());
        r.setReturnDatetime(b.getReturnDatetime());
        r.setTotalHours(b.getTotalHours());
        r.setBillableHours(b.getBillableHours());
        r.setPricePerHourSnapshot(b.getPricePerHourSnapshot());
        r.setTotalPrice(b.getTotalPrice());
        r.setBookingStatus(b.getBookingStatus().name());
        r.setCreatedAt(b.getCreatedAt());
        return r;
    }
}
