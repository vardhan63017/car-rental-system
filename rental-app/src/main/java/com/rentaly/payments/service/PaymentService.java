package com.rentaly.payments.service;

import com.rentaly.bookings.dto.BookingDto;
import com.rentaly.payments.dto.PaymentResponse;
import com.rentaly.payments.dto.PaymentSubmitRequest;
import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import com.rentaly.cars.entity.Car;
import com.rentaly.payments.entity.Payment;
import com.rentaly.payments.entity.PaymentStatus;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.payments.repository.PaymentRepository;
import com.rentaly.bookings.service.BookingService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulated mock QR payment workflow with 5-minute session timeout,
 * server-side amount validation, UPI reference ID uniqueness checks,
 * and automatic slot release on expiry or cancellation.
 */
@Service
@Transactional
public class PaymentService {

    public static final String DEMO_NOTICE = "DEMO PAYMENT – NO REAL MONEY WILL BE TRANSFERRED";
    private static final Pattern TWELVE_DIGITS = Pattern.compile("^[0-9]{12}$");
    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final CarRepository carRepository;
    private final BookingService bookingService;

    public PaymentService(PaymentRepository paymentRepository,
                          BookingRepository bookingRepository,
                          CarRepository carRepository,
                          BookingService bookingService) {
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.carRepository = carRepository;
        this.bookingService = bookingService;
    }

    /**
     * Expire any PENDING payment sessions past their 5-minute deadline
     * and cancel their unpaid PENDING bookings to release the car slot.
     */
    @Scheduled(fixedDelay = 30000)
    public void expireOverdueSessions() {
        LocalDateTime now = LocalDateTime.now();
        List<Payment> overdue = paymentRepository.findByPaymentStatusAndExpiresAtBefore(PaymentStatus.PENDING, now);
        for (Payment payment : overdue) {
            markExpired(payment);
        }
    }

    public PaymentResponse initiatePayment(User user, BookingDto dto) {
        expireOverdueSessions();
        Booking booking = bookingService.createBooking(user, dto);
        Payment payment = createPendingSession(booking, user);
        return toResponse(payment);
    }

    public PaymentResponse retryPayment(User user, Long bookingId) {
        expireOverdueSessions();
        Booking existing = bookingService.getBookingForUser(bookingId, user);

        if (paymentRepository.existsByBookingIdAndPaymentStatus(existing.getId(), PaymentStatus.SUCCESS)) {
            throw new BusinessException("This booking has already been paid.");
        }
        if (existing.getBookingStatus() == BookingStatus.CONFIRMED
                || existing.getBookingStatus() == BookingStatus.COMPLETED
                || existing.getBookingStatus() == BookingStatus.REJECTED) {
            throw new BusinessException("Payment cannot be retried for a " + existing.getBookingStatus().name().toLowerCase() + " booking.");
        }

        if (existing.getBookingStatus() == BookingStatus.PENDING) {
            Optional<Payment> activePending = paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(existing.getId())
                    .filter(p -> p.getPaymentStatus() == PaymentStatus.PENDING
                            && p.getExpiresAt().isAfter(LocalDateTime.now()));
            if (activePending.isPresent()) {
                return toResponse(activePending.get());
            }
            // Existing booking is still PENDING (no active payment session); create fresh session.
            Payment fresh = createPendingSession(existing, user);
            return toResponse(fresh);
        }

        // Previous unpaid booking was CANCELLED when payment expired/cancelled: create a new booking & session.
        BookingDto dto = new BookingDto();
        dto.setCarId(existing.getCar().getId());
        dto.setPickupDatetime(existing.getPickupDatetime());
        dto.setReturnDatetime(existing.getReturnDatetime());
        Booking freshBooking = bookingService.createBooking(user, dto);
        Payment fresh = createPendingSession(freshBooking, user);
        return toResponse(fresh);
    }

    public PaymentResponse getPaymentForUser(Long paymentId, User user) {
        expireOverdueSessions();
        Payment payment = loadOwnedPayment(paymentId, user);
        return toResponse(payment);
    }

    public PaymentResponse submitPayment(Long paymentId, User user, PaymentSubmitRequest request) {
        expireOverdueSessions();
        Payment payment = loadOwnedPayment(paymentId, user);

        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            throw new BusinessException("Duplicate submission rejected: payment has already been completed.");
        }
        if (payment.getPaymentStatus() == PaymentStatus.EXPIRED
                || LocalDateTime.now().isAfter(payment.getExpiresAt())) {
            markExpired(payment);
            throw new BusinessException("Payment session has expired after 5 minutes. Please retry payment.");
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new BusinessException("This payment session is " + payment.getPaymentStatus().name().toLowerCase() + " and cannot be submitted.");
        }

        String ref = request.getUpiReferenceId() == null ? "" : request.getUpiReferenceId().trim();
        if (ref.isEmpty()) {
            throw new BusinessException("UPI Reference ID is required.");
        }
        if (!TWELVE_DIGITS.matcher(ref).matches()) {
            throw new BusinessException("UPI Reference ID must be exactly 12 numeric digits (e.g. 123456789012).");
        }
        if (paymentRepository.existsByUpiReferenceId(ref)) {
            throw new BusinessException("This UPI Reference ID has already been used. Please enter a unique 12-digit reference ID.");
        }

