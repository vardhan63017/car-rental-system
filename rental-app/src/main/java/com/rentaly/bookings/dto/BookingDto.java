package com.rentaly.bookings.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

import java.time.LocalDateTime;

/**
 * Form object used when a customer requests an hourly booking.
 */
public class BookingDto {

    @NotNull(message = "Please choose a car.")
    private Long carId;

    @NotNull(message = "Pickup date/time is required.")
    @DateTimeFormat(iso = ISO.DATE_TIME)
    private LocalDateTime pickupDatetime;

    @NotNull(message = "Return date/time is required.")
    @DateTimeFormat(iso = ISO.DATE_TIME)
    private LocalDateTime returnDatetime;

    public Long getCarId() {
        return carId;
    }

    public void setCarId(Long carId) {
        this.carId = carId;
    }

    public LocalDateTime getPickupDatetime() {
        return pickupDatetime;
    }

    public void setPickupDatetime(LocalDateTime pickupDatetime) {
        this.pickupDatetime = pickupDatetime;
    }

    public LocalDateTime getReturnDatetime() {
        return returnDatetime;
    }

    public void setReturnDatetime(LocalDateTime returnDatetime) {
        this.returnDatetime = returnDatetime;
    }
}
