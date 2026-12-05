package com.rentaly.repository;

import com.rentaly.entity.Booking;
import com.rentaly.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findAllByOrderByCreatedAtDesc();

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Booking> findByIdAndUserId(Long id, Long userId);

    List<Booking> findByCarIdAndBookingStatusIn(Long carId, Collection<BookingStatus> statuses);

    boolean existsByCarIdAndBookingStatusIn(Long carId, Collection<BookingStatus> statuses);

    long countByBookingStatus(BookingStatus status);

    long countByUserId(Long userId);

    long countByUserIdAndBookingStatus(Long userId, BookingStatus status);

    long countByUserIdAndBookingStatusIn(Long userId, Collection<BookingStatus> statuses);
}
