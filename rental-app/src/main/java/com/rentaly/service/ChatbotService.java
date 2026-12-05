package com.rentaly.service;

import com.rentaly.dto.ChatbotRequest;
import com.rentaly.dto.ChatbotResponse;
import com.rentaly.entity.Booking;
import com.rentaly.entity.BookingStatus;
import com.rentaly.entity.Car;
import com.rentaly.entity.User;
import com.rentaly.repository.BookingRepository;
import com.rentaly.repository.CarRepository;
import com.rentaly.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lightweight, rule-based conversational assistant.
 * All answers come from live database queries via CarRepository,
 * BookingRepository and UserRepository — no predefined fake answers.
 */
@Service
@Transactional(readOnly = true)
public class ChatbotService {

    private static final String NOT_UNDERSTOOD =
            "I couldn't understand that request. You can ask me about car "
            + "availability, hourly prices or bookings.";
    private static final String CAR_NOT_FOUND =
            "I couldn't find that car in our system. Please check the car name.";

    private final CarRepository carRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    public ChatbotService(CarRepository carRepository,
                          BookingRepository bookingRepository,
                          UserRepository userRepository) {
        this.carRepository = carRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
    }

    public ChatbotResponse handle(ChatbotRequest request) {
        String message = request.getMessage();
        if (message == null || message.isBlank()) {
            return new ChatbotResponse("Please type a question.");
        }
        String lower = message.toLowerCase(Locale.ROOT).trim();

        String userEmail = request.getUserEmail();

        // ---- How many cars are available? ----
        if (matches(lower, "how many cars", "cars available", "number of cars")) {
            long count = carRepository.findByActiveTrue().size();
            return new ChatbotResponse("There are currently " + count + " car(s) available for rent.");
        }

        // ---- Which cars cost less than X per hour? ----
        if (lower.contains("per hour") && (lower.contains("less than")
                || lower.contains("under") || lower.contains("below"))) {
            BigDecimal threshold = extractPrice(lower);
            if (threshold != null) {
                List<Car> cheap = carRepository.findByActiveTrue().stream()
                        .filter(c -> c.getPricePerHour() != null
                                && c.getPricePerHour().compareTo(threshold) <= 0)
                        .toList();
                if (cheap.isEmpty()) {
                    return new ChatbotResponse("No cars are available under ₹" + threshold + " per hour.");
                }
                String list = cheap.stream()
                        .map(c -> c.getCarName() + " (" + c.getBrand() + ") — ₹" + c.getPricePerHour() + "/hr")
                        .reduce((a, b) -> a + "; " + b).orElse("");
                return new ChatbotResponse("Cars under ₹" + threshold + " per hour: " + list + ".");
            }
        }

        // ---- Hourly price of a specific car ----
        if (lower.contains("price") || lower.contains("cost") || lower.contains("per hour")) {
            Car car = findCarByName(message);
            if (car != null) {
                return new ChatbotResponse("The " + car.getCarName() + " (" + car.getBrand() + ")"
                        + " costs ₹" + car.getPricePerHour() + " per hour.");
            }
        }

        // ---- Cars with a given transmission ----
        if (lower.contains("automatic")) {
            return listByTransmission("Automatic");
        }
        if (lower.contains("manual")) {
            return listByTransmission("Manual");
        }

        // ---- Availability of a specific car ----
        if (lower.contains("available")) {
            Car car = findCarByName(message);
            if (car == null) {
                return new ChatbotResponse(CAR_NOT_FOUND);
            }
            if (!car.isActive()) {
                return new ChatbotResponse("The " + car.getCarName() + " (" + car.getBrand() + ")"
                        + " is currently not available for booking.");
            }
            // If specific date/time mentioned, attempt to parse and check overlap.
            if (lower.contains("tomorrow") || lower.contains("today")
                    || lower.contains("am") || lower.contains("pm")) {
                return checkAvailability(car, message, userEmail);
            }
            return new ChatbotResponse("The " + car.getCarName() + " (" + car.getBrand() + ")"
                    + " is generally available. Please pick your pickup/return time on the booking page "
                    + "to confirm a specific slot.");
        }

        // ---- How to book ----
        if (lower.contains("how do i book") || lower.contains("how to book")
                || lower.contains("book a car")) {
            return new ChatbotResponse("Browse the cars, pick one, choose your pickup and return "
                    + "date/time, then submit the booking. It starts as PENDING and an admin will confirm it.");
        }

        // ---- My bookings / pending / status (authenticated only) ----
        if ((lower.contains("my booking") || lower.contains("my bookings")
                || lower.contains("pending") || lower.contains("status"))
                && userEmail != null) {
            User user = userRepository.findByEmail(userEmail).orElse(null);
            if (user == null) {
                return new ChatbotResponse("I couldn't find your account. Please log in again.");
            }
            List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            if (bookings.isEmpty()) {
                return new ChatbotResponse("You don't have any bookings yet.");
            }
            StringBuilder sb = new StringBuilder("Your recent bookings: ");
            for (int i = 0; i < Math.min(bookings.size(), 3); i++) {
                Booking b = bookings.get(i);
                sb.append(b.getCar().getCarName()).append(" (").append(b.getBookingStatus()).append(")");
                if (i < Math.min(bookings.size(), 3) - 1) {
                    sb.append("; ");
                }
            }
            return new ChatbotResponse(sb.toString() + ".");
        }

        // ---- Cancel ----
        if (lower.contains("cancel")) {
            return new ChatbotResponse("Go to My Bookings and cancel a PENDING or CONFIRMED booking "
                    + "before its pickup time. Completed or rejected bookings cannot be cancelled.");
        }

        // ---- Greeting ----
        if (lower.contains("hi") || lower.contains("hello") || lower.contains("hey")) {
            return new ChatbotResponse("Hello! I'm the Rentaly Assistant. Ask me about car availability, "
                    + "hourly prices or your bookings.");
        }

        return new ChatbotResponse(NOT_UNDERSTOOD);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private ChatbotResponse listByTransmission(String transmission) {
        List<Car> list = carRepository.findByActiveTrue().stream()
                .filter(c -> transmission.equalsIgnoreCase(c.getTransmission()))
                .toList();
        if (list.isEmpty()) {
            return new ChatbotResponse("No " + transmission + " cars are currently available.");
        }
        String names = list.stream()
                .map(c -> c.getCarName() + " (" + c.getBrand() + ") — ₹" + c.getPricePerHour() + "/hr")
                .reduce((a, b) -> a + "; " + b).orElse("");
        return new ChatbotResponse(transmission + " cars: " + names + ".");
    }

    private ChatbotResponse checkAvailability(Car car, String message, String userEmail) {
        // Best-effort extraction of a time window. If we can't parse it, give a
        // truthful general answer instead of guessing.
        TimeWindow window = parseTimeWindow(message);
        if (window == null) {
            return new ChatbotResponse("The " + car.getCarName() + " (" + car.getBrand() + ")"
                    + " is active. Please provide a pickup and return time so I can check the exact slot.");
        }
        List<Booking> overlapping = bookingRepository
                .findOverlapping(car.getId(),
                        java.util.List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED),
                        window.start, window.end);
        if (overlapping.isEmpty()) {
            return new ChatbotResponse("Good news — the " + car.getCarName() + " (" + car.getBrand() + ")"
                    + " appears available from " + fmt(window.start) + " to " + fmt(window.end) + "."
                    + " Submit a booking to reserve it.");
        }
        return new ChatbotResponse("Sorry, the " + car.getCarName() + " (" + car.getBrand() + ")"
                + " is already booked during part of " + fmt(window.start) + " to " + fmt(window.end) + "."
                + " Please choose another time.");
    }

