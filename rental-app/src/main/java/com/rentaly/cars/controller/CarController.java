package com.rentaly.cars.controller;

import com.rentaly.cars.dto.CarImageDto;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.service.CarService;
import com.rentaly.payments.service.PaymentService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public car browsing APIs.
 */
@RestController
@RequestMapping("/api/cars")
public class CarController {

    private final CarService carService;
    private final BookingRepository bookingRepository;
    private final PaymentService paymentService;

    public CarController(CarService carService,
                         BookingRepository bookingRepository,
                         PaymentService paymentService) {
        this.carService = carService;
        this.bookingRepository = bookingRepository;
        this.paymentService = paymentService;
    }

    @GetMapping
    public List<Car> search(@RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String fuelType,
                            @RequestParam(required = false) BigDecimal maxPrice) {
        return carService.search(keyword, fuelType, maxPrice);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Car> details(@PathVariable Long id) {
        return ResponseEntity.ok(carService.getById(id));
    }

    @GetMapping("/{id}/images")
    public List<CarImageDto> images(@PathVariable Long id) {
        return carService.getImagesForCar(id);
    }

    @GetMapping("/{id}/recommendations")
    public List<Car> recommendations(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime pickupDatetime,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime returnDatetime) {
        return carService.getRecommendations(id, pickupDatetime, returnDatetime);
    }

    @GetMapping("/available")
    public List<Car> available() {
        return carService.getAvailableCars();
    }

    /**
     * Occupied time slots for a car (PENDING + CONFIRMED).
     * Returns only start/end times so the calendar can show red/partial days
     * without exposing any customer information.
     */
    @GetMapping("/{id}/booked-slots")
    public List<Map<String, Object>> bookedSlots(@PathVariable Long id) {
        paymentService.expireOverdueSessions();
        List<Booking> bookings = bookingRepository.findByCarIdAndBookingStatusIn(
                id, List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED));
        return bookings.stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("start", b.getPickupDatetime());
            m.put("end", b.getReturnDatetime());
            return m;
        }).collect(Collectors.toList());
    }
}
