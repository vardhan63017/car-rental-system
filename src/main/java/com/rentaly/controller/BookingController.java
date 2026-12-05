package com.rentaly.controller;

import com.rentaly.dto.BookingDto;
import com.rentaly.entity.BookingStatus;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.service.BookingService;
import com.rentaly.service.CarService;
import com.rentaly.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Customer area: dashboard, my bookings, profile and booking actions.
 * All /user/** URLs require ROLE_USER (see SecurityConfig).
 */
@Controller
public class BookingController {

    private final BookingService bookingService;
    private final CarService carService;
    private final UserService userService;

    public BookingController(BookingService bookingService,
                            CarService carService,
                            UserService userService) {
        this.bookingService = bookingService;
        this.carService = carService;
        this.userService = userService;
    }

    // ------------------------- Dashboard -------------------------

    @GetMapping("/user/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        User user = currentUser(authentication);
        model.addAttribute("user", user);
        model.addAttribute("availableCars", carService.getAvailableCars().stream().limit(6).toList());
        model.addAttribute("myBookings", bookingService.countForUser(user));
        model.addAttribute("pendingBookings", bookingService.countForUserByStatus(user, BookingStatus.PENDING));
        model.addAttribute("confirmedBookings", bookingService.countForUserByStatus(user, BookingStatus.CONFIRMED));
        return "user/dashboard";
    }

    @GetMapping("/user/bookings")
    public String myBookings(Authentication authentication, Model model) {
        User user = currentUser(authentication);
        model.addAttribute("bookings", bookingService.getBookingsForUser(user));
        return "user/my-bookings";
    }

    @GetMapping("/user/profile")
    public String profile(Authentication authentication, Model model) {
        model.addAttribute("user", currentUser(authentication));
        return "user/profile";
    }

    // ------------------------- Booking actions -------------------------

    @PostMapping("/bookings")
    public String createBooking(@Valid @ModelAttribute("bookingDto") BookingDto dto,
                                BindingResult bindingResult,
                                Authentication authentication,
                                Model model,
                                RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            if (dto.getCarId() != null) {
                model.addAttribute("car", carService.getById(dto.getCarId()));
                return "user/car-details";
            }
            return "redirect:/cars";
        }

        User user = currentUser(authentication);
        try {
            bookingService.createBooking(user, dto);
            redirectAttributes.addFlashAttribute("success",
                    "Your booking request has been submitted and is pending approval.");
            return "redirect:/user/bookings";
        } catch (BusinessException ex) {
            model.addAttribute("car", carService.getById(dto.getCarId()));
            model.addAttribute("error", ex.getMessage());
            return "user/car-details";
        }
    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancelBooking(@PathVariable Long id,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        User user = currentUser(authentication);
        try {
            bookingService.cancelBooking(id, user);
            redirectAttributes.addFlashAttribute("success", "Booking cancelled.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/user/bookings";
    }

    private User currentUser(Authentication authentication) {
        return userService.findByEmail(authentication.getName());
    }
}