    private Car findCarByName(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        return carRepository.findByActiveTrue().stream()
                .filter(c -> lower.contains(c.getCarName().toLowerCase(Locale.ROOT))
                        || lower.contains(c.getBrand().toLowerCase(Locale.ROOT))
                        || lower.contains(c.getModel().toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElse(null);
    }

    private boolean matches(String lower, String... phrases) {
        for (String p : phrases) {
            if (lower.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private BigDecimal extractPrice(String lower) {
        Pattern p = Pattern.compile("₹?\\s*(\\d+(\\.\\d+)?)");
        Matcher m = p.matcher(lower);
        if (m.find()) {
            return new BigDecimal(m.group(1));
        }
        return null;
    }

    private TimeWindow parseTimeWindow(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        LocalDateTime base = baseDate(lower);
        if (base == null) {
            return null;
        }
        Pattern timePat = Pattern.compile("(\\d{1,2})\\s*(am|pm)");
        Matcher m = timePat.matcher(lower);
        List<Integer> times = new ArrayList<>();
        while (m.find()) {
            int h = Integer.parseInt(m.group(1));
            String ampm = m.group(2);
            int h24 = "pm".equals(ampm) && h < 12 ? h + 12 : ("am".equals(ampm) && h == 12 ? 0 : h);
            times.add(h24);
        }
        if (times.size() < 2) {
            return null;
        }
        LocalDateTime start = base.withHour(times.get(0)).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = base.withHour(times.get(1)).withMinute(0).withSecond(0).withNano(0);
        if (!end.isAfter(start)) {
            return null;
        }
        return new TimeWindow(start, end);
    }

    private LocalDateTime baseDate(String lower) {
        LocalDateTime now = LocalDateTime.now();
        if (lower.contains("tomorrow")) {
            return now.plusDays(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        }
        if (lower.contains("today")) {
            return now.withHour(0).withMinute(0).withSecond(0).withNano(0);
        }
        return null;
    }

    private String fmt(LocalDateTime dt) {
        return dt.format(DateTimeFormatter.ofPattern("hh:mm a"));
    }

    /** Parsed pickup/return window. */
    private static class TimeWindow {
        final LocalDateTime start;
        final LocalDateTime end;
        TimeWindow(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}
