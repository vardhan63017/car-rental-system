package com.rentaly.reviews.dto;

import java.util.List;

public class ReviewSummaryDto {

    private double averageRating;
    private long totalReviews;
    private long demoReviewsCount;
    private long realReviewsCount;
    private int satisfactionPercentage;
    private List<StarBucket> distribution;
    private List<String> highlights;
    private List<String> drawbacks;

    public static class StarBucket {
        private int stars;
        private long count;
        private int percentage;

        public StarBucket() {
        }

        public StarBucket(int stars, long count, int percentage) {
            this.stars = stars;
            this.count = count;
            this.percentage = percentage;
        }

        public int getStars() {
            return stars;
        }

        public void setStars(int stars) {
            this.stars = stars;
        }

        public long getCount() {
            return count;
        }

        public void setCount(long count) {
            this.count = count;
        }

        public int getPercentage() {
            return percentage;
        }

        public void setPercentage(int percentage) {
            this.percentage = percentage;
        }
    }

    public double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(double averageRating) {
        this.averageRating = averageRating;
    }

    public long getTotalReviews() {
        return totalReviews;
    }

    public void setTotalReviews(long totalReviews) {
        this.totalReviews = totalReviews;
    }

    public long getDemoReviewsCount() {
        return demoReviewsCount;
    }

    public void setDemoReviewsCount(long demoReviewsCount) {
        this.demoReviewsCount = demoReviewsCount;
    }

    public long getRealReviewsCount() {
        return realReviewsCount;
    }

    public void setRealReviewsCount(long realReviewsCount) {
        this.realReviewsCount = realReviewsCount;
    }

    public int getSatisfactionPercentage() {
        return satisfactionPercentage;
    }

    public void setSatisfactionPercentage(int satisfactionPercentage) {
        this.satisfactionPercentage = satisfactionPercentage;
    }

    public List<StarBucket> getDistribution() {
        return distribution;
    }

    public void setDistribution(List<StarBucket> distribution) {
        this.distribution = distribution;
    }

    public List<String> getHighlights() {
        return highlights;
    }

    public void setHighlights(List<String> highlights) {
        this.highlights = highlights;
    }

    public List<String> getDrawbacks() {
        return drawbacks;
    }

    public void setDrawbacks(List<String> drawbacks) {
        this.drawbacks = drawbacks;
    }
}
