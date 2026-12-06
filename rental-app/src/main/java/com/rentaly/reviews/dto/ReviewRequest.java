package com.rentaly.reviews.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ReviewRequest {

    @NotNull(message = "Please select a star rating from 1 to 5.")
    @Min(value = 1, message = "Rating must be at least 1 star.")
    @Max(value = 5, message = "Rating cannot exceed 5 stars.")
    private Integer rating;

    @NotBlank(message = "Please enter a review title.")
    @Size(max = 150, message = "Review title must be at most 150 characters.")
    private String title;

    @NotBlank(message = "Please write your feedback.")
    @Size(min = 10, max = 2000, message = "Review feedback must be between 10 and 2000 characters.")
    private String comment;

    private Long bookingId;

    @Size(max = 300)
    private String prosTags;

    @Size(max = 300)
    private String consTags;

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getProsTags() {
        return prosTags;
    }

    public void setProsTags(String prosTags) {
        this.prosTags = prosTags;
    }

    public String getConsTags() {
        return consTags;
    }

    public void setConsTags(String consTags) {
        this.consTags = consTags;
    }
}
