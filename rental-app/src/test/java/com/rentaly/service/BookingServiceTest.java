package com.rentaly.service;

import com.rentaly.auth.entity.User;
import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.bookings.service.BookingService;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.shared.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
        car.setCarName("Maruti Swift");
        car.setPricePerHour(new BigDecimal("50.00"));
        car.setActive(true);
    }

    private LocalDateTime at(int plusDays, int hour, int minute) {
        return LocalDateTime.now().plusDays(plusDays)
                .withHour(hour).withMinute(minute).withSecond(0).withNano(0);
    }

    private BookingDto dto(LocalDateTime pickup, LocalDateTime ret) {
        BookingDto dto = new BookingDto();
        dto.setCarId(10L);
        dto.setPickupDatetime(pickup);
        dto.setReturnDatetime(ret);
        return dto;
    }

    private Booking existingBooking(LocalDateTime pickup, LocalDateTime ret, BookingStatus status) {
        Booking booking = new Booking();
        booking.setId(99L);
        booking.setUser(user);
        booking.setCar(car);
        booking.setPickupDatetime(pickup);
        booking.setReturnDatetime(ret);
        booking.setBookingStatus(status);
        return booking;
    }

    @Test
    void createBooking_roundsUpBillableHours_andCalculatesPrice() {
        LocalDateTime pickup = at(1, 10, 0);
        LocalDateTime ret = at(1, 13, 30);

        when(carRepository.lockById(10L)).thenReturn(car);
        when(bookingRepository.findOverlapping(eq(10L), anyList(), any(), any())).thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking booking = bookingService.createBooking(user, dto(pickup, ret));

        assertEquals(4, booking.getBillableHours());
        assertEquals(0, new BigDecimal("200.00").compareTo(booking.getTotalPrice()));
        assertEquals(0, new BigDecimal("3.50").compareTo(booking.getTotalHours()));
        assertEquals(BookingStatus.PENDING, booking.getBookingStatus());
        assertEquals(pickup, booking.getPickupDatetime());
        verify(bookingRepository).save(any(Booking.class));
    }

    @Test
    void createBooking_chargesMinimumOneHour() {
        LocalDateTime pickup = at(1, 10, 0);
        LocalDateTime ret = at(1, 10, 30);

        when(carRepository.lockById(10L)).thenReturn(car);
        when(bookingRepository.findOverlapping(eq(10L), anyList(), any(), any())).thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking booking = bookingService.createBooking(user, dto(pickup, ret));

        assertEquals(1, booking.getBillableHours());
        assertEquals(0, new BigDecimal("50.00").compareTo(booking.getTotalPrice()));
    }

    @Test
    void createBooking_pickupInPast_throwsBusinessException() {
        assertThrows(BusinessException.class, () -> bookingService.createBooking(
                user, dto(LocalDateTime.now().minusHours(2), LocalDateTime.now().plusHours(1))));
        verify(carRepository, never()).lockById(any());
    }

    @Test
    void createBooking_returnBeforePickup_throwsBusinessException() {
        assertThrows(BusinessException.class, () -> bookingService.createBooking(
                user, dto(at(5, 10, 0), at(2, 10, 0))));
    }

    @Test
    void createBooking_overlapping_throwsBusinessException() {
        LocalDateTime pickup = at(2, 10, 0);
        LocalDateTime ret = at(2, 14, 0);
        Booking overlapping = existingBooking(at(2, 9, 0), at(2, 12, 0), BookingStatus.CONFIRMED);

        when(carRepository.lockById(10L)).thenReturn(car);
        when(bookingRepository.findOverlapping(eq(10L), anyList(), any(), any()))
                .thenReturn(List.of(overlapping));

        assertThrows(BusinessException.class, () -> bookingService.createBooking(user, dto(pickup, ret)));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void createBooking_inactiveCar_throwsBusinessException() {
        car.setActive(false);
        when(carRepository.lockById(10L)).thenReturn(car);

        assertThrows(BusinessException.class,
                () -> bookingService.createBooking(user, dto(at(1, 10, 0), at(1, 12, 0))));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void cancelBooking_otherCustomersBooking_throwsBusinessException() {
        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> bookingService.cancelBooking(5L, user));
    }

    @Test
    void cancelBooking_completedBooking_throwsBusinessException() {
        Booking completed = existingBooking(at(5, 10, 0), at(5, 12, 0), BookingStatus.COMPLETED);
        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(completed));

        assertThrows(BusinessException.class, () -> bookingService.cancelBooking(5L, user));
    }

    @Test
    void cancelBooking_pendingFutureBooking_setsCancelled() {
        Booking pending = existingBooking(at(2, 10, 0), at(2, 12, 0), BookingStatus.PENDING);
        pending.setId(5L);
        when(bookingRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.cancelBooking(5L, user);

        assertEquals(BookingStatus.CANCELLED, pending.getBookingStatus());
    }

    @Test
    void confirmBooking_pendingBooking_setsConfirmed() {
        Booking pending = existingBooking(at(2, 10, 0), at(2, 12, 0), BookingStatus.PENDING);
        pending.setId(7L);
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.confirmBooking(7L);

        assertEquals(BookingStatus.CONFIRMED, pending.getBookingStatus());
    }

    @Test
    void confirmBooking_alreadyConfirmed_throwsBusinessException() {
        Booking confirmed = existingBooking(at(2, 10, 0), at(2, 12, 0), BookingStatus.CONFIRMED);
        confirmed.setId(7L);
        when(bookingRepository.findById(7L)).thenReturn(Optional.of(confirmed));

        assertThrows(BusinessException.class, () -> bookingService.confirmBooking(7L));
    }

    @Test
    void rejectBooking_pendingBooking_setsRejected() {
        Booking pending = existingBooking(at(2, 10, 0), at(2, 12, 0), BookingStatus.PENDING);
        pending.setId(9L);
        when(bookingRepository.findById(9L)).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.rejectBooking(9L);

        assertEquals(BookingStatus.REJECTED, pending.getBookingStatus());
    }

    @Test
    void completeBooking_rentalNotFinished_throwsBusinessException() {
        Booking confirmed = existingBooking(at(0, 8, 0), at(3, 8, 0), BookingStatus.CONFIRMED);
        confirmed.setId(8L);
        when(bookingRepository.findById(8L)).thenReturn(Optional.of(confirmed));

        assertThrows(BusinessException.class, () -> bookingService.completeBooking(8L));
    }

    @Test
    void completeBooking_rentalFinished_setsCompleted() {
        Booking confirmed = existingBooking(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().minusDays(4), BookingStatus.CONFIRMED);
        confirmed.setId(8L);
        when(bookingRepository.findById(8L)).thenReturn(Optional.of(confirmed));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.completeBooking(8L);

        assertEquals(BookingStatus.COMPLETED, confirmed.getBookingStatus());
    }

    @Test
    void totalCompletedRevenue_returnsRepositorySum() {
        when(bookingRepository.sumTotalPriceByStatus(BookingStatus.COMPLETED))
                .thenReturn(new BigDecimal("250.00"));

        assertEquals(0, new BigDecimal("250.00").compareTo(bookingService.totalCompletedRevenue()));
    }
}
