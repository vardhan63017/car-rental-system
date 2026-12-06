package com.rentaly.cars.service;

import com.rentaly.cars.dto.CarDto;
import com.rentaly.cars.dto.CarImageDto;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.entity.CarImage;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.repository.CarImageRepository;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.reviews.repository.ReviewRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Everything that has to do with cars: catalog, gallery metadata, ratings enrichment,
 * and relevant recommendations. Pricing is hourly.
 */
@Service
@Transactional
public class CarService {

    /** Bookings in these states still "hold" the car. */
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    public static final String DEFAULT_IMAGE = "/images/cars/fallback-car.svg";

    private final CarRepository carRepository;
    private final BookingRepository bookingRepository;
    private final CarImageRepository carImageRepository;
    private final ReviewRepository reviewRepository;

    public CarService(CarRepository carRepository, BookingRepository bookingRepository) {
        this(carRepository, bookingRepository, null, null);
    }

    @Autowired
    public CarService(CarRepository carRepository,
                      BookingRepository bookingRepository,
                      CarImageRepository carImageRepository,
                      ReviewRepository reviewRepository) {
        this.carRepository = carRepository;
        this.bookingRepository = bookingRepository;
        this.carImageRepository = carImageRepository;
        this.reviewRepository = reviewRepository;
    }

