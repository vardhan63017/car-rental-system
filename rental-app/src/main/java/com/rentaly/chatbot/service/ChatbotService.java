package com.rentaly.chatbot.service;

import com.rentaly.chatbot.dto.ChatbotRequest;
import com.rentaly.chatbot.dto.ChatbotResponse;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.payments.entity.Payment;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.payments.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lightweight, rule-based conversational assistant.
 *
 * <p>Every answer is built from live database queries (cars, bookings,
 * payments and users) so it can never invent a price, status or availability
 * that conflicts with the real data. The matching is intentionally tolerant:
 * it understands short follow-ups such as "swift", "is creta free tomorrow
 * 10am to 1pm", "cars under 80/hour" and "my bookings".</p>
 */
@Service
@Transactional(readOnly = true)
public class ChatbotService {

    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private static final DateTimeFormatter SLOT_FMT =
            DateTimeFormatter.ofPattern("EEE, dd MMM hh:mm a", Locale.ENGLISH);

    private static final List<String> DEFAULT_SUGGESTIONS = List.of(
            "Show available cars",
            "Cars under 80 per hour",
            "Automatic cars",
            "My bookings",
            "How do I book?");

    /** Words that should never be treated as a car name/brand/model token. */
    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "car", "cars", "vehicle", "vehicles", "auto", "automatic",
            "manual", "petrol", "diesel", "electric", "ev", "cng", "petrol/diesel",
            "show", "list", "me", "my", "we", "i", "you", "your", "our", "all", "any",
            "available", "availability", "free", "booked", "busy", "vacant", "currently",
            "price", "prices", "pricing", "cost", "costs", "rate", "rates", "charge",
            "charges", "fare", "rent", "rental", "renting", "per", "hour", "hourly",
            "hr", "hrs", "day", "daily", "how", "much", "many", "what", "which", "who",
            "when", "where", "why", "is", "are", "was", "do", "does", "can", "could",
            "would", "should", "to", "for", "of", "in", "on", "at", "and", "or", "with",
            "under", "below", "less", "than", "up", "upto", "within", "max", "maximum",
            "budget", "cheap", "cheapest", "expensive", "costliest", "premium", "luxury",
            "seat", "seats", "seater", "about", "tell", "details", "info",
            "please", "hi", "hello", "hey", "hai", "namaste", "thanks", "thank", "book",
            "booking", "bookings", "reserve", "reservation", "process", "work", "works",
            "help", "there", "get", "go", "need", "want", "looking", "find", "give",
            "know", "some", "options", "option", "choice", "choices", "today", "tomorrow",
            "tonight", "am", "pm", "from", "till", "until", "between", "start", "end");

    private static final Set<String> GREETING_TOKENS = Set.of(
            "hi", "hello", "hey", "hai", "namaste", "yo", "hola");

    /** Matches a price-like number (lakhs/commas tolerated). */
    private static final Pattern PRICE_PATTERN =
            Pattern.compile("(?:₹|rs\\.?|inr)?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)");

    /** Matches a clock time that explicitly uses am/pm, e.g. 10am, 1:30pm. */
    private static final Pattern AM_PM_TIME =
            Pattern.compile("([0-9]{1,2})(?::([0-9]{2}))?\\s*(am|pm)");

    /** Matches a 24-hour clock time, e.g. 10:00 or 13:30. */
    private static final Pattern HH_MM_TIME =
            Pattern.compile("([0-9]{1,2}):([0-9]{2})");

    private static final Pattern SEATS_PATTERN =
            Pattern.compile("([0-9]{1,2})\\s*(?:seat|seats|seater)");

    private final CarRepository carRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;

    public ChatbotService(CarRepository carRepository,
                          BookingRepository bookingRepository,
                          UserRepository userRepository,
                          PaymentRepository paymentRepository) {
        this.carRepository = carRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.paymentRepository = paymentRepository;
    }

    public ChatbotResponse handle(ChatbotRequest request) {
        String message = request.getMessage();
        if (message == null || message.isBlank()) {
            return reply("Please type a question — for example \"cars under 80 per hour\".", DEFAULT_SUGGESTIONS);
        }

        String lower = message.toLowerCase(Locale.ROOT).trim();
        String userEmail = request.getUserEmail();
        List<Car> activeCars = carRepository.findByActiveTrue().stream()
                .sorted(Comparator.comparing(Car::getPricePerHour, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // ---- Small talk & meta questions ---------------------------------
        if (containsAny(lower, "what can you do", "what do you do", "how can you help",
                "what can i ask", "capabilities")) {
            return reply(helpText(), DEFAULT_SUGGESTIONS);
        }
        if (containsAny(lower, "thank", "thanks", "thx")) {
            return reply("You're welcome! Anything else I can help with — cars, prices, "
                    + "availability or your bookings?", DEFAULT_SUGGESTIONS);
        }
        if (startsWithGreeting(lower) && lower.split("[^a-z]+").length <= 3) {
            return reply("Hello! I'm the Rentaly Assistant. I can check live car availability, "
                    + "hourly prices, bookings and payment status. What would you like to know?",
                    DEFAULT_SUGGESTIONS);
        }
        if (lower.equals("help") || lower.equals("help me") || lower.equals("what now")) {
            return reply(helpText(), DEFAULT_SUGGESTIONS);
        }

        // ---- The customer's own bookings (needs a logged-in session) ------
        if (containsAny(lower, "my booking", "my bookings", "my reservation", "my reservations",
                "booking status", "status of my", "my rental", "my rentals", "upcoming booking",
                "upcoming bookings", "latest booking", "recent booking")) {
            return myBookings(userEmail);
        }

        // ---- Cancellation guidance ----------------------------------------
        if (containsAny(lower, "cancel", "refund")) {
            return reply(cancelText(userEmail), suggestions("My bookings", "How do I book?"));
        }

        // ---- How booking works --------------------------------------------
        if (containsAny(lower, "how do i book", "how to book", "how can i book",
                "how to make a booking", "how does booking work", "booking process",
                "book a car", "make a booking")) {
            return reply(bookText(), suggestions("Show available cars", "Cars under 80 per hour", "My bookings"));
        }

        // ---- Fleet size ----------------------------------------------------
        if (containsAny(lower, "how many cars", "number of cars", "how many vehicles",
                "count of cars", "fleet size")) {
            return reply("We currently have " + activeCars.size() + " car(s) available for rent.",
                    suggestions("Show available cars", "Cheapest cars"));
        }

        boolean asksPrice = containsAny(lower, "price", "prices", "cost", "costs", "rate",
                "rates", "how much", "charge", "charges", "fare", "rent");
        boolean asksAvailability = containsAny(lower, "available", "availability", "free",
                "booked", "busy", "vacant");

        // ---- A specific car was mentioned ---------------------------------
        List<Car> matched = matchCars(activeCars, message);
        if (matched.size() == 1) {
            Car car = matched.get(0);
            if (asksAvailability) {
                return availability(car, message);
            }
            if (asksPrice) {
                return priceOf(car);
            }
            return describe(car);
        }
        if (matched.size() > 1) {
            return listCars(matched, "I found " + matched.size() + " matching cars:", DEFAULT_SUGGESTIONS);
        }

        // ---- Price ceiling ("cars under 80 per hour") ---------------------
        BigDecimal threshold = extractPrice(lower);
        boolean budgetWords = containsAny(lower, "under", "below", "less than", "up to",
                "upto", "within", "max", "maximum", "budget");
        boolean hourlyWords = lower.contains("/hour") || lower.contains("/hr")
                || lower.contains("per hour") || lower.contains("hourly");
        if (threshold != null && (budgetWords || hourlyWords)) {
            List<Car> affordable = activeCars.stream()
                    .filter(c -> c.getPricePerHour() != null
                            && c.getPricePerHour().compareTo(threshold) <= 0)
                    .toList();
            if (affordable.isEmpty()) {
                return reply("No active cars cost ₹" + plain(threshold) + " or less per hour right now. "
                        + "Our cheapest car is " + cheapestName(activeCars) + ".",
                        suggestions("Show available cars", "Cheapest cars"));
            }
            return listCars(affordable, "Cars at or under ₹" + plain(threshold) + " per hour:", DEFAULT_SUGGESTIONS);
        }

        // ---- Transmission / fuel / seating filters ------------------------
        if (containsAny(lower, "automatic", "auto")) {
            return listBy(activeCars, c -> "automatic".equalsIgnoreCase(c.getTransmission()), "Automatic cars");
        }
        if (containsAny(lower, "manual")) {
            return listBy(activeCars, c -> "manual".equalsIgnoreCase(c.getTransmission()), "Manual cars");
        }
        if (containsAny(lower, "petrol")) {
            return listBy(activeCars, c -> "petrol".equalsIgnoreCase(c.getFuelType()), "Petrol cars");
        }
        if (containsAny(lower, "diesel")) {
            return listBy(activeCars, c -> "diesel".equalsIgnoreCase(c.getFuelType()), "Diesel cars");
        }
        Set<String> tokens = tokenize(lower);
        if (lower.contains("electric") || tokens.contains("ev")) {
            return listBy(activeCars, c -> "electric".equalsIgnoreCase(c.getFuelType()), "Electric cars");
        }
        Integer minSeats = extractSeats(lower);
        if (minSeats != null) {
            List<Car> spacious = activeCars.stream()
                    .filter(c -> c.getSeatingCapacity() >= minSeats)
                    .toList();
            return listCars(spacious, "Cars with at least " + minSeats + " seats:", DEFAULT_SUGGESTIONS);
        }

        // ---- Cheapest / most expensive ------------------------------------
        if (containsAny(lower, "cheapest", "lowest price", "least expensive", "budget")) {
            return cheapest(activeCars);
        }
        if (containsAny(lower, "most expensive", "costliest", "highest price", "premium", "luxury")) {
            return premium(activeCars);
        }

        // ---- "Show me all cars" style requests ----------------------------
        if (containsAny(lower, "available cars", "list cars", "show cars", "show me cars",
                "show all cars", "all cars", "which cars", "what cars", "cars available",
                "fleet", "cars do you have", "cars you have", "car list", "browse cars",
                "choose a car", "what do you have")) {
            return listCars(activeCars, "Here are all " + activeCars.size()
                    + " cars available right now:", DEFAULT_SUGGESTIONS);
        }

        // ---- Availability asked for a car we don't have --------------------
        if (asksAvailability) {
            return reply("I couldn't find that car in our fleet right now. Here's what is "
                            + "currently available:",
                    suggestions("Show available cars", "Cars under 80 per hour", "Automatic cars"));
        }

        // ---- Generic price question ---------------------------------------
        if (asksPrice) {
            return priceOverview(activeCars);
        }

        // ---- Fallback ------------------------------------------------------
        return reply("I'm not sure I understood that. I can help with available cars, hourly "
                + "prices, filters (automatic/petrol/7 seats), availability for a given date and "
                + "your bookings. Try one of these:", DEFAULT_SUGGESTIONS);
    }

    // ------------------------------------------------------------------
    // Intent handlers
    // ------------------------------------------------------------------

    private ChatbotResponse myBookings(String userEmail) {
        if (userEmail == null) {
            return reply("Please log in first. Once you're signed in, ask me \"my bookings\" "
                    + "and I'll show your latest reservations with their payment status.",
                    suggestions("How do I book?", "Show available cars"));
        }
        User user = userRepository.findByEmail(userEmail).orElse(null);
        if (user == null) {
            return reply("I couldn't find your account. Please log in again.", DEFAULT_SUGGESTIONS);
        }
        List<Booking> bookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (bookings.isEmpty()) {
            return reply("You don't have any bookings yet. Once you book a car I'll show its "
                            + "status and payment details here.",
                    suggestions("Show available cars", "How do I book?"));
        }

        int shown = Math.min(bookings.size(), 5);
        StringBuilder sb = new StringBuilder("You have " + bookings.size()
                + " booking" + (bookings.size() == 1 ? "" : "s") + ". Here are the latest:\n");
        for (int i = 0; i < shown; i++) {
            Booking b = bookings.get(i);
            Payment p = paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(b.getId()).orElse(null);
            sb.append("• #").append(b.getId()).append(" ")
                    .append(b.getCar().getCarName())
                    .append(" — ").append(b.getBookingStatus());
            if (p != null) {
                sb.append(" · Payment: ").append(p.getPaymentStatus());
            }
            sb.append(" · ").append(money(b.getTotalPrice()))
                    .append(" · ").append(fmtRange(b.getPickupDatetime(), b.getReturnDatetime()))
                    .append('\n');
        }
        if (bookings.size() > shown) {
            sb.append("…and ").append(bookings.size() - shown)
                    .append(" more. Open My Bookings to see the full list.");
        }
        return reply(sb.toString().trim(), suggestions("Cancel a booking", "Show available cars"));
    }

    private ChatbotResponse availability(Car car, String message) {
        if (!car.isActive()) {
            return reply("The " + displayName(car) + " is currently not available for booking.",
                    suggestions("Show available cars"));
        }
        TimeWindow window = parseTimeWindow(message);
        if (window == null) {
            return reply("The " + displayName(car) + " is active and generally available. Tell me "
                            + "the pickup and return date/time (for example \"tomorrow 10am to 1pm\") "
                            + "and I'll check that exact slot.",
                    suggestions("Price of " + shortName(car), "Show available cars"));
        }
        List<Booking> overlapping = bookingRepository.findOverlapping(
                car.getId(), ACTIVE_STATUSES, window.start, window.end);
        if (overlapping.isEmpty()) {
            return reply("Good news — the " + displayName(car) + " is available from "
                            + fmt(window.start) + " to " + fmt(window.end)
                            + ". You can reserve it from the car page.",
                    suggestions("Price of " + shortName(car), "My bookings"));
        }
        return reply("The " + displayName(car) + " is already booked during part of "
                        + fmt(window.start) + " – " + fmt(window.end)
                        + ". Please choose a different time.",
                suggestions("Show available cars"));
    }

    private ChatbotResponse priceOf(Car car) {
        StringBuilder sb = new StringBuilder("The " + displayName(car) + " costs ")
                .append(money(car.getPricePerHour())).append(" per hour");
        if (car.getPricePerHour() != null) {
            sb.append(" (about ").append(money(car.getPricePerHour().multiply(BigDecimal.valueOf(3))))
                    .append(" for 3 billable hours)");
        }
        sb.append('.');
        return reply(sb.toString(),
                suggestions("Is " + shortName(car) + " available tomorrow 10am to 1pm",
                        "Show available cars"));
    }

    private ChatbotResponse describe(Car car) {
        StringBuilder sb = new StringBuilder("The " + displayName(car) + " is a ")
                .append(car.getSeatingCapacity()).append("-seat ");
        if (car.getCategory() != null && !car.getCategory().isBlank()) {
            sb.append(car.getCategory()).append(' ');
        }
        sb.append("car with ").append(car.getFuelType()).append(" fuel and ")
                .append(car.getTransmission()).append(" transmission. It costs ")
                .append(money(car.getPricePerHour())).append(" per hour and is ")
                .append(car.isActive() ? "available for booking." : "not currently available.");
        return reply(sb.toString(),
                suggestions("Price of " + shortName(car),
                        "Is " + shortName(car) + " available tomorrow 10am to 1pm"));
    }

    private ChatbotResponse cheapest(List<Car> cars) {
        List<Car> sorted = cars.stream()
                .filter(c -> c.getPricePerHour() != null)
                .sorted(Comparator.comparing(Car::getPricePerHour))
                .limit(3)
                .toList();
        return listCars(sorted, "Our cheapest hourly cars:", DEFAULT_SUGGESTIONS);
    }

    private ChatbotResponse premium(List<Car> cars) {
        List<Car> sorted = cars.stream()
                .filter(c -> c.getPricePerHour() != null)
                .sorted(Comparator.comparing(Car::getPricePerHour).reversed())
                .limit(3)
                .toList();
        return listCars(sorted, "Our premium hourly cars:", DEFAULT_SUGGESTIONS);
    }

    private ChatbotResponse priceOverview(List<Car> cars) {
        if (cars.isEmpty()) {
            return reply("There are no cars available right now.", DEFAULT_SUGGESTIONS);
        }
        BigDecimal min = cars.stream().map(Car::getPricePerHour).filter(p -> p != null)
                .min(Comparator.naturalOrder()).orElse(null);
        BigDecimal max = cars.stream().map(Car::getPricePerHour).filter(p -> p != null)
                .max(Comparator.naturalOrder()).orElse(null);
        String range = (min != null && max != null)
                ? "Hourly prices range from " + money(min) + " to " + money(max) + ".\n"
                : "";
        return listCars(cars, range + "All cars and their hourly rates:", DEFAULT_SUGGESTIONS);
    }

    private ChatbotResponse listBy(List<Car> cars, Predicate<Car> filter, String label) {
        List<Car> list = cars.stream().filter(filter).toList();
        if (list.isEmpty()) {
            return reply("No " + label.toLowerCase(Locale.ROOT) + " are available right now.",
                    DEFAULT_SUGGESTIONS);
        }
        return listCars(list, label + " (" + list.size() + "):", DEFAULT_SUGGESTIONS);
    }

    private ChatbotResponse listCars(List<Car> cars, String header, List<String> suggestions) {
        if (cars.isEmpty()) {
            return reply("No cars match that right now.", DEFAULT_SUGGESTIONS);
        }
        StringBuilder sb = new StringBuilder(header);
        for (Car c : cars) {
            sb.append("\n• ").append(c.getCarName());
            if (c.getBrand() != null && !c.getBrand().isBlank()) {
                sb.append(" (").append(c.getBrand()).append(')');
            }
            sb.append(" — ").append(money(c.getPricePerHour())).append("/hr");
            if (c.getTransmission() != null) {
                sb.append(" · ").append(c.getTransmission());
            }
            if (c.getFuelType() != null) {
                sb.append(" · ").append(c.getFuelType());
            }
            if (c.getSeatingCapacity() > 0) {
                sb.append(" · ").append(c.getSeatingCapacity()).append(" seats");
            }
        }
        return reply(sb.toString(), suggestions);
    }

    // ------------------------------------------------------------------
    // Match / parse helpers
    // ------------------------------------------------------------------

    /**
     * Find cars whose name/brand/model tokens occur in the message. Returns the
     * highest-scoring match(es) so "swift" resolves to the Maruti Swift even
     * though the stored name is "Maruti Swift".
     */
    private List<Car> matchCars(List<Car> cars, String message) {
        Set<String> messageTokens = tokenize(message);
        Map<Car, Integer> scores = new LinkedHashMap<>();
        int best = 0;
        for (Car car : cars) {
            int score = 0;
            for (String token : carTokens(car)) {
                if (messageTokens.contains(token)) {
                    score++;
                }
            }
            if (score > 0) {
                scores.put(car, score);
                best = Math.max(best, score);
            }
        }
        List<Car> matches = new ArrayList<>();
        for (Map.Entry<Car, Integer> entry : scores.entrySet()) {
            if (entry.getValue() == best) {
                matches.add(entry.getKey());
            }
        }
        return matches;
    }

    private Set<String> carTokens(Car car) {
        Set<String> tokens = new LinkedHashSet<>();
        tokens.addAll(tokenize(car.getCarName()));
        tokens.addAll(tokenize(car.getBrand()));
        tokens.addAll(tokenize(car.getModel()));
        tokens.removeIf(t -> t.length() < 2 || STOPWORDS.contains(t));
        return tokens;
    }

    private Set<String> tokenize(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null) {
            return tokens;
        }
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (!token.isBlank()) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private boolean containsAny(String lower, String... needles) {
        for (String needle : needles) {
            if (lower.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private boolean startsWithGreeting(String lower) {
        String[] parts = lower.split("[^a-z]+");
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            return GREETING_TOKENS.contains(part);
        }
        return false;
    }

    private BigDecimal extractPrice(String lower) {
        Matcher matcher = PRICE_PATTERN.matcher(lower.replace(",", ""));
        if (matcher.find()) {
            try {
                return new BigDecimal(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Integer extractSeats(String lower) {
        Matcher matcher = SEATS_PATTERN.matcher(lower);
        if (matcher.find()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /**
     * Best-effort extraction of a pickup/return window. Supports "today" and
     * "tomorrow" plus times like "10am to 1pm", "10:00-13:00" or "1 pm".
     * Returns {@code null} when a reliable window cannot be inferred.
     */
    private TimeWindow parseTimeWindow(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        List<int[]> times = extractTimes(lower);
        if (times.size() < 2) {
            return null;
        }

        LocalDateTime base = baseDate(lower);
        boolean explicitDate = base != null;
        if (base == null) {
            base = LocalDate.now().atStartOfDay();
        }

        LocalDateTime start = withTime(base, times.get(0));
        LocalDateTime end = withTime(base, times.get(1));
        if (!end.isAfter(start)) {
            // Overnight window (e.g. 10pm to 2am) crosses midnight.
            end = end.plusDays(1);
        }
        // If no date was named and the slot already passed today, try tomorrow.
        if (!explicitDate && start.isBefore(LocalDateTime.now())) {
            start = start.plusDays(1);
            end = end.plusDays(1);
        }
        return new TimeWindow(start, end);
    }

    private List<int[]> extractTimes(String lower) {
        List<int[]> times = new ArrayList<>();
        Matcher matcher = AM_PM_TIME.matcher(lower);
        while (matcher.find()) {
            int hour = Integer.parseInt(matcher.group(1));
            int minute = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
            String ampm = matcher.group(3);
            if ("pm".equals(ampm) && hour < 12) {
                hour += 12;
            } else if ("am".equals(ampm) && hour == 12) {
                hour = 0;
            }
            if (hour >= 0 && hour < 24 && minute >= 0 && minute < 60) {
                times.add(new int[]{hour, minute});
            }
        }
        if (times.size() < 2) {
            times.clear();
            Matcher hhmm = HH_MM_TIME.matcher(lower);
            while (hhmm.find()) {
                int hour = Integer.parseInt(hhmm.group(1));
                int minute = Integer.parseInt(hhmm.group(2));
                if (hour >= 0 && hour < 24 && minute >= 0 && minute < 60) {
                    times.add(new int[]{hour, minute});
                }
            }
        }
        return times;
    }

    private LocalDateTime baseDate(String lower) {
        LocalDateTime now = LocalDateTime.now();
        if (lower.contains("day after tomorrow")) {
            return now.plusDays(2).withHour(0).withMinute(0).withSecond(0).withNano(0);
        }
        if (lower.contains("tomorrow")) {
            return now.plusDays(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        }
        if (lower.contains("today") || lower.contains("tonight")) {
            return now.withHour(0).withMinute(0).withSecond(0).withNano(0);
        }
        return null;
    }

    private LocalDateTime withTime(LocalDateTime base, int[] time) {
        return base.withHour(time[0]).withMinute(time[1]).withSecond(0).withNano(0);
    }

    private String fmt(LocalDateTime dt) {
        return dt.format(SLOT_FMT);
    }

    private String fmtRange(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return "—";
        }
        return fmt(start) + " → " + fmt(end);
    }

    private String displayName(Car car) {
        String name = car.getCarName();
        if (name == null || name.isBlank()) {
            return car.getBrand() == null ? "This car" : car.getBrand();
        }
        String brand = car.getBrand();
        if (brand == null || brand.isBlank()) {
            return name;
        }
        String lowerBrand = brand.toLowerCase(Locale.ROOT);
        String lowerName = name.toLowerCase(Locale.ROOT);
        // Seed data often stores the brand inside carName ("Maruti Swift",
        // "BMW 3 Series"); only prefix it when it isn't already there.
        if (lowerName.contains(lowerBrand)) {
            return name;
        }
        String firstBrandWord = lowerBrand.split("\\s+")[0];
        if (tokenize(name).contains(firstBrandWord)) {
            return name;
        }
        return brand + " " + name;
    }

    private String shortName(Car car) {
        return car.getCarName();
    }

    private String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        return "₹" + plain(value);
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private String cheapestName(List<Car> cars) {
        return cars.stream()
                .filter(c -> c.getPricePerHour() != null)
                .min(Comparator.comparing(Car::getPricePerHour))
                .map(c -> displayName(c) + " at " + money(c.getPricePerHour()) + "/hr")
                .orElse("none");
    }

    private List<String> suggestions(String... values) {
        return List.of(values);
    }

    private ChatbotResponse reply(String text, List<String> suggestions) {
        return new ChatbotResponse(text, suggestions == null ? DEFAULT_SUGGESTIONS : suggestions);
    }

    private String helpText() {
        return "I'm the Rentaly Assistant and I answer from live data. You can ask me to:\n"
                + "• list available cars (\"show available cars\")\n"
                + "• check hourly prices (\"price of swift\", \"cars under 80 per hour\")\n"
                + "• filter the fleet (\"automatic cars\", \"petrol cars\", \"7 seats\")\n"
                + "• check availability (\"is creta available tomorrow 10am to 1pm\")\n"
                + "• review your reservations and payment status (\"my bookings\")";
    }

    private String bookText() {
        return "Booking takes three steps:\n"
                + "1. Browse cars and open the car you like.\n"
                + "2. Pick your pickup/return date and time.\n"
                + "3. Confirm the demo QR payment. Your booking becomes CONFIRMED once the "
                + "payment succeeds, and you can track it in My Bookings.";
    }

    private String cancelText(String userEmail) {
        if (userEmail == null) {
            return "Please log in to cancel a booking. Then open My Bookings and choose Cancel "
                    + "for any PENDING or CONFIRMED booking that hasn't started yet.";
        }
        return "To cancel, open My Bookings and choose Cancel on a PENDING or CONFIRMED booking "
                + "before its pickup time. Completed or rejected bookings can't be cancelled, "
                + "and any active payment session for that booking is released.";
    }

    /** Parsed pickup/return window. */
    private static final class TimeWindow {
        final LocalDateTime start;
        final LocalDateTime end;

        TimeWindow(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}