        Booking booking = payment.getBooking();
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new BusinessException("You do not have permission to pay for this booking.");
        }
        if (paymentRepository.existsByBookingIdAndPaymentStatus(booking.getId(), PaymentStatus.SUCCESS)) {
            throw new BusinessException("A successful payment already exists for this booking.");
        }
        if (booking.getBookingStatus() != BookingStatus.PENDING) {
            throw new BusinessException("Booking is no longer pending payment (current status: " + booking.getBookingStatus() + ").");
        }

        // Lock car row and recheck availability & authoritative server-side pricing.
        Car car = carRepository.lockById(booking.getCar().getId());
        if (car == null || !car.isActive()) {
            throw new BusinessException("This vehicle is no longer available for booking.");
        }

        List<Booking> overlapping = bookingRepository.findOverlapping(
                car.getId(), ACTIVE_STATUSES, booking.getPickupDatetime(), booking.getReturnDatetime())
                .stream()
                .filter(b -> !b.getId().equals(booking.getId()))
                .toList();
        if (!overlapping.isEmpty()) {
            throw new BusinessException("This vehicle was reserved by another booking for the selected period.");
        }

        BigDecimal verifiedAmount = car.getPricePerHour()
                .multiply(BigDecimal.valueOf(booking.getBillableHours()))
                .setScale(2, RoundingMode.HALF_UP);
        if (booking.getTotalPrice().compareTo(verifiedAmount) != 0) {
            booking.setPricePerHourSnapshot(car.getPricePerHour());
            booking.setTotalPrice(verifiedAmount);
        }

        String txnId = generateTransactionId();
        LocalDateTime now = LocalDateTime.now();

        payment.setAmount(verifiedAmount);
        payment.setUpiReferenceId(ref);
        payment.setTransactionId(txnId);
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setCompletedAt(now);
        payment.setFailureReason(null);

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        paymentRepository.save(payment);

        return toResponse(payment);
    }

    public PaymentResponse cancelPayment(Long paymentId, User user) {
        expireOverdueSessions();
        Payment payment = loadOwnedPayment(paymentId, user);
        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            throw new BusinessException("Completed payments cannot be cancelled.");
        }
        if (payment.getPaymentStatus() == PaymentStatus.PENDING) {
            payment.setPaymentStatus(PaymentStatus.CANCELLED);
            payment.setFailureReason("Cancelled by customer.");
            paymentRepository.save(payment);

            Booking booking = payment.getBooking();
            if (booking.getBookingStatus() == BookingStatus.PENDING) {
                booking.setBookingStatus(BookingStatus.CANCELLED);
                bookingRepository.save(booking);
            }
        }
        return toResponse(payment);
    }

    public PaymentResponse expirePayment(Long paymentId, User user) {
        Payment payment = loadOwnedPayment(paymentId, user);
        if (payment.getPaymentStatus() == PaymentStatus.PENDING
                && !LocalDateTime.now().isBefore(payment.getExpiresAt())) {
            markExpired(payment);
        }
        return toResponse(payment);
    }

    private Payment createPendingSession(Booking booking, User user) {
        LocalDateTime now = LocalDateTime.now();
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setUser(user);
        payment.setCar(booking.getCar());
        payment.setAmount(booking.getTotalPrice());
        payment.setPaymentMethod("MOCK_UPI_QR");
        payment.setPaymentMode("DEMO_STATIC_QR");
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setCreatedAt(now);
        payment.setExpiresAt(now.plusMinutes(5));
        return paymentRepository.save(payment);
    }

    private void markExpired(Payment payment) {
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            return;
        }
        payment.setPaymentStatus(PaymentStatus.EXPIRED);
        payment.setFailureReason("Payment session expired after 5 minutes.");
        paymentRepository.save(payment);

        Booking booking = payment.getBooking();
        if (booking != null && booking.getBookingStatus() == BookingStatus.PENDING) {
            booking.setBookingStatus(BookingStatus.CANCELLED);
            bookingRepository.save(booking);
        }
    }

    private Payment loadOwnedPayment(Long paymentId, User user) {
        return paymentRepository.findByIdAndUserId(paymentId, user.getId())
                .orElseThrow(() -> new BusinessException("Payment session not found or you do not have access to it."));
    }

    private String generateTransactionId() {
        return "MOCK-TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private PaymentResponse toResponse(Payment p) {
        Booking b = p.getBooking();
        Car c = p.getCar();
        PaymentResponse r = new PaymentResponse();
        r.setPaymentId(p.getId());
        r.setBookingId(b.getId());
        r.setUserId(p.getUser().getId());
        r.setCarId(c.getId());
        r.setCarName(c.getCarName());
        r.setCarBrand(c.getBrand());
        r.setCarModel(c.getModel());
        r.setCarImageUrl(c.getImageUrl());
        r.setPickupDatetime(b.getPickupDatetime());
        r.setReturnDatetime(b.getReturnDatetime());
        r.setBillableHours(b.getBillableHours());
        r.setPricePerHourSnapshot(b.getPricePerHourSnapshot());
        r.setAmount(p.getAmount());
        r.setUpiReferenceId(p.getUpiReferenceId());
        r.setTransactionId(p.getTransactionId());
        r.setPaymentMethod(p.getPaymentMethod());
        r.setPaymentMode(p.getPaymentMode());
        r.setPaymentStatus(p.getPaymentStatus().name());
        r.setBookingStatus(b.getBookingStatus().name());
        r.setCreatedAt(p.getCreatedAt());
        r.setExpiresAt(p.getExpiresAt());
        r.setCompletedAt(p.getCompletedAt());
        r.setFailureReason(p.getFailureReason());
        r.setDemoNotice(DEMO_NOTICE);
        return r;
    }
}