    @Transactional(readOnly = true)
    public List<Car> getAllCars() {
        return enrichRatings(carRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<Car> getAvailableCars() {
        return enrichRatings(carRepository.findByActiveTrue());
    }

    @Transactional(readOnly = true)
    public Car getById(Long id) {
        Car car = carRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Car not found."));
        enrichRatings(List.of(car));
        return car;
    }

    /**
     * Search + filter used by the customer "Browse cars" page.
     * Only active cars are returned.
     */
    @Transactional(readOnly = true)
    public List<Car> search(String keyword, String fuelType, BigDecimal maxPrice) {
        String keywordLower = keyword == null ? "" : keyword.trim().toLowerCase();
        String fuelLower = fuelType == null ? "" : fuelType.trim().toLowerCase();

        List<Car> matches = carRepository.findByActiveTrue().stream()
                .filter(car -> keywordLower.isEmpty()
                        || (car.getCarName() != null && car.getCarName().toLowerCase().contains(keywordLower))
                        || (car.getBrand() != null && car.getBrand().toLowerCase().contains(keywordLower))
                        || (car.getModel() != null && car.getModel().toLowerCase().contains(keywordLower))
                        || (car.getCategory() != null && car.getCategory().toLowerCase().contains(keywordLower)))
                .filter(car -> fuelLower.isEmpty()
                        || (car.getFuelType() != null && car.getFuelType().toLowerCase().equals(fuelLower)))
                .filter(car -> maxPrice == null
                        || car.getPricePerHour().compareTo(maxPrice) <= 0)
                .toList();
        return enrichRatings(matches);
    }

    @Transactional(readOnly = true)
    public List<CarImageDto> getImagesForCar(Long carId) {
        Car car = getById(carId);
        if (carImageRepository != null) {
            List<CarImage> images = carImageRepository.findByCarIdOrderByDisplayOrderAsc(carId);
            if (!images.isEmpty()) {
                return images.stream().map(img -> toImageDto(car, img)).toList();
            }
        }
        CarImageDto fallback = new CarImageDto();
        fallback.setId(0L);
        fallback.setCarId(car.getId());
        fallback.setVehicleName(car.getBrand() + " " + car.getCarName());
        fallback.setImageUrl(car.getImageUrl() != null && !car.getImageUrl().isBlank()
                ? car.getImageUrl()
                : DEFAULT_IMAGE);
        fallback.setViewType("Primary");
        fallback.setSourceWebsite("Fleet Catalog");
        fallback.setDescription(car.getBrand() + " " + car.getModel());
        fallback.setDisplayOrder(0);
        return List.of(fallback);
    }

    /**
     * Recommend up to 4 relevant active cars based on category, price, seating,
     * fuel type, transmission, customer rating, and availability for the chosen dates.
     */
    @Transactional(readOnly = true)
    public List<Car> getRecommendations(Long carId, LocalDateTime pickup, LocalDateTime ret) {
        Car target = getById(carId);
        List<Car> candidates = enrichRatings(carRepository.findByActiveTrue()).stream()
                .filter(c -> !c.getId().equals(carId))
                .filter(c -> isAvailableForRange(c.getId(), pickup, ret))
                .toList();

        return candidates.stream()
                .sorted(Comparator
                        .comparingDouble((Car c) -> scoreRecommendation(target, c)).reversed()
                        .thenComparing(Car::getPricePerHour))
                .limit(4)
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

        Car existing = carRepository.findByRegistrationNumber(registration);
        if (existing != null && !existing.getId().equals(id)) {
            throw new BusinessException("A car with this registration number already exists.");
        }

        applyDto(car, dto);
        return carRepository.save(car);
    }

    public void delete(Long id) {
        Car car = getById(id);
        if (!bookingRepository.findByCarIdAndBookingStatusIn(id, ACTIVE_BOOKING_STATUSES).isEmpty()) {
            throw new BusinessException("This car has active bookings and cannot be deleted.");
        }
        if (carImageRepository != null) {
            carImageRepository.deleteByCarId(id);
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
        car.setPricePerHour(dto.getPricePerHour());
        car.setImageUrl(dto.getImageUrl() == null || dto.getImageUrl().isBlank()
                ? DEFAULT_IMAGE
                : dto.getImageUrl().trim());
        car.setSeatingCapacity(dto.getSeatingCapacity());
        car.setFuelType(dto.getFuelType());
        car.setTransmission(dto.getTransmission());
        car.setCategory(dto.getCategory() == null || dto.getCategory().isBlank() ? null : dto.getCategory().trim());
        car.setManufacturingYear(dto.getManufacturingYear());
        car.setMileage(dto.getMileage() == null || dto.getMileage().isBlank() ? null : dto.getMileage().trim());
        car.setActive(dto.isActive());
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
        dto.setPricePerHour(car.getPricePerHour());
        dto.setImageUrl(car.getImageUrl());
        dto.setSeatingCapacity(car.getSeatingCapacity());
        dto.setFuelType(car.getFuelType());
        dto.setTransmission(car.getTransmission());
        dto.setCategory(car.getCategory());
        dto.setManufacturingYear(car.getManufacturingYear());
        dto.setMileage(car.getMileage());
        dto.setActive(car.isActive());
        return dto;
    }

    private List<Car> enrichRatings(List<Car> cars) {
        if (cars.isEmpty() || reviewRepository == null) {
            return cars;
        }
        Map<Long, double[]> stats = new HashMap<>();
        for (Object[] row : reviewRepository.summarizeRatingsByCar()) {
            Long id = (Long) row[0];
            Double avg = row[1] == null ? 0.0 : ((Number) row[1]).doubleValue();
            Long count = row[2] == null ? 0L : ((Number) row[2]).longValue();
            stats.put(id, new double[]{Math.round(avg * 10.0) / 10.0, count});
        }
        for (Car car : cars) {
            double[] entry = stats.get(car.getId());
            if (entry != null) {
                car.setAverageRating(entry[0]);
                car.setReviewCount((long) entry[1]);
            } else {
                car.setAverageRating(0.0);
                car.setReviewCount(0L);
            }
        }
        return cars;
    }

    private boolean isAvailableForRange(Long carId, LocalDateTime pickup, LocalDateTime ret) {
        if (pickup == null || ret == null || !ret.isAfter(pickup)) {
            return true;
        }
        return bookingRepository.findOverlapping(carId, ACTIVE_BOOKING_STATUSES, pickup, ret).isEmpty();
    }

    private double scoreRecommendation(Car target, Car candidate) {
        double score = 0.0;
        if (target.getCategory() != null && target.getCategory().equalsIgnoreCase(candidate.getCategory())) {
            score += 40.0;
        }
        if (target.getPricePerHour() != null && candidate.getPricePerHour() != null
                && target.getPricePerHour().compareTo(BigDecimal.ZERO) > 0) {
            double p1 = target.getPricePerHour().doubleValue();
            double p2 = candidate.getPricePerHour().doubleValue();
            double ratio = Math.abs(p1 - p2) / p1;
            if (ratio <= 0.20) {
                score += 25.0;
            } else if (ratio <= 0.40) {
                score += 15.0;
            } else if (ratio <= 0.65) {
                score += 5.0;
            }
        }
        if (target.getSeatingCapacity() == candidate.getSeatingCapacity()) {
            score += 15.0;
        } else if (Math.abs(target.getSeatingCapacity() - candidate.getSeatingCapacity()) == 1) {
            score += 5.0;
        }
        if (target.getFuelType() != null && target.getFuelType().equalsIgnoreCase(candidate.getFuelType())) {
            score += 10.0;
        }
        if (target.getTransmission() != null && target.getTransmission().equalsIgnoreCase(candidate.getTransmission())) {
            score += 10.0;
        }
        if (candidate.getAverageRating() != null && candidate.getReviewCount() != null && candidate.getReviewCount() > 0) {
            score += candidate.getAverageRating() * 3.0;
        }
        return score;
    }

    private CarImageDto toImageDto(Car car, CarImage img) {
        CarImageDto dto = new CarImageDto();
        dto.setId(img.getId());
        dto.setCarId(car.getId());
        dto.setVehicleName(car.getBrand() + " " + car.getCarName());
        dto.setImageUrl(img.getImageUrl());
        dto.setViewType(img.getViewType());
        dto.setSourceWebsite(img.getSourceWebsite());
        dto.setSourceUrl(img.getSourceUrl());
        dto.setAttribution(img.getAttribution());
        dto.setDescription(img.getDescription());
        dto.setDisplayOrder(img.getDisplayOrder());
        return dto;
    }
}
