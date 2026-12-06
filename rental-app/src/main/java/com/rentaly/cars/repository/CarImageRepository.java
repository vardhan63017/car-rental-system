package com.rentaly.cars.repository;

import com.rentaly.cars.entity.CarImage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CarImageRepository extends JpaRepository<CarImage, Long> {

    List<CarImage> findByCarIdOrderByDisplayOrderAsc(Long carId);

    void deleteByCarId(Long carId);
}
