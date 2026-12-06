package com.rentaly.cars.repository;

import com.rentaly.cars.entity.Car;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface CarRepository extends JpaRepository<Car, Long> {

    List<Car> findByActiveTrue();

    boolean existsByRegistrationNumber(String registrationNumber);

    Car findByRegistrationNumber(String registrationNumber);

    /** Pessimistic write lock used to prevent concurrent booking conflicts. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Car c WHERE c.id = :id")
    Car lockById(Long id);
}
