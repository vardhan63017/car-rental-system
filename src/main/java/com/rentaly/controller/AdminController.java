package com.rentaly.controller;

import com.rentaly.dto.CarDto;
import com.rentaly.entity.BookingStatus;
import com.rentaly.exception.BusinessException;
import com.rentaly.service.BookingService;
import com.rentaly.service.CarService;
import com.rentaly.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Admin area: dashboard, car management, booking management, customers.
 * Only users with ROLE_ADMIN can reach /admin/** (see SecurityConfig).
 */
@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final CarService carService;
    private final BookingService bookingService;
    private final UserService userService;

    public AdminController(CarService carService,
                           BookingService bookingService,
                           UserService userService) {
        this.carService = carService;
        this.bookingService = bookingService;
        this.userService = userService;
    }

    // ------------------------- Dashboard -------------------------

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("totalCars", carService.getAllCars().size());
        model.addAttribute("availableCars", carService.getAvailableCars().size());
        model.addAttribute("totalCustomers", userService.countCustomers());
        model.addAttribute("totalBookings", bookingService.countAll());
        model.addAttribute("pendingBookings", bookingService.countByStatus(BookingStatus.PENDING));
        model.addAttribute("confirmedBookings", bookingService.countByStatus(BookingStatus.CONFIRMED));
        model.addAttribute("completedBookings", bookingService.countByStatus(BookingStatus.COMPLETED));
        return "admin/dashboard";
    }

    // ------------------------- Cars -------------------------

    @GetMapping("/cars")
    public String cars(Model model) {
        model.addAttribute("cars", carService.getAllCars());
        return "admin/cars";
    }

    @GetMapping("/cars/new")
    public String newCarForm(Model model) {
        model.addAttribute("carDto", new CarDto());
        addCarOptions(model);
        return "admin/add-car";
    }

    @PostMapping("/cars")
    public String createCar(@Valid @ModelAttribute("carDto") CarDto carDto,
                            BindingResult bindingResult,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            addCarOptions(model);
            return "admin/add-car";
        }
        try {
            carService.create(carDto);
            redirectAttributes.addFlashAttribute("success", "Car added successfully.");
            return "redirect:/admin/cars";
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            addCarOptions(model);
            return "admin/add-car";
        }
    }

    @GetMapping("/cars/{id}/edit")
    public String editCarForm(@PathVariable Long id, Model model) {
        model.addAttribute("carDto", carService.toDto(carService.getById(id)));
        addCarOptions(model);
        return "admin/edit-car";
    }

    @PostMapping("/cars/{id}")
    public String updateCar(@PathVariable Long id,
                            @Valid @ModelAttribute("carDto") CarDto carDto,
                            BindingResult bindingResult,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            addCarOptions(model);
            return "admin/edit-car";
        }
        try {
            carService.update(id, carDto);
            redirectAttributes.addFlashAttribute("success", "Car updated successfully.");
            return "redirect:/admin/cars";
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            addCarOptions(model);
            return "admin/edit-car";
        }
    }

    @PostMapping("/cars/{id}/delete")
    public String deleteCar(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            carService.delete(id);
            redirectAttributes.addFlashAttribute("success", "Car deleted successfully.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/cars";
    }

    // ------------------------- Bookings -------------------------

    @GetMapping("/bookings")
    public String bookings(Model model) {
        model.addAttribute("bookings", bookingService.getAllBookings());
        return "admin/bookings";
    }

    @PostMapping("/bookings/{id}/confirm")
    public String confirmBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        return runBookingAction(id, redirectAttributes,
                () -> bookingService.confirmBooking(id), "Booking confirmed.");
    }

    @PostMapping("/bookings/{id}/reject")
    public String rejectBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        return runBookingAction(id, redirectAttributes,
                () -> bookingService.rejectBooking(id), "Booking rejected.");
    }

    @PostMapping("/bookings/{id}/complete")
    public String completeBooking(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        return runBookingAction(id, redirectAttributes,
                () -> bookingService.completeBooking(id), "Booking marked as completed.");
    }

    private String runBookingAction(Long id, RedirectAttributes redirectAttributes,
                                    Runnable action, String successMessage) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("success", successMessage);
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/bookings";
    }

    // ------------------------- Customers -------------------------

    @GetMapping("/customers")
    public String customers(Model model) {
        model.addAttribute("customers", userService.getAllCustomers());
        return "admin/customers";
    }

    private void addCarOptions(Model model) {
        model.addAttribute("fuelTypes", List.of("Petrol", "Diesel", "Electric", "Hybrid", "CNG"));
        model.addAttribute("transmissions", List.of("Automatic", "Manual"));
    }
}
