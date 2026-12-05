package com.rentaly.service;

import com.rentaly.dto.BookingDto;
import com.rentaly.entity.Booking;
import com.rentaly.entity.BookingStatus;
import com.rentaly.entity.Car;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.repository.BookingRepository;
import com.rentaly.repository.CarRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private CarRepository carRepository;

    @InjectMocks
    private BookingService bookingService;

    private User user;
    private Car car;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("user@example.com");

        car = new Car();
        car.setId(10L);
        car.setCarName("Toyota Camry");
        car.setPricePerDay(new BigDecimal("50.00"));
        car.setAvailabilityStatus(true);
    }

    private BookingDto dto(LocalDate pickup, LocalDate ret) {
        BookingDto dto = new BookingDto();
        dto.setCarId(10L);
        dto.setPickupDate(pickup);
        dto.setReturnDate(ret);
        return dto;
    }

    private Booking existingBooking(LocalDate pickup, LocalDate ret, BookingStatus status) {
        Booking booking = new Booking();
        booking.setId(99L);
        booking.setUser(user);
        booking.setCar(car);
        booking.setPickupDate(pickup);
        booking.setReturnDate(ret);
        booking.setBookingStatus(status);
        return booking;
    }

    @Test
    void createBooking_calculatesTotalDaysAndPrice() {
        LocalDate pickup = LocalDate.now().plusDays(1);
        LocalDate ret = LocalDate.now().plusDays(5);

        when(carRepository.findById(10L)).thenReturn(Optional.of(car));
        when(bookingRepository.findByCarIdAndBookingStatusIn(eq(10L), anyList())).thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Booking booking = bookingService.createBooking(user, dto(pickup, ret));

        assertEquals(4, booking.getTotalDays());
        assertEquals(0, new BigDecimal("200.00").compareTo(booking.getTotalPrice()));
        assertEquals(BookingStatus.PENDING, booking.getBookingStatus());
        assertEquals(pickup, booking.getPickupDate());
        verify(bookingRepository).save(any(Booking.class));
    }

    @Test
    void createBooking_pickupInPast_throwsBusinessException() {
        LocalDate pickup = LocalDate.now().minusDays(1);
        LocalDate ret = LocalDate.now().plusDays(2);

        assertThrows(BusinessException.class,
                () -> bookingService.createBooking(user, dto(pickup, ret)));
    }

    @Test
    void createBooking_returnBeforePickup_throwsBusinessException() {
        LocalDate pickup = LocalDate.now().plusDays(5);
        LocalDate ret = LocalDate.now().plusDays(2);

        assertThrows(BusinessException.class,
                () -> bookingService.createBooking(user, dto(pickup, ret)));
    }

    @Test
    void createBooking_overlappingDates_throwsBusinessException() {
        LocalDate pickup = LocalDate.now().plusDays(2);
        LocalDate ret = LocalDate.now().plusDays(4);

        Booking overlapping = existingBooking(
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), BookingStatus.CONFIRMED);

        when(carRepository.findById(10L)).thenReturn(Optional.of(car));
        when(bookingRepository.findByCarIdAndBookingStatusIn(eq(10L), anyList()))
                .thenReturn(List.of(overlapping));

        assertThrows(BusinessException.class,
                () -> bookingService.createBooking(user, dto(pickup, ret)));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void createBooking_unavailableCar_throwsBusinessException() {
        car.setAvailabilityStatus(false);
        LocalDate pickup = LocalDate.now().plusDays(1);
        LocalDate ret = LocalDate.now().plusDays(3);

        when(carRepository.findById(10L)).thenReturn(Optional.of(car));

        assertThrows(BusinessException.class,
                () -> bookingService.createBooking(user, dto(pickup, ret)));
    }

    @Test
    void cancelBooking_otherCustomersBooking_throwsBusinessException() {
        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> bookingService.cancelBooking(5L, user));
    }

    @Test
    void cancelBooking_completedBooking_throwsBusinessException() {
        Booking completed = existingBooking(
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(1), BookingStatus.COMPLETED);

        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(completed));

        assertThrows(BusinessException.class, () -> bookingService.cancelBooking(5L, user));
    }

    @Test
    void cancelBooking_pendingFutureBooking_setsCancelled() {
        Booking pending = existingBooking(
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), BookingStatus.PENDING);
        pending.setId(5L);

        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        bookingService.cancelBooking(5L, user);

        assertEquals(BookingStatus.CANCELLED, pending.getBookingStatus());
    }

    @Test
    void confirmBooking_pendingBooking_setsConfirmed() {
        Booking pending = existingBooking(
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), BookingStatus.PENDING);
        pending.setId(7L);

        when(bookingRepository.findById(7L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        bookingService.confirmBooking(7L);

        assertEquals(BookingStatus.CONFIRMED, pending.getBookingStatus());
    }

    @Test
    void confirmBooking_alreadyConfirmed_throwsBusinessException() {
        Booking confirmed = existingBooking(
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), BookingStatus.CONFIRMED);
        confirmed.setId(7L);

        when(bookingRepository.findById(7L)).thenReturn(Optional.of(confirmed));

        assertThrows(BusinessException.class, () -> bookingService.confirmBooking(7L));
    }

    @Test
    void completeBooking_rentalNotFinished_throwsBusinessException() {
        Booking confirmed = existingBooking(
                LocalDate.now(), LocalDate.now().plusDays(3), BookingStatus.CONFIRMED);
        confirmed.setId(8L);

        when(bookingRepository.findById(8L)).thenReturn(Optional.of(confirmed));

        assertThrows(BusinessException.class, () -> bookingService.completeBooking(8L));
    }

    @Test
    void completeBooking_rentalFinished_setsCompleted() {
        Booking confirmed = existingBooking(
                LocalDate.now().minusDays(5), LocalDate.now().minusDays(1), BookingStatus.CONFIRMED);
        confirmed.setId(8L);

        when(bookingRepository.findById(8L)).thenReturn(Optional.of(confirmed));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        bookingService.completeBooking(8L);

        assertEquals(BookingStatus.COMPLETED, confirmed.getBookingStatus());
    }
}
