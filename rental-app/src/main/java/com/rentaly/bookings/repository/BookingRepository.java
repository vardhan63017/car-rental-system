package com.rentaly.bookings.repository;

import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.entity.BookingStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Booking> findByIdAndUserId(Long bookingId, Long userId);

    List<Booking> findByCarIdAndBookingStatusIn(Long carId, List<BookingStatus> statuses);

    /**
     * Active bookings for a car that overlap the requested interval.
     * Overlap rule: existingStart < requestedEnd AND existingEnd > requestedStart.
     * Adjacent bookings (end == start) are allowed.
     */
    @Query("""
        SELECT b FROM Booking b
        WHERE b.car.id = :carId
          AND b.bookingStatus IN :statuses
          AND b.pickupDatetime < :end
          AND b.returnDatetime > :start
        """)
    List<Booking> findOverlapping(@Param("carId") Long carId,
                                  @Param("statuses") List<BookingStatus> statuses,
                                  @Param("start") LocalDateTime start,
                                  @Param("end") LocalDateTime end);

    long countByUserId(Long userId);

    long countByUserIdAndBookingStatus(Long userId, BookingStatus status);

    long countByBookingStatus(BookingStatus status);

    long count();

    List<Booking> findAllByOrderByCreatedAtDesc();

    /**
     * Recorded rental revenue for a status (completed bookings), not actual
     * payment collection.
     */
    @Query("""
        SELECT COALESCE(SUM(b.totalPrice), 0) FROM Booking b
        WHERE b.bookingStatus = :status
        """)
    BigDecimal sumTotalPriceByStatus(@Param("status") BookingStatus status);
}
