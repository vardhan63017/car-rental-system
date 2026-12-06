package com.rentaly.cars.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Form object used by the admin to add or edit a car. Pricing is hourly.
 */
public class CarDto {

    /** Only used on the edit form (so the form knows which car to update). */
    private Long id;

    @NotBlank(message = "Car name is required.")
    @Size(max = 100)
    private String carName;

    @NotBlank(message = "Brand is required.")
    @Size(max = 60)
    private String brand;

    @NotBlank(message = "Model is required.")
    @Size(max = 60)
    private String model;

    @NotBlank(message = "Registration number is required.")
    @Size(max = 30)
    private String registrationNumber;

    @NotBlank(message = "Description is required.")
    @Size(max = 1000)
    private String description;

    @NotNull(message = "Price per hour is required.")
    @DecimalMin(value = "0.01", message = "Price per hour must be greater than zero.")
    @Digits(integer = 8, fraction = 2, message = "Price must have at most 2 decimal places.")
    private BigDecimal pricePerHour;

    @Size(max = 500)
    private String imageUrl;

    @NotNull(message = "Seating capacity is required.")
    @Min(value = 1, message = "Seating capacity must be at least 1.")
    @Max(value = 60, message = "Seating capacity looks too large.")
    private Integer seatingCapacity;

    @NotBlank(message = "Fuel type is required.")
    private String fuelType;

    @NotBlank(message = "Transmission is required.")
    private String transmission;

    @Size(max = 40)
    private String category;

    @Min(value = 1990, message = "Manufacturing year looks too old.")
    @Max(value = 2030, message = "Manufacturing year looks invalid.")
    private Integer manufacturingYear;

    @Size(max = 40)
    private String mileage;

    /** Checkbox on the form. Defaults to true for a new car. */
    private boolean active = true;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCarName() {
        return carName;
    }

    public void setCarName(String carName) {
        this.carName = carName;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPricePerHour() {
        return pricePerHour;
    }

    public void setPricePerHour(BigDecimal pricePerHour) {
        this.pricePerHour = pricePerHour;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Integer getSeatingCapacity() {
        return seatingCapacity;
    }

    public void setSeatingCapacity(Integer seatingCapacity) {
        this.seatingCapacity = seatingCapacity;
    }

    public String getFuelType() {
        return fuelType;
    }

    public void setFuelType(String fuelType) {
        this.fuelType = fuelType;
    }

    public String getTransmission() {
        return transmission;
    }

    public void setTransmission(String transmission) {
        this.transmission = transmission;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Integer getManufacturingYear() {
        return manufacturingYear;
    }

    public void setManufacturingYear(Integer manufacturingYear) {
        this.manufacturingYear = manufacturingYear;
    }

    public String getMileage() {
        return mileage;
    }

    public void setMileage(String mileage) {
        this.mileage = mileage;
    }
}
