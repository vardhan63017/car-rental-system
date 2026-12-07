package com.rentaly.service;

import com.rentaly.bookings.entity.Booking;
import com.rentaly.bookings.repository.BookingRepository;
import com.rentaly.cars.dto.CarDto;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.cars.service.CarService;
import com.rentaly.shared.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarServiceTest {

    @Mock
    private CarRepository carRepository;

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private CarService carService;

    private CarDto carDto;

    @BeforeEach
    void setUp() {
        carDto = new CarDto();
        carDto.setCarName("Maruti Swift");
        carDto.setBrand("Maruti Suzuki");
        carDto.setModel("2023");
        carDto.setRegistrationNumber("REG-123");
        carDto.setDescription("A reliable hatchback");
        carDto.setPricePerHour(new BigDecimal("50.00"));
        carDto.setSeatingCapacity(5);
        carDto.setFuelType("Petrol");
        carDto.setTransmission("Manual");
        carDto.setActive(true);
    }

    private Car car(Long id, String name, String brand, String price) {
        Car car = new Car();
        car.setId(id);
        car.setCarName(name);
        car.setBrand(brand);
        car.setPricePerHour(new BigDecimal(price));
        car.setActive(true);
        return car;
    }

    @Test
    void create_savesCarWithHourlyPrice() {
        when(carRepository.existsByRegistrationNumber("REG-123")).thenReturn(false);
        when(carRepository.save(any(Car.class))).thenAnswer(inv -> inv.getArgument(0));

        Car car = carService.create(carDto);

        assertEquals("Maruti Swift", car.getCarName());
        assertEquals("REG-123", car.getRegistrationNumber());
        assertEquals(0, new BigDecimal("50.00").compareTo(car.getPricePerHour()));
        assertNotNull(car.getImageUrl());
        verify(carRepository).save(any(Car.class));
    }

    @Test
    void create_duplicateRegistration_throwsBusinessException() {
        when(carRepository.existsByRegistrationNumber("REG-123")).thenReturn(true);

        assertThrows(BusinessException.class, () -> carService.create(carDto));
        verify(carRepository, never()).save(any(Car.class));
    }

    @Test
    void update_duplicateRegistration_throwsBusinessException() {
        Car existingCar = car(1L, "Maruti Swift", "Maruti Suzuki", "50.00");
        Car otherCar = car(2L, "Hyundai i20", "Hyundai", "60.00");

        when(carRepository.findById(1L)).thenReturn(Optional.of(existingCar));
        when(carRepository.findByRegistrationNumber("REG-123")).thenReturn(otherCar);

        assertThrows(BusinessException.class, () -> carService.update(1L, carDto));
    }

    @Test
    void delete_carWithActiveBookings_throwsBusinessException() {
        Car car = car(1L, "Maruti Swift", "Maruti Suzuki", "50.00");
        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(bookingRepository.findByCarIdAndBookingStatusIn(eq(1L), anyList()))
                .thenReturn(List.of(new Booking()));

        assertThrows(BusinessException.class, () -> carService.delete(1L));
        verify(carRepository, never()).delete(any(Car.class));
    }

    @Test
    void delete_carWithoutActiveBookings_deletesCar() {
        Car car = car(1L, "Maruti Swift", "Maruti Suzuki", "50.00");
        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(bookingRepository.findByCarIdAndBookingStatusIn(eq(1L), anyList())).thenReturn(List.of());

        carService.delete(1L);

        verify(carRepository).delete(car);
    }

    @Test
    void search_filtersByKeywordAndMaxPrice() {
        Car swift = car(1L, "Swift", "Maruti Suzuki", "55.00");
        Car bmw = car(2L, "3 Series", "BMW", "150.00");
        when(carRepository.findByActiveTrue()).thenReturn(List.of(swift, bmw));

        List<Car> result = carService.search("swift", null, new BigDecimal("100"));

        assertEquals(1, result.size());
        assertEquals("Swift", result.get(0).getCarName());
    }
}
