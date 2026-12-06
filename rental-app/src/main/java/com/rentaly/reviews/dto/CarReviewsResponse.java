package com.rentaly.reviews.dto;

import java.util.List;

public class CarReviewsResponse {

    private ReviewSummaryDto summary;
    private List<ReviewDto> reviews;
    private ReviewEligibilityDto eligibility;

    public static class ReviewEligibilityDto {
        private boolean canReview;
        private Long eligibleBookingId;
        private String reason;

        public ReviewEligibilityDto() {
        }

        public ReviewEligibilityDto(boolean canReview, Long eligibleBookingId, String reason) {
            this.canReview = canReview;
            this.eligibleBookingId = eligibleBookingId;
            this.reason = reason;
        }

        public boolean isCanReview() {
            return canReview;
        }

        public void setCanReview(boolean canReview) {
            this.canReview = canReview;
        }

        public Long getEligibleBookingId() {
            return eligibleBookingId;
        }

        public void setEligibleBookingId(Long eligibleBookingId) {
            this.eligibleBookingId = eligibleBookingId;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }

    public ReviewSummaryDto getSummary() {
        return summary;
    }

    public void setSummary(ReviewSummaryDto summary) {
        this.summary = summary;
    }

    public List<ReviewDto> getReviews() {
        return reviews;
    }

    public void setReviews(List<ReviewDto> reviews) {
        this.reviews = reviews;
    }

    public ReviewEligibilityDto getEligibility() {
        return eligibility;
    }

    public void setEligibility(ReviewEligibilityDto eligibility) {
        this.eligibility = eligibility;
    }
}
