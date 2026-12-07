package com.rentaly.service;

import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.reviews.dto.CarReviewsResponse;
import com.rentaly.reviews.dto.ReviewDto;
import com.rentaly.reviews.dto.ReviewRequest;
import com.rentaly.reviews.entity.Review;
import com.rentaly.reviews.repository.ReviewRepository;
import com.rentaly.reviews.service.ReviewService;
import com.rentaly.shared.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private CarRepository carRepository;

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private ReviewService reviewService;

    private Car car;
    private User user;
    private Booking completedBooking;

    @BeforeEach
    void setUp() {
        car = new Car();
        car.setId(1L);
        car.setBrand("Tata");
        car.setCarName("Tata Nexon");
        car.setModel("Nexon XM");

        user = new User();
        user.setId(10L);
        user.setFullName("Ananya Rao");
        user.setEmail("ananya@example.com");
        user.setRole(Role.USER);

        completedBooking = new Booking();
        completedBooking.setId(100L);
        completedBooking.setCar(car);
        completedBooking.setUser(user);
        completedBooking.setBookingStatus(BookingStatus.COMPLETED);
    }

    private Review review(Long id, int rating, boolean demo, int helpful, LocalDateTime createdAt) {
        Review r = new Review();
        r.setId(id);
        r.setCar(car);
        r.setReviewerName(demo ? "Sample Profile (Demo)" : "Ananya Rao");
        r.setRating(rating);
        r.setTitle("Title " + id);
        r.setComment("Detailed feedback " + id);
        r.setDemo(demo);
        r.setVerifiedBooking(!demo);
        r.setHelpfulCount(helpful);
        r.setProsTags("Good AC, Smooth drive");
        r.setConsTags(rating <= 3 ? "Firm ride" : null);
        r.setCreatedAt(createdAt);
        return r;
    }

    @Test
    void getReviewsForCar_calculatesSummaryDistributionAndSorts() {
        LocalDateTime now = LocalDateTime.now();
        List<Review> list = List.of(
                review(1L, 5, true, 10, now.minusDays(5)),
                review(2L, 4, true, 5, now.minusDays(3)),
                review(3L, 3, true, 2, now.minusDays(1))
        );
        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(reviewRepository.findByCarIdOrderByCreatedAtDesc(1L)).thenReturn(list);
        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(completedBooking));
        when(reviewRepository.existsByBookingId(100L)).thenReturn(false);

        CarReviewsResponse res = reviewService.getReviewsForCar(1L, "highest", null, user);

        assertEquals(4.0, res.getSummary().getAverageRating());
        assertEquals(3L, res.getSummary().getTotalReviews());
        assertEquals(3L, res.getSummary().getDemoReviewsCount());
        assertEquals(0L, res.getSummary().getRealReviewsCount());
        assertEquals(67, res.getSummary().getSatisfactionPercentage());
        assertTrue(res.getEligibility().isCanReview());
        assertEquals(100L, res.getEligibility().getEligibleBookingId());
        assertEquals(5, res.getReviews().get(0).getRating());
        assertTrue(res.getReviews().get(0).isDemo());
        assertFalse(res.getReviews().get(0).isVerifiedBooking());
    }

    @Test
    void getReviewsForCar_filtersByStarRating() {
        LocalDateTime now = LocalDateTime.now();
        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(reviewRepository.findByCarIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                review(1L, 5, true, 10, now.minusDays(2)),
                review(2L, 3, true, 2, now.minusDays(1))
        ));

        CarReviewsResponse res = reviewService.getReviewsForCar(1L, "recent", 5, null);

        assertEquals(1, res.getReviews().size());
        assertEquals(5, res.getReviews().get(0).getRating());
        assertEquals(2L, res.getSummary().getTotalReviews());
    }

    @Test
    void submitReview_requiresCompletedBookingAndPreventsDuplicates() {
        ReviewRequest req = new ReviewRequest();
        req.setRating(5);
        req.setTitle("Great ride");
        req.setComment("Very comfortable SUV for our weekend highway trip.");

        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(completedBooking));
        when(reviewRepository.existsByBookingId(100L)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId(55L);
            r.setCreatedAt(LocalDateTime.now());
            return r;
        });

        ReviewDto created = reviewService.submitReview(1L, user, req);
        assertEquals("Ananya Rao", created.getReviewerName());
        assertFalse(created.isDemo());
        assertTrue(created.isVerifiedBooking());

        when(reviewRepository.existsByBookingId(100L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> reviewService.submitReview(1L, user, req));
    }
}
