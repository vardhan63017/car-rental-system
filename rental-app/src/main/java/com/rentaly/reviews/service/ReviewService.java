package com.rentaly.reviews.service;

import com.rentaly.reviews.dto.CarReviewsResponse;
import com.rentaly.reviews.dto.CarReviewsResponse.ReviewEligibilityDto;
import com.rentaly.reviews.dto.ReviewDto;
import com.rentaly.reviews.dto.ReviewRequest;
import com.rentaly.reviews.dto.ReviewSummaryDto;
import com.rentaly.reviews.dto.ReviewSummaryDto.StarBucket;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.reviews.entity.Review;
import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.reviews.repository.ReviewRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Customer reviews, Flipkart-style rating distributions, satisfaction metrics,
 * and verified-booking review eligibility.
 */
@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final CarRepository carRepository;
    private final BookingRepository bookingRepository;

    public ReviewService(ReviewRepository reviewRepository,
                         CarRepository carRepository,
                         BookingRepository bookingRepository) {
        this.reviewRepository = reviewRepository;
        this.carRepository = carRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public CarReviewsResponse getReviewsForCar(Long carId, String sort, Integer starFilter, User currentUser) {
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Car not found."));

        List<Review> all = reviewRepository.findByCarIdOrderByCreatedAtDesc(car.getId());
        ReviewSummaryDto summary = buildSummary(all);

        List<Review> filtered = all.stream()
                .filter(r -> starFilter == null || r.getRating() == starFilter)
                .sorted(comparatorFor(sort))
                .toList();

        CarReviewsResponse response = new CarReviewsResponse();
        response.setSummary(summary);
        response.setReviews(filtered.stream().map(this::toDto).toList());
        response.setEligibility(checkEligibility(carId, currentUser));
        return response;
    }

    public ReviewDto submitReview(Long carId, User user, ReviewRequest request) {
        if (user == null || user.getRole() != Role.USER) {
            throw new BusinessException("Only authenticated customer accounts can submit reviews.");
        }
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Car not found."));

        Booking eligibleBooking = resolveEligibleBooking(carId, user, request.getBookingId());

        Review review = new Review();
        review.setCar(car);
        review.setUser(user);
        review.setBooking(eligibleBooking);
        review.setReviewerName(user.getFullName());
        review.setRating(request.getRating());
        review.setTitle(request.getTitle().trim());
        review.setComment(request.getComment().trim());
        review.setDemo(false);
        review.setVerifiedBooking(true);
        review.setHelpfulCount(0);
        review.setProsTags(cleanTags(request.getProsTags()));
        review.setConsTags(cleanTags(request.getConsTags()));

        return toDto(reviewRepository.save(review));
    }

    public ReviewDto markHelpful(Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found."));
        review.setHelpfulCount(review.getHelpfulCount() + 1);
        return toDto(reviewRepository.save(review));
    }

    private Booking resolveEligibleBooking(Long carId, User user, Long requestedBookingId) {
        List<Booking> userBookings = bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (requestedBookingId != null) {
            Booking booking = userBookings.stream()
                    .filter(b -> b.getId().equals(requestedBookingId))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("Booking not found or does not belong to you."));
            if (!booking.getCar().getId().equals(carId)) {
                throw new BusinessException("Selected booking is not for this vehicle.");
            }
            if (booking.getBookingStatus() != BookingStatus.COMPLETED) {
                throw new BusinessException("Only completed bookings can be reviewed.");
            }
            if (reviewRepository.existsByBookingId(booking.getId())) {
                throw new BusinessException("You have already submitted a review for this booking.");
            }
            return booking;
        }

        List<Booking> completedForCar = userBookings.stream()
                .filter(b -> b.getCar().getId().equals(carId))
                .filter(b -> b.getBookingStatus() == BookingStatus.COMPLETED)
                .toList();
        if (completedForCar.isEmpty()) {
            throw new BusinessException("You need a completed booking for this vehicle before submitting a review.");
        }
        return completedForCar.stream()
                .filter(b -> !reviewRepository.existsByBookingId(b.getId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException("You have already reviewed all your completed bookings for this vehicle."));
    }

    private ReviewEligibilityDto checkEligibility(Long carId, User currentUser) {
        if (currentUser == null) {
            return new ReviewEligibilityDto(false, null, "Log in as a customer to submit a verified review.");
        }
        if (currentUser.getRole() != Role.USER) {
            return new ReviewEligibilityDto(false, null, "Reviews can only be submitted by customer accounts.");
        }
        List<Booking> completedForCar = bookingRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId()).stream()
                .filter(b -> b.getCar().getId().equals(carId))
                .filter(b -> b.getBookingStatus() == BookingStatus.COMPLETED)
                .toList();
        if (completedForCar.isEmpty()) {
            return new ReviewEligibilityDto(false, null, "Complete a rental booking for this vehicle to leave a verified review.");
        }
        Optional<Booking> unreviewed = completedForCar.stream()
                .filter(b -> !reviewRepository.existsByBookingId(b.getId()))
                .findFirst();
        if (unreviewed.isEmpty()) {
            return new ReviewEligibilityDto(false, null, "You have already reviewed your completed booking(s) for this vehicle.");
        }
        Long bookingId = unreviewed.get().getId();
        return new ReviewEligibilityDto(true, bookingId, "Verified renter — eligible to review Booking #" + bookingId + ".");
    }

    private ReviewSummaryDto buildSummary(List<Review> all) {
        ReviewSummaryDto summary = new ReviewSummaryDto();
        long total = all.size();
        summary.setTotalReviews(total);
        long demoCount = all.stream().filter(Review::isDemo).count();
        summary.setDemoReviewsCount(demoCount);
        summary.setRealReviewsCount(total - demoCount);

        if (total == 0) {
            summary.setAverageRating(0.0);
            summary.setSatisfactionPercentage(0);
            List<StarBucket> empty = new ArrayList<>();
            for (int s = 5; s >= 1; s--) {
                empty.add(new StarBucket(s, 0, 0));
            }
            summary.setDistribution(empty);
            summary.setHighlights(List.of());
            summary.setDrawbacks(List.of());
            return summary;
        }

        double avg = all.stream().mapToInt(Review::getRating).average().orElse(0.0);
        summary.setAverageRating(Math.round(avg * 10.0) / 10.0);

        long satisfied = all.stream().filter(r -> r.getRating() >= 4).count();
        summary.setSatisfactionPercentage((int) Math.round((satisfied * 100.0) / total));

        List<StarBucket> buckets = new ArrayList<>();
        for (int s = 5; s >= 1; s--) {
            final int star = s;
            long count = all.stream().filter(r -> r.getRating() == star).count();
            int pct = (int) Math.round((count * 100.0) / total);
            buckets.add(new StarBucket(star, count, pct));
        }
        summary.setDistribution(buckets);
        summary.setHighlights(topTags(all, true, 5));
        summary.setDrawbacks(topTags(all, false, 3));
        return summary;
    }

    private List<String> topTags(List<Review> reviews, boolean pros, int limit) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Review r : reviews) {
            String raw = pros ? r.getProsTags() : r.getConsTags();
            for (String tag : splitTags(raw)) {
                counts.merge(tag, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private Comparator<Review> comparatorFor(String sort) {
        String key = sort == null ? "relevant" : sort.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "recent" -> Comparator.comparing(Review::getCreatedAt).reversed();
            case "highest" -> Comparator.comparingInt(Review::getRating).reversed()
                    .thenComparing(Review::getCreatedAt, Comparator.reverseOrder());
            case "lowest" -> Comparator.comparingInt(Review::getRating)
                    .thenComparing(Review::getCreatedAt, Comparator.reverseOrder());
            default -> Comparator.comparing(Review::isVerifiedBooking).reversed()
                    .thenComparing(Comparator.comparingInt(Review::getHelpfulCount).reversed())
                    .thenComparing(Review::getCreatedAt, Comparator.reverseOrder());
        };
    }

    private ReviewDto toDto(Review r) {
        ReviewDto dto = new ReviewDto();
        dto.setId(r.getId());
        dto.setCarId(r.getCar().getId());
        dto.setCarName(r.getCar().getCarName());
        dto.setCarModel(r.getCar().getBrand() + " " + r.getCar().getModel());
        dto.setReviewerName(r.getReviewerName());
        dto.setAvatarInitials(initials(r.getReviewerName()));
        dto.setRating(r.getRating());
        dto.setTitle(r.getTitle());
        dto.setComment(r.getComment());
        dto.setHelpfulCount(r.getHelpfulCount());
        dto.setDemo(r.isDemo());
        dto.setVerifiedBooking(r.isVerifiedBooking());
        dto.setPros(splitTags(r.getProsTags()));
        dto.setCons(splitTags(r.getConsTags()));
        dto.setCreatedAt(r.getCreatedAt());
        return dto;
    }

    private List<String> splitTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String cleanTags(String raw) {
        List<String> list = splitTags(raw);
        return list.isEmpty() ? null : String.join(", ", list);
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) {
            return "U";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }
}
