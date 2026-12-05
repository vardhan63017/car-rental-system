package com.rentaly.service;

import com.rentaly.dto.BookingDto;
import com.rentaly.entity.Booking;
import com.rentaly.entity.BookingStatus;
import com.rentaly.entity.Car;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.exception.ResourceNotFoundException;
import com.rentaly.repository.BookingRepository;
import com.rentaly.repository.CarRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;

/**
 * All booking business rules live here:
 * creating, cancelling, approving, rejecting, completing, price calculation,
 * overlap detection and ownership checks.
 */
@Service
@Transactional
public class BookingService {

    /** Statuses that block a car for a given date range. */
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
    public Booking createBooking(User user, BookingDto dto) {
        LocalDate pickup = dto.getPickupDate();
        LocalDate ret = dto.getReturnDate();
        validateDates(pickup, ret);

        Car car = carRepository.findById(dto.getCarId())
                .orElseThrow(() -> new ResourceNotFoundException("Car not found."));

        if (!car.isAvailabilityStatus()) {
            throw new BusinessException("This car is currently not available for booking.");
        }

        // Server-side overlap check (never trust the browser).
        List<Booking> existing = bookingRepository
                .findByCarIdAndBookingStatusIn(car.getId(), ACTIVE_STATUSES);
        for (Booking other : existing) {
            boolean overlaps = !(pickup.isAfter(other.getReturnDate())
                    || ret.isBefore(other.getPickupDate()));
            if (overlaps) {
                throw new BusinessException(
                        "This car is already booked for the selected dates. Please choose another period.");
            }
        }

        long totalDays = ChronoUnit.DAYS.between(pickup, ret);
        BigDecimal totalPrice = car.getPricePerDay().multiply(BigDecimal.valueOf(totalDays));

        Booking booking = new Booking();
        booking.setUser(user);
        booking.setCar(car);
        booking.setPickupDate(pickup);
        booking.setReturnDate(ret);
        booking.setTotalDays(totalDays);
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
     * Prevents a customer from reading another customer's booking by changing
     * the id in the URL.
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
        if (booking.getPickupDate().isBefore(LocalDate.now())) {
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
        if (booking.getReturnDate().isAfter(LocalDate.now())) {
            throw new BusinessException("The rental period has not ended yet.");
        }
        booking.setBookingStatus(BookingStatus.COMPLETED);
        bookingRepository.save(booking);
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

    private void validateDates(LocalDate pickup, LocalDate ret) {
        if (pickup == null || ret == null) {
            throw new BusinessException("Pickup and return dates are required.");
        }
        if (pickup.isBefore(LocalDate.now())) {
            throw new BusinessException("Pickup date cannot be in the past.");
        }
        if (!ret.isAfter(pickup)) {
            throw new BusinessException("Return date must be after the pickup date.");
        }
    }

    private void requireStatus(Booking booking, BookingStatus expected, String message) {
        if (booking.getBookingStatus() != expected) {
            throw new BusinessException(message);
        }
    }

    /** Used by tests and dashboards to know which statuses are "active". */
    public static Collection<BookingStatus> activeStatuses() {
        return ACTIVE_STATUSES;
    }
}
