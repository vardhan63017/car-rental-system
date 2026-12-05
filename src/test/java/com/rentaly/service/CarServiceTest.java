package com.rentaly.service;

import com.rentaly.dto.CarDto;
import com.rentaly.entity.Car;
import com.rentaly.exception.BusinessException;
import com.rentaly.repository.BookingRepository;
import com.rentaly.repository.CarRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
        carDto.setCarName("Toyota Camry");
        carDto.setBrand("Toyota");
        carDto.setModel("Camry");
        carDto.setRegistrationNumber("REG-123");
        carDto.setDescription("A reliable sedan");
        carDto.setPricePerDay(new BigDecimal("50.00"));
        carDto.setSeatingCapacity(5);
        carDto.setFuelType("Petrol");
        carDto.setTransmission("Automatic");
        carDto.setAvailabilityStatus(true);
    }

    @Test
    void create_savesCarWithFormValues() {
        when(carRepository.existsByRegistrationNumber("REG-123")).thenReturn(false);
        when(carRepository.save(any(Car.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Car car = carService.create(carDto);

        assertEquals("Toyota Camry", car.getCarName());
        assertEquals("REG-123", car.getRegistrationNumber());
        assertEquals(0, new BigDecimal("50.00").compareTo(car.getPricePerDay()));
        verify(carRepository).save(any(Car.class));
    }

    @Test
    void delete_carWithActiveBookings_throwsBusinessException() {
        Car car = new Car();
        car.setId(1L);

        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(bookingRepository.existsByCarIdAndBookingStatusIn(eq(1L), anyList())).thenReturn(true);

        assertThrows(BusinessException.class, () -> carService.delete(1L));
        verify(carRepository, never()).delete(any(Car.class));
    }

    @Test
    void delete_carWithoutActiveBookings_deletesCar() {
        Car car = new Car();
        car.setId(1L);

        when(carRepository.findById(1L)).thenReturn(Optional.of(car));
        when(bookingRepository.existsByCarIdAndBookingStatusIn(eq(1L), anyList())).thenReturn(false);

        carService.delete(1L);

        verify(carRepository).delete(car);
    }
}
