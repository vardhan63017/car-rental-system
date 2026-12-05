package com.rentaly.controller;

import com.rentaly.dto.BookingDto;
import com.rentaly.entity.Car;
import com.rentaly.service.BookingService;
import com.rentaly.service.CarService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;

import java.math.BigDecimal;
import java.util.List;

/**
 * Public car browsing: list + details pages.
 */
@Controller
@RequestMapping("/cars")
public class CarController {

    private static final List<String> FUEL_TYPES =
            List.of("Petrol", "Diesel", "Electric", "Hybrid", "CNG");

    private final CarService carService;

    public CarController(CarService carService) {
        this.carService = carService;
    }

    @GetMapping
    public String browse(@RequestParam(required = false) String keyword,
                         @RequestParam(required = false) String fuelType,
                         @RequestParam(required = false) BigDecimal maxPrice,
                         Model model) {
        model.addAttribute("cars", carService.search(keyword, fuelType, maxPrice));
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedFuelType", fuelType);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("fuelTypes", FUEL_TYPES);
        return "user/cars";
    }

    @GetMapping("/{id}")
    public String details(@PathVariable Long id, Model model) {
        Car car = carService.getById(id);
        model.addAttribute("car", car);
        if (!model.containsAttribute("bookingDto")) {
            BookingDto dto = new BookingDto();
            dto.setCarId(id);
            model.addAttribute("bookingDto", dto);
        }
        return "user/car-details";
    }
}
