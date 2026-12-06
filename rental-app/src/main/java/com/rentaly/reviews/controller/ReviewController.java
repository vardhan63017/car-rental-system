package com.rentaly.reviews.controller;

import com.rentaly.reviews.dto.CarReviewsResponse;
import com.rentaly.reviews.dto.ReviewDto;
import com.rentaly.reviews.dto.ReviewRequest;
import com.rentaly.auth.entity.User;
import com.rentaly.reviews.service.ReviewService;
import com.rentaly.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer review, rating summary, and helpful-vote endpoints.
 */
@RestController
public class ReviewController {

    private final ReviewService reviewService;
    private final UserService userService;

    public ReviewController(ReviewService reviewService, UserService userService) {
        this.reviewService = reviewService;
        this.userService = userService;
    }

    @GetMapping("/api/cars/{carId}/reviews")
    public CarReviewsResponse getReviews(
            @PathVariable Long carId,
            @RequestParam(defaultValue = "relevant") String sort,
            @RequestParam(required = false) Integer rating,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = userDetails != null ? userService.findByEmail(userDetails.getUsername()) : null;
        return reviewService.getReviewsForCar(carId, sort, rating, currentUser);
    }

    @PostMapping("/api/cars/{carId}/reviews")
    public ResponseEntity<ReviewDto> submitReview(
            @PathVariable Long carId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = userService.findByEmail(userDetails.getUsername());
        ReviewDto created = reviewService.submitReview(carId, user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/api/reviews/{reviewId}/helpful")
    public ReviewDto markHelpful(@PathVariable Long reviewId) {
        return reviewService.markHelpful(reviewId);
    }
}
