package com.rentaly.payments.repository;

import com.rentaly.payments.entity.Payment;
import com.rentaly.payments.entity.PaymentStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdAndUserId(Long paymentId, Long userId);

    Optional<Payment> findTopByBookingIdOrderByCreatedAtDesc(Long bookingId);

    List<Payment> findByBookingIdInOrderByCreatedAtDesc(List<Long> bookingIds);

    boolean existsByUpiReferenceId(String upiReferenceId);

    boolean existsByBookingIdAndPaymentStatus(Long bookingId, PaymentStatus status);

    List<Payment> findByPaymentStatusAndExpiresAtBefore(PaymentStatus status, LocalDateTime now);
}
