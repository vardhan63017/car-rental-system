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
 * 2) Adds a few sample affordable cars if the cars table is empty.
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
                buildCar("Maruti Swift", "Maruti Suzuki", "Swift VXI", "REG-MS-1001",
                        "Compact, fuel-efficient hatchback — perfect for city drives.",
                        "60.00", 5, "Petrol", "Manual"),
                buildCar("Hyundai i20", "Hyundai", "i20 Magna", "REG-HY-1002",
                        "Stylish and reliable hatchback with a comfortable cabin.",
                        "65.00", 5, "Petrol", "Manual"),
                buildCar("Tata Nexon", "Tata", "Nexon XM", "REG-TN-1003",
                        "Safe, sturdy compact SUV with great road presence.",
                        "75.00", 5, "Petrol", "Manual"),
                buildCar("Honda City", "Honda", "City V", "REG-HC-1004",
                        "Comfortable sedan with smooth ride for longer journeys.",
                        "85.00", 5, "Petrol", "Manual"),
                buildCar("Kia Sonet", "Kia", "Sonet HTK", "REG-KS-1005",
                        "Feature-packed compact SUV with automatic transmission.",
                        "80.00", 5, "Diesel", "Automatic"),
                buildCar("Toyota Glanza", "Toyota", "Glanza G", "REG-TG-1006",
                        "Refined hatchback with Toyota reliability and low maintenance.",
                        "70.00", 5, "Petrol", "Manual"),
                buildCar("Renault Kwid", "Renault", "Kwid CLIMBER", "REG-RK-1007",
                        "Budget-friendly city car that is easy to park and drive.",
                        "55.00", 4, "Petrol", "Manual"),
                buildCar("Mahindra XUV300", "Mahindra", "XUV300 W4", "REG-MX-1008",
                        "Solid build quality with a commanding road presence.",
                        "85.00", 5, "Diesel", "Manual"),
                buildCar("Volkswagen Virtus", "Volkswagen", "Virtus Comfortline", "REG-VW-1009",
                        "European build quality with a spacious, refined interior.",
                        "90.00", 5, "Petrol", "Automatic"),
                buildCar("BMW 3 Series", "BMW", "330i M Sport", "REG-BM-1010",
                        "Occasional premium option for a special ride.",
                        "150.00", 5, "Petrol", "Automatic")
        );

        carRepository.saveAll(sampleCars);
        log.info("Added {} sample cars.", sampleCars.size());
    }

    private Car buildCar(String name, String brand, String model, String registration,
                         String description, String pricePerHour, int seats,
                         String fuel, String transmission) {
        Car car = new Car();
        car.setCarName(name);
        car.setBrand(brand);
        car.setModel(model);
        car.setRegistrationNumber(registration);
        car.setDescription(description);
        car.setPricePerHour(new BigDecimal(pricePerHour));
        car.setImageUrl(defaultImage());
        car.setSeatingCapacity(seats);
        car.setFuelType(fuel);
        car.setTransmission(transmission);
        car.setActive(true);
        return car;
    }

    private String defaultImage() {
        return "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";
    }
}
