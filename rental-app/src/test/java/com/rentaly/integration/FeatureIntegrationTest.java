package com.rentaly.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FeatureIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User ensureCustomer(String email) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setFullName("Integration Tester");
            u.setEmail(email);
            u.setPhone("9988776655");
            u.setPassword(passwordEncoder.encode("Tester@123"));
            u.setRole(Role.USER);
            return userRepository.save(u);
        });
    }

    @Test
    void seededCars_haveUniqueLocalImagesGalleriesRecommendationsAndDemoReviews() throws Exception {
        List<Car> cars = carRepository.findAll();
        assertTrue(cars.size() >= 10);

        Set<String> imageUrls = new HashSet<>();
        for (Car c : cars) {
            assertTrue(imageUrls.add(c.getImageUrl()), "Duplicate image URL found for " + c.getCarName());
            assertFalse(c.getImageUrl().contains("photo-1503376780353"), "Legacy generic image still present");
        }

        Long firstCarId = cars.get(0).getId();

        mockMvc.perform(get("/api/cars/" + firstCarId + "/images"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].imageUrl").isNotEmpty())
                .andExpect(jsonPath("$[0].attribution").isNotEmpty())
                .andExpect(jsonPath("$[1].viewType").isNotEmpty());

        mockMvc.perform(get("/api/cars/" + firstCarId + "/recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].imageUrl").isNotEmpty());

        mockMvc.perform(get("/api/cars/" + firstCarId + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalReviews").isNumber())
                .andExpect(jsonPath("$.summary.demoReviewsCount").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.summary.distribution.length()").value(5))
                .andExpect(jsonPath("$.reviews[?(@.demo == true)]").isNotEmpty())
                .andExpect(jsonPath("$.reviews[?(@.demo == true && @.verifiedBooking == false)]").isNotEmpty());
    }

    @Test
    void reviewSubmission_enforcesAuthAndCompletedBookingAndPreventsDuplicates() throws Exception {
        Long carId = carRepository.findAll().get(0).getId();
        String body = """
                {
                  "rating": 5,
                  "title": "Smooth weekend drive",
                  "comment": "Car was clean, punctual pickup, and ran smoothly on the highway."
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/cars/" + carId + "/reviews").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        // Customer without completed booking -> 400
        String email = "reviewer1@example.com";
        User customer = ensureCustomer(email);
        mockMvc.perform(post("/api/cars/" + carId + "/reviews")
                        .with(SecurityMockMvcRequestPostProcessors.user(email).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        // Add completed booking for customer -> 201 Created
        Car car = carRepository.findById(carId).orElseThrow();
        Booking completed = new Booking();
        completed.setUser(customer);
        completed.setCar(car);
        completed.setPickupDatetime(LocalDateTime.now().minusDays(3));
        completed.setReturnDatetime(LocalDateTime.now().minusDays(3).plusHours(2));
        completed.setTotalHours(new BigDecimal("2.00"));
        completed.setBillableHours(2);
        completed.setPricePerHourSnapshot(car.getPricePerHour());
        completed.setTotalPrice(car.getPricePerHour().multiply(BigDecimal.valueOf(2)));
        completed.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.save(completed);

        mockMvc.perform(post("/api/cars/" + carId + "/reviews")
                        .with(SecurityMockMvcRequestPostProcessors.user(email).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verifiedBooking").value(true))
                .andExpect(jsonPath("$.demo").value(false));

        // Duplicate review for same completed booking -> 400
        mockMvc.perform(post("/api/cars/" + carId + "/reviews")
                        .with(SecurityMockMvcRequestPostProcessors.user(email).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mockQrPayment_endToEndFlow_validatesUtrPreventsDuplicatesAndConfirmsBooking() throws Exception {
        Long carId = carRepository.findAll().get(1).getId();
        String email1 = "payer1@example.com";
        String email2 = "payer2@example.com";
        ensureCustomer(email1);
        ensureCustomer(email2);

        String pickup = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0).toString();
        String ret = LocalDateTime.now().plusDays(3).withHour(13).withMinute(0).withSecond(0).withNano(0).toString();

        String initiateBody = """
                {
                  "carId": %d,
                  "pickupDatetime": "%s",
                  "returnDatetime": "%s"
                }
                """.formatted(carId, pickup, ret);

        MvcResult initRes = mockMvc.perform(post("/api/payments/initiate")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initiateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.bookingStatus").value("PENDING"))
                .andReturn();

        JsonNode initJson = objectMapper.readTree(initRes.getResponse().getContentAsString());
        long paymentId = initJson.get("paymentId").asLong();
        long bookingId = initJson.get("bookingId").asLong();

        // Another user cannot view or submit this payment
        mockMvc.perform(get("/api/payments/" + paymentId)
                        .with(SecurityMockMvcRequestPostProcessors.user(email2).roles("USER")))
                .andExpect(status().isBadRequest());

        // Invalid UTR rejected
        mockMvc.perform(post("/api/payments/" + paymentId + "/submit")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upiReferenceId\":\"12345\"}"))
                .andExpect(status().isBadRequest());

        // Valid 12-digit UTR succeeds & confirms booking
        mockMvc.perform(post("/api/payments/" + paymentId + "/submit")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upiReferenceId\":\"987654321098\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.upiReferenceId").value("987654321098"))
                .andExpect(jsonPath("$.transactionId").isNotEmpty());

        // Duplicate submission on completed payment rejected
        mockMvc.perform(post("/api/payments/" + paymentId + "/submit")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upiReferenceId\":\"987654321099\"}"))
                .andExpect(status().isBadRequest());

        // Booking appears in My Bookings with payment info
        mockMvc.perform(get("/api/bookings")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(bookingId))
                .andExpect(jsonPath("$[0].bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$[0].paymentStatus").value("SUCCESS"));

        // Duplicate UTR on another booking is rejected
        String pickup2 = LocalDateTime.now().plusDays(5).withHour(10).withMinute(0).withSecond(0).withNano(0).toString();
        String ret2 = LocalDateTime.now().plusDays(5).withHour(12).withMinute(0).withSecond(0).withNano(0).toString();
        MvcResult initRes2 = mockMvc.perform(post("/api/payments/initiate")
                        .with(SecurityMockMvcRequestPostProcessors.user(email2).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "carId": %d,
                                  "pickupDatetime": "%s",
                                  "returnDatetime": "%s"
                                }
                                """.formatted(carId, pickup2, ret2)))
                .andExpect(status().isOk())
                .andReturn();
        long paymentId2 = objectMapper.readTree(initRes2.getResponse().getContentAsString()).get("paymentId").asLong();

        mockMvc.perform(post("/api/payments/" + paymentId2 + "/submit")
                        .with(SecurityMockMvcRequestPostProcessors.user(email2).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upiReferenceId\":\"987654321098\"}"))
                .andExpect(status().isBadRequest());

        // Cancel payment releases booking slot
        mockMvc.perform(post("/api/payments/" + paymentId2 + "/cancel")
                        .with(SecurityMockMvcRequestPostProcessors.user(email2).roles("USER"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("CANCELLED"))
                .andExpect(jsonPath("$.bookingStatus").value("CANCELLED"));

        Booking cancelled = bookingRepository.findById(
                objectMapper.readTree(initRes2.getResponse().getContentAsString()).get("bookingId").asLong()
        ).orElseThrow();
        assertEquals(BookingStatus.CANCELLED, cancelled.getBookingStatus());

        // Recommendations respect date-range availability: book a car in the same category and ensure it's excluded
        Long swiftId = carsIdByName("Maruti Swift");
        Long i20Id = carsIdByName("Hyundai i20");
        String recPickup = LocalDateTime.now().plusDays(10).withHour(10).withMinute(0).withSecond(0).withNano(0).toString();
        String recReturn = LocalDateTime.now().plusDays(10).withHour(14).withMinute(0).withSecond(0).withNano(0).toString();

        mockMvc.perform(post("/api/bookings")
                        .with(SecurityMockMvcRequestPostProcessors.user(email1).roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "carId": %d,
                                  "pickupDatetime": "%s",
                                  "returnDatetime": "%s"
                                }
                                """.formatted(i20Id, recPickup, recReturn)))
                .andExpect(status().isOk());

        MvcResult recRes = mockMvc.perform(get("/api/cars/" + swiftId + "/recommendations")
                        .param("pickupDatetime", recPickup)
                        .param("returnDatetime", recReturn))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode recs = objectMapper.readTree(recRes.getResponse().getContentAsString());
        for (JsonNode rec : recs) {
            assertFalse(rec.get("id").asLong() == i20Id, "Overlapping booked car should not be recommended");
        }
    }

    private Long carsIdByName(String carName) {
        return carRepository.findAll().stream()
                .filter(c -> carName.equals(c.getCarName()))
                .findFirst()
                .orElseThrow()
                .getId();
    }
}
