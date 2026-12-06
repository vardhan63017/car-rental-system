package com.rentaly.bookings.service;

import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.repository.CarRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * All booking business rules live here:
 * creating, cancelling, approving, rejecting, completing, price calculation,
 * overlap detection, ownership checks and concurrent-booking protection.
 *
 * Pricing is hourly:
 *   billableHours = ceil(actual duration in hours), minimum 1
 *   totalPrice = billableHours * pricePerHour (snapshot at booking time)
 *
 * Concurrency protection:
 *   the car row is pessimistically locked before the overlap check so two
 *   near-simultaneous requests cannot both book the same overlapping interval.
 */
@Service
@Transactional
public class BookingService {

    /** Statuses that still block a car for a given time interval. */
    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final CarRepository carRepository;

    public BookingService(BookingRepository bookingRepository, CarRepository carRepository) {
        this.bookingRepository = bookingRepository;
        this.carRepository = carRepository;
    }

    // ------------------------------------------------------------------
    // Customer actions
    // ------------------------------------------------------------------

    /**
     * Create a booking request for the current customer.
     * The status starts as PENDING and must be approved by an admin.
     */
    @Transactional
    public Booking createBooking(User user, BookingDto dto) {
        LocalDateTime pickup = dto.getPickupDatetime();
        LocalDateTime ret = dto.getReturnDatetime();
        validateDates(pickup, ret);

        // Pessimistically lock the car row so concurrent bookings serialize.
        Car car = carRepository.lockById(dto.getCarId());
        if (car == null) {
            throw new ResourceNotFoundException("Car not found.");
        }
        if (!car.isActive()) {
            throw new BusinessException("This car is currently not available for booking.");
        }

        // Server-side overlap check (never trust the browser).
        List<Booking> existing = bookingRepository
                .findOverlapping(car.getId(), ACTIVE_STATUSES, pickup, ret);
        if (!existing.isEmpty()) {
            throw new BusinessException(
                    "This car is already booked for the selected period. Please choose another time.");
        }

        BigDecimal pricePerHour = car.getPricePerHour();
        int billableHours = billableHours(pickup, ret);
        BigDecimal totalPrice = pricePerHour.multiply(BigDecimal.valueOf(billableHours))
                .setScale(2, RoundingMode.HALF_UP);

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setCar(car);
        booking.setPickupDatetime(pickup);
        booking.setReturnDatetime(ret);
        booking.setTotalHours(BigDecimal.valueOf(actualHours(pickup, ret)).setScale(2, RoundingMode.HALF_UP));
        booking.setBillableHours(billableHours);
        booking.setPricePerHourSnapshot(pricePerHour);
        booking.setTotalPrice(totalPrice);
        booking.setBookingStatus(BookingStatus.PENDING);

        return bookingRepository.save(booking);
    }

    @Transactional(readOnly = true)
    public List<Booking> getBookingsForUser(User user) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    /**
     * Load a booking that must belong to the given user.
     * Prevents a customer from reading another customer's booking.
     */
    @Transactional(readOnly = true)
    public Booking getBookingForUser(Long bookingId, User user) {
        return bookingRepository.findByIdAndUserId(bookingId, user.getId())
                .orElseThrow(() -> new BusinessException("Booking not found or you do not have access to it."));
    }

    public void cancelBooking(Long bookingId, User user) {
        Booking booking = getBookingForUser(bookingId, user);
        BookingStatus status = booking.getBookingStatus();

        if (status != BookingStatus.PENDING && status != BookingStatus.CONFIRMED) {
            throw new BusinessException("Only pending or confirmed bookings can be cancelled.");
        }
        if (booking.getPickupDatetime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("This booking has already started and cannot be cancelled.");
        }

        booking.setBookingStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    @Transactional(readOnly = true)
    public long countForUser(User user) {
        return bookingRepository.countByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public long countForUserByStatus(User user, BookingStatus status) {
        return bookingRepository.countByUserIdAndBookingStatus(user.getId(), status);
    }

    // ------------------------------------------------------------------
    // Admin actions
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Booking> getAllBookings() {
        return bookingRepository.findAllByOrderByCreatedAtDesc();
    }

    public void confirmBooking(Long bookingId) {
        Booking booking = getById(bookingId);
        requireStatus(booking, BookingStatus.PENDING, "Only pending bookings can be confirmed.");
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
    }

    public void rejectBooking(Long bookingId) {
        Booking booking = getById(bookingId);
        requireStatus(booking, BookingStatus.PENDING, "Only pending bookings can be rejected.");
        booking.setBookingStatus(BookingStatus.REJECTED);
        bookingRepository.save(booking);
    }

    public void completeBooking(Long bookingId) {
        Booking booking = getById(bookingId);
        requireStatus(booking, BookingStatus.CONFIRMED, "Only confirmed bookings can be completed.");
        if (booking.getReturnDatetime().isAfter(LocalDateTime.now())) {
            throw new BusinessException("The rental period has not ended yet.");
        }
        booking.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.save(booking);
    }

    /** Recorded rental revenue from completed bookings (not actual payment collection). */
    @Transactional(readOnly = true)
    public BigDecimal totalCompletedRevenue() {
        return bookingRepository.sumTotalPriceByStatus(BookingStatus.COMPLETED);
    }

    @Transactional(readOnly = true)
    public Booking getById(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));
    }

    @Transactional(readOnly = true)
    public long countAll() {
        return bookingRepository.count();
    }

    @Transactional(readOnly = true)
    public long countByStatus(BookingStatus status) {
        return bookingRepository.countByBookingStatus(status);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void validateDates(LocalDateTime pickup, LocalDateTime ret) {
        if (pickup == null || ret == null) {
            throw new BusinessException("Pickup and return date/time are required.");
        }
        if (pickup.isBefore(LocalDateTime.now())) {
            throw new BusinessException("Pickup date/time cannot be in the past.");
        }
        if (!ret.isAfter(pickup)) {
            throw new BusinessException("Return date/time must be after pickup date/time.");
        }
    }

    private double actualHours(LocalDateTime pickup, LocalDateTime ret) {
        return Duration.between(pickup, ret).getSeconds() / 3600.0;
    }

    private int billableHours(LocalDateTime pickup, LocalDateTime ret) {
        double hours = actualHours(pickup, ret);
        return Math.max(1, (int) Math.ceil(hours));
    }

    private void requireStatus(Booking booking, BookingStatus expected, String message) {
        if (booking.getBookingStatus() != expected) {
            throw new BusinessException(message);
        }
    }

    /** Used by tests and dashboards to know which statuses are "active". */
    public List<BookingStatus> activeStatuses() {
        return ACTIVE_STATUSES;
    }
}
