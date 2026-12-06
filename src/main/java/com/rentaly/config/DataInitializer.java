package com.rentaly.config;

import com.rentaly.entity.Car;
import com.rentaly.entity.Role;
import com.rentaly.entity.User;
import com.rentaly.repository.CarRepository;
import com.rentaly.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Runs once when the application starts.
 *
 * 1) Creates the default admin account if it does not exist yet.
 *    An existing admin password is never overwritten.
 * 2) Adds a few sample cars if the cars table is empty.
 *
 * The whole initializer can be switched off with rentaly.init.enabled=false.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final boolean enabled;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    private final UserRepository userRepository;
    private final CarRepository carRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            @Value("${rentaly.init.enabled:true}") boolean enabled,
            @Value("${rentaly.admin.name:Rentaly Admin}") String adminName,
            @Value("${rentaly.admin.email:admin@rentaly.com}") String adminEmail,
            @Value("${rentaly.admin.password:Admin@123}") String adminPassword,
            UserRepository userRepository,
            CarRepository carRepository,
            PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.userRepository = userRepository;
        this.carRepository = carRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) {
            log.info("Data initializer is disabled (rentaly.init.enabled=false).");
            return;
        }

        createAdminIfMissing();
        createSampleCarsIfEmpty();
    }

    private void createAdminIfMissing() {
        String email = adminEmail.trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            log.info("Admin account already exists for {}", email);
            return;
        }

        User admin = new User();
        admin.setFullName(adminName);
        admin.setEmail(email);
        admin.setPhone("0000000000");
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        log.info("Created default admin account: {}", email);
    }

    private void createSampleCarsIfEmpty() {
        if (carRepository.count() > 0) {
            return;
        }

        List<Car> sampleCars = List.of(
                buildCar(
                        "Toyota Camry", "Toyota", "Camry 2023", "REG-TC-1001",
                        "Comfortable and fuel efficient sedan, perfect for city drives and long trips.",
                        "55.00", "https://images.unsplash.com/photo-1550355291-bbee04a92027?auto=format&fit=crop&w=800&q=80",
                        5, "Petrol", "Automatic"),
                buildCar(
                        "Honda CR-V", "Honda", "CR-V 2022", "REG-HC-1002",
                        "Spacious SUV with plenty of luggage room, great for family holidays.",
                        "75.00", "https://images.unsplash.com/photo-1568844293986-8d0400bd4745?auto=format&fit=crop&w=800&q=80",
                        5, "Petrol", "Automatic"),
                buildCar(
                        "BMW 3 Series", "BMW", "330i 2023", "REG-BM-1003",
                        "Premium sport sedan with a smooth ride and modern interior.",
                        "95.00", "https://images.unsplash.com/photo-1555215695-3004980ad54e?auto=format&fit=crop&w=800&q=80",
                        5, "Petrol", "Automatic"),
                buildCar(
                        "Tesla Model 3", "Tesla", "Model 3 Long Range", "REG-TS-1004",
                        "Fully electric sedan with long range and autopilot assistance.",
                        "120.00", "https://images.unsplash.com/photo-1560958089-b8a1929cea89?auto=format&fit=crop&w=800&q=80",
                        5, "Electric", "Automatic"),
                buildCar(
                        "Ford Ranger", "Ford", "Ranger XLT", "REG-FR-1005",
                        "Powerful pickup truck, ideal for work trips and rough roads.",
                        "85.00", "https://images.unsplash.com/photo-1551830820-330a71b99659?auto=format&fit=crop&w=800&q=80",
                        5, "Diesel", "Manual"),
                buildCar(
                        "Hyundai Creta", "Hyundai", "Creta 2023", "REG-HY-1006",
                        "Compact SUV with great mileage and a comfortable cabin.",
                        "60.00", "https://images.unsplash.com/photo-1619767886558-efdc259cde1a?auto=format&fit=crop&w=800&q=80",
                        5, "Petrol", "Automatic")
        );

        carRepository.saveAll(sampleCars);
        log.info("Added {} sample cars.", sampleCars.size());
    }

    private Car buildCar(String name, String brand, String model, String registration,
                         String description, String price, String imageUrl,
                         int seats, String fuel, String transmission) {
        Car car = new Car();
        car.setCarName(name);
        car.setBrand(brand);
        car.setModel(model);
        car.setRegistrationNumber(registration);
        car.setDescription(description);
        car.setPricePerDay(new BigDecimal(price));
        car.setImageUrl(imageUrl);
        car.setSeatingCapacity(seats);
        car.setFuelType(fuel);
        car.setTransmission(transmission);
        car.setAvailabilityStatus(true);
        return car;
    }
}
