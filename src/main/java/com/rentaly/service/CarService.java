package com.rentaly.service;

import com.rentaly.dto.CarDto;
import com.rentaly.entity.BookingStatus;
import com.rentaly.entity.Car;
import com.rentaly.exception.BusinessException;
import com.rentaly.exception.ResourceNotFoundException;
import com.rentaly.repository.BookingRepository;
import com.rentaly.repository.CarRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything that has to do with cars.
 */
@Service
@Transactional
public class CarService {

    /** Bookings in these states still "hold" the car. */
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private static final String DEFAULT_IMAGE =
            "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

    private final CarRepository carRepository;
    private final BookingRepository bookingRepository;

    public CarService(CarRepository carRepository, BookingRepository bookingRepository) {
        this.carRepository = carRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public List<Car> getAllCars() {
        return carRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Car> getAvailableCars() {
        return carRepository.findByAvailabilityStatusTrue();
    }

    @Transactional(readOnly = true)
    public Car getById(Long id) {
        return carRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Car not found."));
    }

    /**
     * Search + filter used by the customer "Browse cars" page.
     * Only available cars are returned.
     */
    @Transactional(readOnly = true)
    public List<Car> search(String keyword, String fuelType, BigDecimal maxPrice) {
        String keywordLower = keyword == null ? "" : keyword.trim().toLowerCase();
        String fuelLower = fuelType == null ? "" : fuelType.trim().toLowerCase();

        return carRepository.findByAvailabilityStatusTrue().stream()
                .filter(car -> keywordLower.isEmpty()
                        || car.getCarName().toLowerCase().contains(keywordLower)
                        || car.getBrand().toLowerCase().contains(keywordLower))
                .filter(car -> fuelLower.isEmpty()
                        || car.getFuelType().toLowerCase().equals(fuelLower))
                .filter(car -> maxPrice == null
                        || car.getPricePerDay().compareTo(maxPrice) <= 0)
                .toList();
    }

    public Car create(CarDto dto) {
        String registration = dto.getRegistrationNumber().trim();
        if (carRepository.existsByRegistrationNumber(registration)) {
            throw new BusinessException("A car with this registration number already exists.");
        }

        Car car = new Car();
        applyDto(car, dto);
        return carRepository.save(car);
    }

    public Car update(Long id, CarDto dto) {
        Car car = getById(id);
        String registration = dto.getRegistrationNumber().trim();

        carRepository.findByRegistrationNumber(registration).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new BusinessException("A car with this registration number already exists.");
            }
        });

        applyDto(car, dto);
        return carRepository.save(car);
    }

    public void delete(Long id) {
        Car car = getById(id);
        if (bookingRepository.existsByCarIdAndBookingStatusIn(id, ACTIVE_BOOKING_STATUSES)) {
            throw new BusinessException("This car has active bookings and cannot be deleted.");
        }
        carRepository.delete(car);
    }

    /** Copy the form values onto a Car entity. */
    private void applyDto(Car car, CarDto dto) {
        car.setCarName(dto.getCarName().trim());
        car.setBrand(dto.getBrand().trim());
        car.setModel(dto.getModel().trim());
        car.setRegistrationNumber(dto.getRegistrationNumber().trim());
        car.setDescription(dto.getDescription().trim());
        car.setPricePerDay(dto.getPricePerDay());
        car.setImageUrl(dto.getImageUrl() == null || dto.getImageUrl().isBlank()
                ? DEFAULT_IMAGE
                : dto.getImageUrl().trim());
        car.setSeatingCapacity(dto.getSeatingCapacity());
        car.setFuelType(dto.getFuelType());
        car.setTransmission(dto.getTransmission());
        car.setAvailabilityStatus(dto.isAvailabilityStatus());
    }

    /** Convert an entity into the admin form object (used by the edit page). */
    @Transactional(readOnly = true)
    public CarDto toDto(Car car) {
        CarDto dto = new CarDto();
        dto.setId(car.getId());
        dto.setCarName(car.getCarName());
        dto.setBrand(car.getBrand());
        dto.setModel(car.getModel());
        dto.setRegistrationNumber(car.getRegistrationNumber());
        dto.setDescription(car.getDescription());
        dto.setPricePerDay(car.getPricePerDay());
        dto.setImageUrl(car.getImageUrl());
        dto.setSeatingCapacity(car.getSeatingCapacity());
        dto.setFuelType(car.getFuelType());
        dto.setTransmission(car.getTransmission());
        dto.setAvailabilityStatus(car.isAvailabilityStatus());
        return dto;
    }
}
