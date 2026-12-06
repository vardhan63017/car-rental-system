package com.rentaly.reviews.repository;

import com.rentaly.reviews.entity.Review;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByCarIdOrderByCreatedAtDesc(Long carId);

    boolean existsByBookingId(Long bookingId);

    long countByCarId(Long carId);

    @Query("SELECT r.car.id, AVG(r.rating), COUNT(r) FROM Review r GROUP BY r.car.id")
    List<Object[]> summarizeRatingsByCar();
}
