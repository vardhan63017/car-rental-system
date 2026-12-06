package com.rentaly.admin.controller;

import com.rentaly.cars.dto.CarDto;
import com.rentaly.bookings.dto.BookingResponse;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.payments.entity.Payment;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.payments.repository.PaymentRepository;
import com.rentaly.bookings.service.BookingService;
import com.rentaly.cars.service.CarService;
import com.rentaly.auth.service.UserService;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

/**
 * Admin APIs.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminController {

    private final CarService carService;
    private final BookingService bookingService;
    private final UserService userService;
    private final PaymentRepository paymentRepository;

    public AdminController(CarService carService,
                           BookingService bookingService,
                           UserService userService,
                           PaymentRepository paymentRepository) {
        this.carService = carService;
        this.bookingService = bookingService;
        this.userService = userService;
        this.paymentRepository = paymentRepository;
    }

    // ------------------------- Dashboard -------------------------

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalCars", carService.getAllCars().size());
        stats.put("availableCars", carService.getAvailableCars().size());
        stats.put("totalCustomers", userService.countCustomers());
        stats.put("totalBookings", bookingService.countAll());
        stats.put("pendingBookings", bookingService.countByStatus(BookingStatus.PENDING));
        stats.put("confirmedBookings", bookingService.countByStatus(BookingStatus.CONFIRMED));
        stats.put("completedBookings", bookingService.countByStatus(BookingStatus.COMPLETED));
        stats.put("cancelledBookings", bookingService.countByStatus(BookingStatus.CANCELLED));
        stats.put("revenue", bookingService.totalCompletedRevenue());
        return stats;
    }

    // ------------------------- Cars -------------------------

    @GetMapping("/cars")
    public List<com.rentaly.cars.entity.Car> cars() {
        return carService.getAllCars();
    }

    @PostMapping("/cars")
    public ResponseEntity<?> createCar(@Valid @RequestBody CarDto dto) {
        try {
            return ResponseEntity.ok(carService.create(dto));
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping("/cars/{id}")
    public ResponseEntity<?> getCar(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(carService.getById(id));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @PutMapping("/cars/{id}")
    public ResponseEntity<?> updateCar(@PathVariable Long id, @Valid @RequestBody CarDto dto) {
        try {
            return ResponseEntity.ok(carService.update(id, dto));
        } catch (BusinessException | ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @DeleteMapping("/cars/{id}")
    public ResponseEntity<?> deleteCar(@PathVariable Long id) {
        try {
            carService.delete(id);
            return ResponseEntity.ok("Car deleted.");
        } catch (BusinessException | ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    // ------------------------- Bookings -------------------------

    @GetMapping("/bookings")
    public List<BookingResponse> bookings() {
        return bookingService.getAllBookings().stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @PostMapping("/bookings/{id}/confirm")
    public ResponseEntity<?> confirm(@PathVariable Long id) {
        return action(() -> bookingService.confirmBooking(id), "Booking confirmed.");
    }

    @PostMapping("/bookings/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable Long id) {
        return action(() -> bookingService.rejectBooking(id), "Booking rejected.");
    }

    @PostMapping("/bookings/{id}/complete")
    public ResponseEntity<?> complete(@PathVariable Long id) {
        return action(() -> bookingService.completeBooking(id), "Booking marked completed.");
    }

    private ResponseEntity<?> action(Runnable run, String success) {
        try {
            run.run();
            return ResponseEntity.ok(success);
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    // ------------------------- Customers -------------------------

    @GetMapping("/customers")
    public List<User> customers() {
        return userService.getAllCustomers();
    }

    @GetMapping("/customers/{id}/driving-license")
    public ResponseEntity<?> getDrivingLicense(@PathVariable Long id) {
        try {
            User user = userService.findById(id);
            if (user.getDrivingLicensePath() == null) {
                return ResponseEntity.badRequest().body("No driving license uploaded.");
            }
            return ResponseEntity.ok()
                    .header("Content-Disposition", "inline; filename=\"" + user.getDrivingLicensePath() + "\"")
                    .body(userService.loadDrivingLicense(user.getDrivingLicensePath()));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body("Error loading driving license.");
        }
    }

    @PostMapping("/customers/{id}/verify-driving-license")
    public ResponseEntity<?> verifyDrivingLicense(@PathVariable Long id) {
        try {
            userService.verifyDrivingLicense(id);
            return ResponseEntity.ok("Driving license verified.");
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    @GetMapping("/customers/{id}/bookings")
    public List<BookingResponse> customerBookings(@PathVariable Long id) {
        User user = userService.findById(id);
        return bookingService.getBookingsForUser(user).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @GetMapping("/revenue")
    public BigDecimal revenue() {
        return bookingService.totalCompletedRevenue();
    }

    private BookingResponse toResponse(com.rentaly.bookings.entity.Booking b) {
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
        Payment payment = paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(b.getId())
                .orElse(null);
        if (payment != null) {
            r.setPaymentId(payment.getId());
            r.setPaymentStatus(payment.getPaymentStatus().name());
            r.setTransactionId(payment.getTransactionId());
            r.setUpiReferenceId(payment.getUpiReferenceId());
        }
        r.setCreatedAt(b.getCreatedAt());
        return r;
    }
}
