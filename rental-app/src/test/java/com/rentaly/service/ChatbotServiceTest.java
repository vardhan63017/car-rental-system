package com.rentaly.service;

import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.chatbot.dto.ChatbotRequest;
import com.rentaly.chatbot.dto.ChatbotResponse;
import com.rentaly.chatbot.service.ChatbotService;
import com.rentaly.payments.entity.Payment;
import com.rentaly.payments.entity.PaymentStatus;
import com.rentaly.payments.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceTest {

    @Mock
    private CarRepository carRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PaymentRepository paymentRepository;

    private ChatbotService chatbotService;
    private List<Car> fleet;

    @BeforeEach
    void setUp() {
        chatbotService = new ChatbotService(
                carRepository, bookingRepository, userRepository, paymentRepository);

        fleet = List.of(
                car(1L, "Maruti Swift", "Maruti Suzuki", "Swift VXI", "60.00", "Manual", "Petrol", 5),
                car(2L, "Hyundai i20", "Hyundai", "i20 Magna", "65.00", "Automatic", "Petrol", 5),
                car(3L, "Tata Nexon", "Tata", "Nexon XM", "75.00", "Manual", "Diesel", 5),
                car(4L, "Kia Sonet", "Kia", "Sonet HTX", "80.00", "Automatic", "Petrol", 5),
                car(5L, "BMW 3 Series", "BMW", "330i M Sport", "150.00", "Automatic", "Petrol", 5));

        // Most intents start by loading the active fleet.
        lenient().when(carRepository.findByActiveTrue()).thenReturn(fleet);
    }

    @Test
    void showAvailableCars_listsLiveFleetWithSuggestions() {
        ChatbotResponse res = ask("Show available cars");

        assertTrue(res.getReply().contains("Maruti Swift"));
        assertTrue(res.getReply().contains("BMW 3 Series"));
        assertTrue(res.getReply().contains("₹60/hr"));
        assertFalse(res.getSuggestions().isEmpty());
    }

    @Test
    void priceOfSwift_matchesOnModelTokenNotFullName() {
        ChatbotResponse res = ask("price of swift");

        assertTrue(res.getReply().contains("Swift"));
        assertTrue(res.getReply().contains("₹60"));
    }

    @Test
    void carsUnderPrice_filtersByHourlyRate() {
        ChatbotResponse res = ask("Cars under ₹80/hour");

        assertTrue(res.getReply().contains("Maruti Swift"));
        assertTrue(res.getReply().contains("Kia Sonet"));
        assertFalse(res.getReply().contains("BMW 3 Series"));
    }

    @Test
    void myBookings_anonymous_asksToLogin() {
        ChatbotResponse res = ask("My bookings");

        assertTrue(res.getReply().toLowerCase().contains("log in"));
        assertNotNull(res.getSuggestions());
    }

    @Test
    void myBookings_loggedIn_includesPaymentStatus() {
        User user = new User();
        user.setId(5L);
        user.setEmail("rohan@example.com");
        user.setRole(Role.USER);

        Booking booking = new Booking();
        booking.setId(20L);
        booking.setUser(user);
        booking.setCar(fleet.get(0));
        booking.setPickupDatetime(LocalDateTime.now().plusDays(1));
        booking.setReturnDatetime(LocalDateTime.now().plusDays(1).plusHours(3));
        booking.setTotalPrice(new BigDecimal("180.00"));
        booking.setBookingStatus(BookingStatus.CONFIRMED);

        Payment payment = new Payment();
        payment.setId(30L);
        payment.setBooking(booking);
        payment.setPaymentStatus(PaymentStatus.SUCCESS);

        when(userRepository.findByEmail("rohan@example.com")).thenReturn(Optional.of(user));
        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(5L)).thenReturn(List.of(booking));
        when(paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(20L)).thenReturn(Optional.of(payment));

        ChatbotResponse res = askAs("my bookings", "rohan@example.com");

        assertTrue(res.getReply().contains("#20"));
        assertTrue(res.getReply().contains("CONFIRMED"));
        assertTrue(res.getReply().contains("SUCCESS"));
    }

    @Test
    void availability_freeWindow_reportsAvailable() {
        when(bookingRepository.findOverlapping(eq(1L), anyList(), any(), any())).thenReturn(List.of());

        ChatbotResponse res = ask("is swift available tomorrow 10am to 1pm");

        assertTrue(res.getReply().toLowerCase().contains("available"));
        assertFalse(res.getReply().toLowerCase().contains("already booked"));
    }

    @Test
    void availability_overlappingBooking_reportsClash() {
        Booking clash = new Booking();
        clash.setId(99L);
        when(bookingRepository.findOverlapping(eq(1L), anyList(), any(), any())).thenReturn(List.of(clash));

        ChatbotResponse res = ask("is swift available tomorrow 10am to 1pm");

        assertTrue(res.getReply().toLowerCase().contains("already booked"));
    }

    @Test
    void greeting_onlyMatchesWholeWord() {
        assertTrue(ask("hi").getReply().contains("Hello"));

        ChatbotResponse premium = ask("what is the highest price car");
        assertFalse(premium.getReply().contains("Hello"));
        assertTrue(premium.getReply().contains("BMW"));
    }

    @Test
    void unknownMessage_returnsHelpfulFallback() {
        ChatbotResponse res = ask("qwerty asdf");

        assertTrue(res.getReply().toLowerCase().contains("not sure")
                || res.getReply().toLowerCase().contains("not understood")
                || res.getReply().toLowerCase().contains("can help"));
        assertFalse(res.getSuggestions().isEmpty());
    }

    private ChatbotResponse ask(String message) {
        return askAs(message, null);
    }

    private ChatbotResponse askAs(String message, String email) {
        ChatbotRequest request = new ChatbotRequest();
        request.setMessage(message);
        request.setUserEmail(email);
        return chatbotService.handle(request);
    }

    private Car car(Long id, String carName, String brand, String model,
                    String price, String transmission, String fuel, int seats) {
        Car car = new Car();
        car.setId(id);
        car.setCarName(carName);
        car.setBrand(brand);
        car.setModel(model);
        car.setPricePerHour(new BigDecimal(price));
        car.setTransmission(transmission);
        car.setFuelType(fuel);
        car.setSeatingCapacity(seats);
        car.setActive(true);
        car.setRegistrationNumber("REG-" + id);
        return car;
    }
}
