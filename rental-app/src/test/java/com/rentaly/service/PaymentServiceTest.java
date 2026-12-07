package com.rentaly.service;

import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.bookings.service.BookingService;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.payments.dto.PaymentResponse;
import com.rentaly.payments.dto.PaymentSubmitRequest;
import com.rentaly.payments.entity.Payment;
import com.rentaly.payments.entity.PaymentStatus;
import com.rentaly.payments.repository.PaymentRepository;
import com.rentaly.payments.service.PaymentService;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private CarRepository carRepository;
    @Mock
    private BookingService bookingService;

    @InjectMocks
    private PaymentService paymentService;

    private User user;
    private Car car;
    private Booking booking;
    private Payment pendingPayment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(5L);
        user.setFullName("Rohan Verma");
        user.setEmail("rohan@example.com");
        user.setRole(Role.USER);

        car = new Car();
        car.setId(2L);
        car.setBrand("Hyundai");
        car.setCarName("Hyundai Creta");
        car.setModel("Creta SX");
        car.setPricePerHour(new BigDecimal("95.00"));
        car.setActive(true);

        booking = new Booking();
        booking.setId(20L);
        booking.setUser(user);
        booking.setCar(car);
        booking.setPickupDatetime(LocalDateTime.now().plusDays(1));
        booking.setReturnDatetime(LocalDateTime.now().plusDays(1).plusHours(3));
        booking.setBillableHours(3);
        booking.setPricePerHourSnapshot(new BigDecimal("95.00"));
        booking.setTotalPrice(new BigDecimal("285.00"));
        booking.setBookingStatus(BookingStatus.PENDING);

        pendingPayment = new Payment();
        pendingPayment.setId(30L);
        pendingPayment.setBooking(booking);
        pendingPayment.setUser(user);
        pendingPayment.setCar(car);
        pendingPayment.setAmount(new BigDecimal("285.00"));
        pendingPayment.setPaymentMethod("MOCK_UPI_QR");
        pendingPayment.setPaymentMode("DEMO_STATIC_QR");
        pendingPayment.setPaymentStatus(PaymentStatus.PENDING);
        pendingPayment.setCreatedAt(LocalDateTime.now());
        pendingPayment.setExpiresAt(LocalDateTime.now().plusMinutes(5));
    }

    @Test
    void initiatePayment_createsPendingBookingAndFiveMinuteSession() {
        BookingDto dto = new BookingDto();
        dto.setCarId(2L);
        dto.setPickupDatetime(booking.getPickupDatetime());
        dto.setReturnDatetime(booking.getReturnDatetime());

        when(paymentRepository.findByPaymentStatusAndExpiresAtBefore(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of());
        when(bookingService.createBooking(user, dto)).thenReturn(booking);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(30L);
            return p;
        });

        PaymentResponse res = paymentService.initiatePayment(user, dto);

        assertEquals("PENDING", res.getPaymentStatus());
        assertEquals("PENDING", res.getBookingStatus());
        assertEquals(0, new BigDecimal("285.00").compareTo(res.getAmount()));
        assertEquals(PaymentService.DEMO_NOTICE, res.getDemoNotice());
    }

    @Test
    void submitPayment_valid12DigitUtr_confirmsBookingAndGeneratesTxnId() {
        PaymentSubmitRequest req = new PaymentSubmitRequest();
        req.setUpiReferenceId("123456789012");

        when(paymentRepository.findByPaymentStatusAndExpiresAtBefore(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of());
        when(paymentRepository.findByIdAndUserId(30L, 5L)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.existsByUpiReferenceId("123456789012")).thenReturn(false);
        when(paymentRepository.existsByBookingIdAndPaymentStatus(20L, PaymentStatus.SUCCESS)).thenReturn(false);
        when(carRepository.lockById(2L)).thenReturn(car);
        when(bookingRepository.findOverlapping(eq(2L), anyList(), any(), any())).thenReturn(List.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse res = paymentService.submitPayment(30L, user, req);

        assertEquals("SUCCESS", res.getPaymentStatus());
        assertEquals("CONFIRMED", res.getBookingStatus());
        assertEquals("123456789012", res.getUpiReferenceId());
        assertNotNull(res.getTransactionId());
        assertTrue(res.getTransactionId().startsWith("MOCK-TXN-"));
    }

    @Test
    void submitPayment_invalidOrDuplicateUtr_throwsBusinessException() {
        when(paymentRepository.findByPaymentStatusAndExpiresAtBefore(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of());
        when(paymentRepository.findByIdAndUserId(30L, 5L)).thenReturn(Optional.of(pendingPayment));

        PaymentSubmitRequest empty = new PaymentSubmitRequest();
        empty.setUpiReferenceId("   ");
        assertThrows(BusinessException.class, () -> paymentService.submitPayment(30L, user, empty));

        PaymentSubmitRequest nonNumeric = new PaymentSubmitRequest();
        nonNumeric.setUpiReferenceId("12345678901A");
        assertThrows(BusinessException.class, () -> paymentService.submitPayment(30L, user, nonNumeric));

        PaymentSubmitRequest shortRef = new PaymentSubmitRequest();
        shortRef.setUpiReferenceId("12345");
        assertThrows(BusinessException.class, () -> paymentService.submitPayment(30L, user, shortRef));

        PaymentSubmitRequest duplicate = new PaymentSubmitRequest();
        duplicate.setUpiReferenceId("123456789012");
        when(paymentRepository.existsByUpiReferenceId("123456789012")).thenReturn(true);
        assertThrows(BusinessException.class, () -> paymentService.submitPayment(30L, user, duplicate));
    }

    @Test
    void submitPayment_expiredSession_rejectsAndCancelsPendingBooking() {
        pendingPayment.setExpiresAt(LocalDateTime.now().minusSeconds(5));
        PaymentSubmitRequest req = new PaymentSubmitRequest();
        req.setUpiReferenceId("123456789012");

        when(paymentRepository.findByPaymentStatusAndExpiresAtBefore(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of());
        when(paymentRepository.findByIdAndUserId(30L, 5L)).thenReturn(Optional.of(pendingPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(BusinessException.class, () -> paymentService.submitPayment(30L, user, req));
        assertEquals(PaymentStatus.EXPIRED, pendingPayment.getPaymentStatus());
        assertEquals(BookingStatus.CANCELLED, booking.getBookingStatus());
    }
}
