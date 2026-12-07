package com.rentaly.shared.config;

import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.cars.entity.Car;
import com.rentaly.cars.entity.CarImage;
import com.rentaly.cars.repository.CarImageRepository;
import com.rentaly.cars.repository.CarRepository;
import com.rentaly.reviews.entity.Review;
import com.rentaly.reviews.repository.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs once when the application starts.
 *
 * 1) Creates the default admin account if it does not exist yet.
 * 2) Adds sample vehicles (or upgrades generic placeholder images on existing seeded cars).
 * 3) Seeds verified local gallery image metadata and clearly labelled demo sample reviews.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private static final String LEGACY_GENERIC_IMAGE =
            "https://images.unsplash.com/photo-1503376780353-7e6692767b70?auto=format&fit=crop&w=800&q=80";

    private final boolean enabled;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    private final UserRepository userRepository;
    private final CarRepository carRepository;
    private final CarImageRepository carImageRepository;
    private final ReviewRepository reviewRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(
            @Value("${rentaly.init.enabled:true}") boolean enabled,
            @Value("${rentaly.admin.name:Rentaly Admin}") String adminName,
            @Value("${rentaly.admin.email:admin@rentaly.com}") String adminEmail,
            @Value("${rentaly.admin.password:Admin@123}") String adminPassword,
            UserRepository userRepository,
            CarRepository carRepository,
            CarImageRepository carImageRepository,
            ReviewRepository reviewRepository,
            PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.userRepository = userRepository;
        this.carRepository = carRepository;
        this.carImageRepository = carImageRepository;
        this.reviewRepository = reviewRepository;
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
        seedOrUpgradeCars();
        seedGalleriesAndDemoReviews();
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
        admin.setEmailVerified(true);
        admin.setPhone("0000000000");
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        log.info("Created default admin account: {}", email);
    }

    private void seedOrUpgradeCars() {
        Map<String, CarSeed> seeds = buildSeeds();
        if (carRepository.count() == 0) {
            List<Car> cars = seeds.values().stream().map(this::toEntity).toList();
            carRepository.saveAll(cars);
            log.info("Added {} sample cars.", cars.size());
            return;
        }

        // Upgrade existing seeded cars if they still have the old generic Unsplash URL or missing category/year.
        for (Car existing : carRepository.findAll()) {
            CarSeed seed = seeds.get(existing.getRegistrationNumber());
            if (seed == null) {
                continue;
            }
            boolean changed = false;
            if (existing.getImageUrl() == null || existing.getImageUrl().isBlank()
                    || LEGACY_GENERIC_IMAGE.equals(existing.getImageUrl())) {
                existing.setImageUrl(seed.primaryImage);
                changed = true;
            }
            if (existing.getCategory() == null || existing.getCategory().isBlank()) {
                existing.setCategory(seed.category);
                changed = true;
            }
            if (existing.getManufacturingYear() == null) {
                existing.setManufacturingYear(seed.year);
                changed = true;
            }
            if (changed) {
                carRepository.save(existing);
            }
        }
    }

    private void seedGalleriesAndDemoReviews() {
        Map<String, CarSeed> seeds = buildSeeds();
        for (Car car : carRepository.findAll()) {
            CarSeed seed = seeds.get(car.getRegistrationNumber());
            if (seed == null) {
                continue;
            }
            if (carImageRepository.findByCarIdOrderByDisplayOrderAsc(car.getId()).isEmpty()) {
                List<CarImage> gallery = new ArrayList<>();
                for (int i = 0; i < seed.images.size(); i++) {
                    ImageSeed img = seed.images.get(i);
                    CarImage entity = new CarImage();
                    entity.setCar(car);
                    entity.setViewType(img.viewType);
                    entity.setImageUrl(img.localPath);
                    entity.setSourceWebsite("Wikimedia Commons");
                    entity.setSourceUrl(img.sourceUrl);
                    entity.setAttribution(img.attribution);
                    entity.setDescription(img.description);
                    entity.setDisplayOrder(i);
                    gallery.add(entity);
                }
                carImageRepository.saveAll(gallery);
            }
            if (reviewRepository.countByCarId(car.getId()) == 0) {
                List<Review> demoReviews = buildDemoReviews(car, seed);
                reviewRepository.saveAll(demoReviews);
            }
        }
    }

    private List<Review> buildDemoReviews(Car car, CarSeed seed) {
        List<Review> list = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < seed.reviews.size(); i++) {
            ReviewSeed rs = seed.reviews.get(i);
            Review r = new Review();
            r.setCar(car);
            r.setUser(null);
            r.setBooking(null);
            r.setReviewerName(rs.reviewerName);
            r.setRating(rs.rating);
            r.setTitle(rs.title);
            r.setComment(rs.comment);
            r.setHelpfulCount(rs.helpful);
            r.setDemo(true);
            r.setVerifiedBooking(false);
            r.setProsTags(rs.pros);
            r.setConsTags(rs.cons);
            r.setCreatedAt(now.minusDays(rs.daysAgo));
            list.add(r);
        }
        return list;
    }

    private Car toEntity(CarSeed s) {
        Car car = new Car();
        car.setCarName(s.name);
        car.setBrand(s.brand);
        car.setModel(s.model);
        car.setRegistrationNumber(s.registration);
        car.setDescription(s.description);
        car.setPricePerHour(new BigDecimal(s.pricePerHour));
        car.setImageUrl(s.primaryImage);
        car.setSeatingCapacity(s.seats);
        car.setFuelType(s.fuel);
        car.setTransmission(s.transmission);
        car.setCategory(s.category);
        car.setManufacturingYear(s.year);
        car.setActive(true);
        return car;
    }

    private Map<String, CarSeed> buildSeeds() {
        Map<String, CarSeed> map = new LinkedHashMap<>();

        add(map, new CarSeed(
                "Maruti Swift", "Maruti Suzuki", "Swift VXI", "REG-MS-1001",
                "Compact, fuel-efficient hatchback — perfect for city drives.",
                "60.00", 5, "Petrol", "Manual", "Hatchback", 2023,
                "/images/cars/swift/front.jpg",
                List.of(
                        img("Front", "/images/cars/swift/front.jpg", "https://commons.wikimedia.org/wiki/File:2020_Suzuki_Swift_Facelift_IMG_1884.jpg", "Alexander-93 (CC BY-SA 4.0)", "Maruti Suzuki Swift front three-quarter view"),
                        img("Side", "/images/cars/swift/side.jpg", "https://commons.wikimedia.org/wiki/File:2018_Suzuki_Swift_SZ5_Boosterjet_SHVS_1.0_Front.jpg", "Vauxford (CC BY-SA 4.0)", "Suzuki Swift side profile view"),
                        img("Rear", "/images/cars/swift/rear.jpg", "https://commons.wikimedia.org/wiki/File:2020_Suzuki_Swift_Facelift_IMG_1880.jpg", "Alexander-93 (CC BY-SA 4.0)", "Suzuki Swift rear three-quarter view"),
                        img("Interior", "/images/cars/swift/interior.jpg", "https://commons.wikimedia.org/wiki/File:2020_Suzuki_Swift_facelift_Interior.jpg", "Vauxford (CC BY-SA 4.0)", "Suzuki Swift dashboard and cabin interior")
                ),
                List.of(
                        rev("Sample Profile – City Commuter (Demo)", 5, "Nimble in traffic and very easy to park", "Demo sample review: Smooth clutch, light steering in bumper-to-bumper city traffic, and quick AC cooling.", 18, 5, "Easy city parking, Light steering, Good air-conditioning", null),
                        rev("Sample Profile – Daily Errands (Demo)", 4, "Reliable hatchback for short hourly trips", "Demo sample review: Peppy petrol engine for urban runs. Boot space is best suited for two cabin bags.", 11, 14, "Peppy engine, Fuel efficient", "Compact boot space"),
                        rev("Sample Profile – Weekend Driver (Demo)", 5, "Clean cabin and smooth gear shifts", "Demo sample review: Enjoyable to drive across ring roads with comfortable front seating.", 7, 26, "Smooth driving experience, Comfortable front seats", null)
                )));

        add(map, new CarSeed(
                "Hyundai i20", "Hyundai", "i20 Magna", "REG-HY-1002",
                "Stylish and reliable hatchback with a comfortable cabin.",
                "65.00", 5, "Petrol", "Manual", "Hatchback", 2023,
                "/images/cars/i20/front.jpg",
                List.of(
                        img("Front", "/images/cars/i20/front.jpg", "https://commons.wikimedia.org/wiki/File:Hyundai_i20_(BC3)_1X7A6488.jpg", "Alexander Migl (CC BY-SA 4.0)", "Hyundai i20 front three-quarter view"),
                        img("Side", "/images/cars/i20/side.jpg", "https://commons.wikimedia.org/wiki/File:Hyundai_i20_1.2_(2023)_(53507147591).jpg", "Charles (CC BY 2.0)", "Hyundai i20 exterior side-front view"),
                        img("Rear", "/images/cars/i20/rear.jpg", "https://commons.wikimedia.org/wiki/File:Hyundai_i20_BC4.jpg", "SGLeafar (CC BY 4.0)", "Hyundai i20 rear view"),
                        img("Interior", "/images/cars/i20/interior.png", "https://commons.wikimedia.org/wiki/File:2020_Hyundai_i20_1.5_Asta_(O)_Diesel_(India)_interior.png", "The Drivers Hub (CC BY 3.0)", "Hyundai i20 India-spec cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Urban Renter (Demo)", 5, "Spacious cabin for a premium hatchback", "Demo sample review: Rear legroom feels generous for four adults and cabin insulation is quiet.", 15, 4, "Spacious interiors, Quiet cabin, Good air-conditioning", null),
                        rev("Sample Profile – Office Commute (Demo)", 4, "Composed ride and sharp looks", "Demo sample review: Stable on highways and easy controls, though low ground clearance needs care on tall speed bumps.", 9, 17, "Stable ride quality, Modern dashboard", "Low ground clearance on steep bumps")
                )));

        add(map, new CarSeed(
                "Tata Nexon", "Tata", "Nexon XM", "REG-TN-1003",
                "Safe, sturdy compact SUV with great road presence.",
                "75.00", 5, "Petrol", "Manual", "Compact SUV", 2023,
                "/images/cars/nexon/front.jpg",
                List.of(
                        img("Front", "/images/cars/nexon/front.jpg", "https://commons.wikimedia.org/wiki/File:2023_Tata_Nexon_XZA%2B_front_view.jpg", "Dairokkan9 (CC BY-SA 4.0)", "Tata Nexon front view"),
                        img("Side", "/images/cars/nexon/side.jpg", "https://commons.wikimedia.org/wiki/File:2018_Tata_Nexon_XM.jpg", "Vauxford (CC BY-SA 4.0)", "Tata Nexon XM side-front view"),
                        img("Rear", "/images/cars/nexon/rear.jpg", "https://commons.wikimedia.org/wiki/File:2023_Tata_Nexon_XZA%2B_rear_view.jpg", "Dairokkan9 (CC BY-SA 4.0)", "Tata Nexon rear view"),
                        img("Angle", "/images/cars/nexon/angle.jpg", "https://commons.wikimedia.org/wiki/File:Tata_Nexon_Blue_Dual_Tone.jpg", "Keithkberger (Public domain)", "Tata Nexon dual-tone exterior view")
                ),
                List.of(
                        rev("Sample Profile – Highway Trip (Demo)", 5, "Solid build and confident suspension", "Demo sample review: Soaks up rough patches effortlessly and feels planted at cruising speeds.", 22, 3, "Solid build quality, High ground clearance, Comfortable for long journeys", null),
                        rev("Sample Profile – Family Outing (Demo)", 4, "Comfortable seating and strong AC", "Demo sample review: Great visibility from the driver seat; thick A-pillars take a few minutes to get used to.", 12, 11, "Good air-conditioning, Spacious interiors", "Thick A-pillar blind spot"),
                        rev("Sample Profile – City & Outer Ring (Demo)", 5, "Great compact SUV value", "Demo sample review: Easy to handle in city lanes while offering SUV seating posture.", 8, 22, "High driving position, Smooth suspension", null)
                )));

        add(map, new CarSeed(
                "Honda City", "Honda", "City V", "REG-HC-1004",
                "Comfortable sedan with smooth ride for longer journeys.",
                "85.00", 5, "Petrol", "Manual", "Sedan", 2023,
                "/images/cars/city/front.jpg",
                List.of(
                        img("Front", "/images/cars/city/front.jpg", "https://commons.wikimedia.org/wiki/File:2021_Honda_City_1.5_GN2_(20211117).jpg", "オーバードライブ83 (CC BY-SA 4.0)", "Honda City sedan front three-quarter view"),
                        img("Side", "/images/cars/city/side.jpg", "https://commons.wikimedia.org/wiki/File:Honda_City_GN2_1.5_RS_Obsidian_Blue_Pearl.jpg", "Ethan Llamas (CC BY-SA 4.0)", "Honda City side profile view"),
                        img("Rear", "/images/cars/city/rear.jpg", "https://commons.wikimedia.org/wiki/File:Honda_City_(Rear),_Jakarta,_Indonesia.jpg", "RichardSummersault (CC0)", "Honda City sedan rear view"),
                        img("Interior", "/images/cars/city/interior.jpg", "https://commons.wikimedia.org/wiki/File:Honda_City_GN2_1.5_V_-_interior_view.jpg", "Ethan Llamas (CC BY-SA 4.0)", "Honda City dashboard and cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Executive Travel (Demo)", 5, "Plush rear seat and refined i-VTEC engine", "Demo sample review: Effortlessly smooth at highway speeds with generous rear legroom and boot capacity.", 19, 6, "Comfortable for long journeys, Spacious interiors, Smooth driving experience", null),
                        rev("Sample Profile – Airport Transfer (Demo)", 4, "Huge boot and quiet cruising", "Demo sample review: Easily fits large suitcases. Slightly soft suspension over sharp potholes when fully loaded.", 10, 19, "Large boot space, Refined engine", "Soft rear suspension under full load")
                )));

        add(map, new CarSeed(
                "Kia Sonet", "Kia", "Sonet HTK", "REG-KS-1005",
                "Feature-packed compact SUV with automatic transmission.",
                "80.00", 5, "Diesel", "Automatic", "Compact SUV", 2023,
                "/images/cars/sonet/front.png",
                List.of(
                        img("Front", "/images/cars/sonet/front.png", "https://commons.wikimedia.org/wiki/File:Kia_Sonet_front_view_(India)_01.png", "DriveSpark (CC BY 3.0)", "Kia Sonet India-spec front view"),
                        img("Side", "/images/cars/sonet/side.jpg", "https://commons.wikimedia.org/wiki/File:Kia_Sonet_02.jpg", "Ganesh Mohan T (CC BY-SA 4.0)", "Kia Sonet side-front view"),
                        img("Rear", "/images/cars/sonet/rear.png", "https://commons.wikimedia.org/wiki/File:Kia_Sonet_rear_view_(India).png", "DriveSpark (CC BY 3.0)", "Kia Sonet India-spec rear view"),
                        img("Interior", "/images/cars/sonet/interior.png", "https://commons.wikimedia.org/wiki/File:Kia_Sonet_interior_(India).png", "DriveSpark (CC BY 3.0)", "Kia Sonet India-spec dashboard interior")
                ),
                List.of(
                        rev("Sample Profile – Automatic Lover (Demo)", 5, "Effortless diesel automatic in traffic", "Demo sample review: Smooth torque converter shifts and modern infotainment make city trips stress-free.", 16, 4, "Smooth automatic gearbox, Modern cabin, Good air-conditioning", null),
                        rev("Sample Profile – Two-Person Trip (Demo)", 4, "Punchy diesel torque, snug rear bench", "Demo sample review: Great pull on inclines; rear bench is ideal for two adults rather than three.", 7, 15, "Strong diesel torque, Crisp steering", "Narrow rear middle seat")
                )));

        add(map, new CarSeed(
                "Toyota Glanza", "Toyota", "Glanza G", "REG-TG-1006",
                "Refined hatchback with Toyota reliability and low maintenance.",
                "70.00", 5, "Petrol", "Manual", "Hatchback", 2023,
                "/images/cars/glanza/front.jpg",
                List.of(
                        img("Front", "/images/cars/glanza/front.jpg", "https://commons.wikimedia.org/wiki/File:Toyota_Glanza_(front).jpg", "Agratsa (CC BY-SA 4.0)", "Toyota Glanza front view"),
                        img("Side", "/images/cars/glanza/side.jpg", "https://commons.wikimedia.org/wiki/File:Toyota_Starlet_1.5_XR_Auto_(2022).jpg", "Charles (CC BY 2.0)", "Toyota Glanza/Starlet exterior three-quarter view"),
                        img("Rear", "/images/cars/glanza/rear.jpg", "https://commons.wikimedia.org/wiki/File:Suzuki_Baleno_1.4_GLX_2018_(rear).jpg", "RL GNZLZ (CC BY-SA 2.0)", "Toyota Glanza / Suzuki Baleno platform rear view"),
                        img("Interior", "/images/cars/glanza/interior.jpg", "https://commons.wikimedia.org/wiki/File:2022_Maruti_Suzuki_Baleno_Alpha_(India)_interior.jpg", "DriveSpark (CC BY 3.0)", "Glanza / Baleno shared India-spec cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Daily Driver (Demo)", 5, "Quiet four-cylinder petrol and roomy back seat", "Demo sample review: Very refined idle and smooth clutch action. Rear legroom beats most hatchbacks in class.", 13, 8, "Spacious interiors, Smooth driving experience, Fuel efficient", null),
                        rev("Sample Profile – Errands & Shopping (Demo)", 4, "Practical city cruiser", "Demo sample review: Light controls and good visibility all around.", 6, 20, "Easy city parking, Good air-conditioning", "Light steering feel at high speeds")
                )));

        add(map, new CarSeed(
                "Renault Kwid", "Renault", "Kwid CLIMBER", "REG-RK-1007",
                "Budget-friendly city car that is easy to park and drive.",
                "55.00", 4, "Petrol", "Manual", "Hatchback", 2022,
                "/images/cars/kwid/front.png",
                List.of(
                        img("Front", "/images/cars/kwid/front.png", "https://commons.wikimedia.org/wiki/File:2019_Renault_Kwid_RXT_Facelift.png", "The Drivers Hub (CC BY 3.0)", "Renault Kwid facelift front view"),
                        img("Side", "/images/cars/kwid/side.jpg", "https://commons.wikimedia.org/wiki/File:Renault_KWID_RXT(O).jpg", "Aswïn KP (CC BY-SA 4.0)", "Renault Kwid exterior three-quarter view"),
                        img("Rear", "/images/cars/kwid/rear.jpg", "https://commons.wikimedia.org/wiki/File:2018_Renault_Kwid_1.0_SCe_Iconic_(Brazil),_rear_view.jpg", "Maxi-Napo-99 (CC BY 4.0)", "Renault Kwid rear view"),
                        img("Angle", "/images/cars/kwid/angle.jpg", "https://commons.wikimedia.org/wiki/File:Renault_-_Kwid_-_Kolkata_2016-01-31_9478_(cropped).JPG", "Biswarup Ganguly (CC BY 3.0)", "Renault Kwid Kolkata road view")
                ),
                List.of(
                        rev("Sample Profile – Solo Commuter (Demo)", 4, "Great budget pick for narrow streets", "Demo sample review: Compact footprint makes tight parking spots effortless and hourly cost is very affordable.", 10, 9, "Easy city parking, Budget friendly, High ground clearance", "Basic cabin plastics"),
                        rev("Sample Profile – Short Errands (Demo)", 3, "Best for short urban hops", "Demo sample review: Does the job well in the city; engine feels audible when pushed hard on open highways.", 5, 24, "Fuel efficient, Agile turning radius", "Audible engine on highways")
                )));

        add(map, new CarSeed(
                "Mahindra XUV300", "Mahindra", "XUV300 W4", "REG-MX-1008",
                "Solid build quality with a commanding road presence.",
                "85.00", 5, "Diesel", "Manual", "Compact SUV", 2023,
                "/images/cars/xuv300/front.jpg",
                List.of(
                        img("Front", "/images/cars/xuv300/front.jpg", "https://commons.wikimedia.org/wiki/File:Mahindra_XUV300.jpg", "Wheel Wellz (CC BY 3.0)", "Mahindra XUV300 front three-quarter view"),
                        img("Side", "/images/cars/xuv300/side.jpg", "https://commons.wikimedia.org/wiki/File:Mahindra_XUV_300_1.2T_W8_2024.jpg", "RL GNZLZ (CC BY-SA 2.0)", "Mahindra XUV300 exterior angle view"),
                        img("Rear", "/images/cars/xuv300/rear.jpg", "https://commons.wikimedia.org/wiki/File:2025_Mahindra_XUV_3XO_AX7L_rear.jpg", "LuvsMG481 (CC BY-SA 4.0)", "Mahindra XUV300 / 3XO rear view")
                ),
                List.of(
                        rev("Sample Profile – Intercity Traveler (Demo)", 5, "Wide cabin and punchy diesel pull", "Demo sample review: Feels planted and wide inside, easily seating three in the rear with strong highway overtaking power.", 14, 7, "Strong diesel torque, Wide rear cabin, Solid build quality", "Compact boot depth"),
                        rev("Sample Profile – Weekend Getaway (Demo)", 4, "Confident highway cruiser", "Demo sample review: Suspension handles bad tarmac cleanly; luggage space works best for medium duffels.", 8, 16, "Comfortable for long journeys, Good air-conditioning", "Smaller boot capacity")
                )));

        add(map, new CarSeed(
                "Volkswagen Virtus", "Volkswagen", "Virtus Comfortline", "REG-VW-1009",
                "European build quality with a spacious, refined interior.",
                "90.00", 5, "Petrol", "Automatic", "Sedan", 2023,
                "/images/cars/virtus/front.jpg",
                List.of(
                        img("Front", "/images/cars/virtus/front.jpg", "https://commons.wikimedia.org/wiki/File:2023_Volkswagen_Virtus_Topline_front_20230520_(cropped).jpg", "Dairokkan9 (CC BY-SA 4.0)", "Volkswagen Virtus India-spec front view"),
                        img("Side", "/images/cars/virtus/side.png", "https://commons.wikimedia.org/wiki/File:2022_Volkswagen_Virtus_1.5_GT_(India)_front_view_02.png", "DriveSpark (CC BY 3.0)", "Volkswagen Virtus side-front angle"),
                        img("Rear", "/images/cars/virtus/rear.jpg", "https://commons.wikimedia.org/wiki/File:2023_Volkswagen_Virtus_Topline_rear_20230520.jpg", "Dairokkan9 (CC BY-SA 4.0)", "Volkswagen Virtus India-spec rear view"),
                        img("Interior", "/images/cars/virtus/interior.png", "https://commons.wikimedia.org/wiki/File:2022_Volkswagen_Virtus_1.5_GT_(India)_interior.png", "DriveSpark (CC BY 3.0)", "Volkswagen Virtus India-spec cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Driving Enthusiast (Demo)", 5, "Crisp handling and solid German feel", "Demo sample review: High-speed stability and TSI + automatic responsiveness make highway drives genuinely fun.", 21, 3, "Smooth driving experience, High-speed stability, Large boot space", null),
                        rev("Sample Profile – Family Sedan Renter (Demo)", 4, "Generous ground clearance for a sedan", "Demo sample review: Cleared speed breakers effortlessly with four passengers on board.", 9, 13, "Comfortable for long journeys, High ground clearance", "Firm low-speed ride")
                )));

        add(map, new CarSeed(
                "BMW 3 Series", "BMW", "330i M Sport", "REG-BM-1010",
                "Occasional premium option for a special ride.",
                "150.00", 5, "Petrol", "Automatic", "Luxury Sedan", 2023,
                "/images/cars/bmw3/front.jpg",
                List.of(
                        img("Front", "/images/cars/bmw3/front.jpg", "https://commons.wikimedia.org/wiki/File:2019_BMW_330i_M_Sport_2.0_Front.jpg", "Vauxford (CC BY-SA 4.0)", "BMW 330i M Sport front view"),
                        img("Side", "/images/cars/bmw3/side.jpg", "https://commons.wikimedia.org/wiki/File:BMW_3-Series_(G20)_330i_(2023)_(53490165475).jpg", "Charles (CC BY 2.0)", "BMW 3 Series G20 side-front view"),
                        img("Rear", "/images/cars/bmw3/rear.jpg", "https://commons.wikimedia.org/wiki/File:BMW_330i_M_Sport_(G20).jpg", "Tokumeigakarinoaoshima (CC BY-SA 4.0)", "BMW 330i M Sport G20 rear view"),
                        img("Interior", "/images/cars/bmw3/interior.jpg", "https://commons.wikimedia.org/wiki/File:BMW_G20_LCI_Sensatec_Perforated_Cognac_(2).jpg", "Damian B Oh (CC BY-SA 4.0)", "BMW 3 Series G20 cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Special Occasion (Demo)", 5, "Sharp dynamics and premium cabin finish", "Demo sample review: Crisp steering feedback, effortless 8-speed automatic shifts, and supportive sports seats.", 24, 2, "Smooth driving experience, Premium cabin finish, Effortless acceleration", null),
                        rev("Sample Profile – Chauffeur / Event Ride (Demo)", 5, "Head-turner with refined road manners", "Demo sample review: Whisper-quiet at cruise; lower sporty stance requires caution over tall ramps.", 12, 12, "Refined luxury cabin, Powerful engine", "Low ground clearance on steep ramps")
                )));

        add(map, new CarSeed(
                "Hyundai Creta", "Hyundai", "Creta SX", "REG-HC-1011",
                "Popular mid-size SUV with refined cabin, panoramic feel, and smooth highway composure.",
                "95.00", 5, "Petrol", "Automatic", "Mid-Size SUV", 2023,
                "/images/cars/creta/front.jpg",
                List.of(
                        img("Front", "/images/cars/creta/front.jpg", "https://commons.wikimedia.org/wiki/File:2021_Hyundai_Creta_SX(O)_CRDi_(India)_front_view.jpg", "Dairokkan9 (CC BY-SA 4.0)", "Hyundai Creta India-spec front view"),
                        img("Side", "/images/cars/creta/side.jpg", "https://commons.wikimedia.org/wiki/File:2022_Hyundai_Creta_Prime_(Indonesia)_front_view.jpg", "Andra Febrian (CC BY-SA 4.0)", "Hyundai Creta exterior angle view"),
                        img("Rear", "/images/cars/creta/rear.jpg", "https://commons.wikimedia.org/wiki/File:2022_Hyundai_Creta_SEL_(Rear).jpg", "Chanokchon (CC BY-SA 4.0)", "Hyundai Creta rear view"),
                        img("Interior", "/images/cars/creta/interior.jpg", "https://commons.wikimedia.org/wiki/File:Hyundai_Creta_SU2_1.5_GLS_-_interior_view.jpg", "Ethan Llamas (CC BY-SA 4.0)", "Hyundai Creta cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Family Weekend (Demo)", 5, "Balanced SUV for city and highway alike", "Demo sample review: Very comfortable seats, strong AC even in summer afternoons, and smooth automatic cruising.", 27, 4, "Comfortable for long journeys, Good air-conditioning, Spacious interiors", null),
                        rev("Sample Profile – Road Tripper (Demo)", 4, "Refined cabin and effortless ergonomics", "Demo sample review: Light controls and great visibility; tuned more for comfort than aggressive cornering.", 14, 10, "Smooth driving experience, Quiet cabin", "Body roll in fast corners"),
                        rev("Sample Profile – Airport Run (Demo)", 5, "Roomy boot and stress-free drive", "Demo sample review: Accommodated three suitcases comfortably with plenty of rear headroom.", 9, 21, "Spacious boot, Comfortable rear bench", null)
                )));

        add(map, new CarSeed(
                "Kia Seltos", "Kia", "Seltos HTX", "REG-KS-1012",
                "Sporty mid-size SUV with crisp styling, modern tech, and composed highway manners.",
                "95.00", 5, "Petrol", "Automatic", "Mid-Size SUV", 2023,
                "/images/cars/seltos/front.jpg",
                List.of(
                        img("Front", "/images/cars/seltos/front.jpg", "https://commons.wikimedia.org/wiki/File:2020_Kia_Seltos_SX_-_Front.jpg", "Areaseven (CC BY-SA 4.0)", "Kia Seltos front view"),
                        img("Side", "/images/cars/seltos/side.jpg", "https://commons.wikimedia.org/wiki/File:White_KIA_Seltos_(Front).jpg", "Benespit (CC BY-SA 4.0)", "Kia Seltos exterior three-quarter view"),
                        img("Rear", "/images/cars/seltos/rear.jpg", "https://commons.wikimedia.org/wiki/File:2020_Kia_Seltos_SX_-_Rear.jpg", "Areaseven (CC BY-SA 4.0)", "Kia Seltos rear view"),
                        img("Interior", "/images/cars/seltos/interior.jpg", "https://commons.wikimedia.org/wiki/File:2020_Kia_Seltos_SX_-_Interior_1.jpg", "Areaseven (CC BY-SA 4.0)", "Kia Seltos dashboard and interior")
                ),
                List.of(
                        rev("Sample Profile – Tech & Comfort (Demo)", 5, "Sharp cockpit and confident handling", "Demo sample review: Well-sorted ergonomics, responsive automatic transmission, and crisp infotainment.", 19, 5, "Modern cabin, Smooth driving experience, Good air-conditioning", null),
                        rev("Sample Profile – Highway Cruiser (Demo)", 4, "Planted feel on expressways", "Demo sample review: Feels composed at cruising speed; suspension is slightly firmer than softer rivals.", 11, 18, "High-speed stability, Spacious interiors", "Slightly firm ride on broken roads")
                )));

        add(map, new CarSeed(
                "Toyota Fortuner", "Toyota", "Fortuner 4x2 AT", "REG-TF-1013",
                "Full-size 7-seater SUV built for commanding highway and group travel.",
                "160.00", 7, "Diesel", "Automatic", "Full-Size SUV", 2023,
                "/images/cars/fortuner/front.jpg",
                List.of(
                        img("Front", "/images/cars/fortuner/front.jpg", "https://commons.wikimedia.org/wiki/File:2021_Toyota_Fortuner_SRZ_2.7_4x2_(Indonesia)_front_view_01.jpg", "Andra Febrian (CC BY-SA 4.0)", "Toyota Fortuner front view"),
                        img("Side", "/images/cars/fortuner/side.jpg", "https://commons.wikimedia.org/wiki/File:Toyota_Fortuner_(AN160)_Front.jpg", "M.rJirapat (CC BY-SA 4.0)", "Toyota Fortuner exterior angle view"),
                        img("Rear", "/images/cars/fortuner/rear.jpg", "https://commons.wikimedia.org/wiki/File:Toyota_Fortuner_LTD_4x2_rear_20221019.jpg", "Ethan Llamas (CC BY-SA 4.0)", "Toyota Fortuner rear view"),
                        img("Interior", "/images/cars/fortuner/interior.jpg", "https://commons.wikimedia.org/wiki/File:Toyota_Fortuner_LTD_4x2_interior_20221019.jpg", "Ethan Llamas (CC BY-SA 4.0)", "Toyota Fortuner cabin interior")
                ),
                List.of(
                        rev("Sample Profile – Group Road Trip (Demo)", 5, "Unmatched presence and 7-seat utility", "Demo sample review: Effortless diesel torque for hill climbs and full-family highway runs with dual-zone cooling.", 23, 3, "Comfortable for long journeys, Strong diesel torque, 7-seater practicality", null),
                        rev("Sample Profile – Outstation Hire (Demo)", 4, "Go-anywhere confidence", "Demo sample review: Heavy-duty ladder-frame build handles rough patches easily; steering is heavier at parking speeds.", 10, 14, "High ground clearance, Good air-conditioning", "Heavy steering in tight parking")
                )));

        add(map, new CarSeed(
                "Mahindra Thar", "Mahindra", "Thar LX Hard Top", "REG-MT-1014",
                "Iconic 4x4 adventure SUV ready for scenic highways and rugged trails.",
                "110.00", 4, "Diesel", "Automatic", "Off-Road SUV", 2023,
                "/images/cars/thar/front.jpg",
                List.of(
                        img("Front", "/images/cars/thar/front.jpg", "https://commons.wikimedia.org/wiki/File:Mahindra_Thar_SUV_in_%22Red_Rage%22_color_at_Ashiana_Brahmanda,_East_Singbhum_India_(Ank_Kumar,_Infosys_limited)_01.jpg", "Ank Kumar (CC BY-SA 4.0)", "Mahindra Thar front three-quarter view"),
                        img("Side", "/images/cars/thar/side.jpg", "https://commons.wikimedia.org/wiki/File:Mahindra_Thar_Photoshoot_at_Perupalem_Beach_(West_Godavari_District,_AP,_India)_Djdavid.jpg", "DjDavid1998 (CC BY-SA 4.0)", "Mahindra Thar side outdoor view"),
                        img("Rear", "/images/cars/thar/rear.jpg", "https://commons.wikimedia.org/wiki/File:Mahindra_Thar_in_maroon,_rear_right.jpg", "Arjun Mohan (CC BY-SA 2.0)", "Mahindra Thar rear view"),
                        img("Angle", "/images/cars/thar/angle.jpg", "https://commons.wikimedia.org/wiki/File:4th_International_Auto_Show,_Bangalore_(2025)_142.jpg", "Gpkp (CC BY-SA 4.0)", "Mahindra Thar auto show angle")
                ),
                List.of(
                        rev("Sample Profile – Adventure Seeker (Demo)", 5, "Fun, commanding view and trail capability", "Demo sample review: Towering driving position and torquey diesel engine make hill drives memorable.", 20, 4, "High ground clearance, Strong diesel torque, Iconic road presence", "Limited rear boot space"),
                        rev("Sample Profile – Weekend Escape (Demo)", 4, "Great two-person getaway machine", "Demo sample review: Hard top keeps highway noise reasonable; best packed with soft duffel bags.", 11, 15, "Fun to drive, Good air-conditioning", "Bouncy rear ride on undulations")
                )));

        return map;
    }

    private static void add(Map<String, CarSeed> map, CarSeed seed) {
        map.put(seed.registration, seed);
    }

    private static ImageSeed img(String viewType, String localPath, String sourceUrl, String attribution, String description) {
        return new ImageSeed(viewType, localPath, sourceUrl, attribution, description);
    }

    private static ReviewSeed rev(String reviewerName, int rating, String title, String comment,
                                  int helpful, int daysAgo, String pros, String cons) {
        return new ReviewSeed(reviewerName, rating, title, comment, helpful, daysAgo, pros, cons);
    }

    private record ImageSeed(String viewType, String localPath, String sourceUrl, String attribution, String description) {}

    private record ReviewSeed(String reviewerName, int rating, String title, String comment,
                              int helpful, int daysAgo, String pros, String cons) {}

    private record CarSeed(
            String name, String brand, String model, String registration, String description,
            String pricePerHour, int seats, String fuel, String transmission, String category, int year,
            String primaryImage, List<ImageSeed> images, List<ReviewSeed> reviews) {}
}
