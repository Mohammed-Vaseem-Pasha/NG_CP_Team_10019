package com.carebridge.config;

import com.carebridge.model.CommunityHelper;
import com.carebridge.model.Driver;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.User;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.TravelVehicleType;
import com.carebridge.model.enums.UserRole;
import com.carebridge.model.enums.VerificationStatus;
import com.carebridge.repository.CommunityHelperRepository;
import com.carebridge.repository.DriverRepository;
import com.carebridge.repository.ServiceProviderRepository;
import com.carebridge.repository.UserRepository;
import com.carebridge.util.PasswordUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds Warangal-only demo user/provider accounts, verified local providers,
 * community helpers, and Warangal Auto/Bike Taxi/Cab drivers.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    @Value("${carebridge.seed.enabled:true}")
    private boolean seedEnabled;

    @Value("${carebridge.demo.reset-bookings:false}")
    private boolean resetDemoBookings;

    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;
    private final CommunityHelperRepository helperRepository;
    private final DriverRepository driverRepository;
    private final JdbcTemplate jdbcTemplate;

    public DataInitializer(
            UserRepository userRepository,
            ServiceProviderRepository providerRepository,
            CommunityHelperRepository helperRepository,
            DriverRepository driverRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.helperRepository = helperRepository;
        this.driverRepository = driverRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        ensureCompatibleColumnTypes();

        if (resetDemoBookings) {
            cleanupDemoBookingsAndResetSequences();
        }

        if (!seedEnabled) {
            return;
        }

        if (providerRepository.count() == 0) {
            seedUsersAndProviders();
        }

        if (driverRepository.count() == 0) {
            seedWarangalDrivers();
        }

        ensureWarangalOnlyProvidersAndHelpers();
        ensureDemoDriverAccount();
    }

    /**
     * Converts any legacy MySQL ENUM columns created by older Hibernate/DDL runs
     * into VARCHAR(50) so roles like DRIVER and ride statuses never truncate.
     */
    private void ensureCompatibleColumnTypes() {
        List<String> alterStatements = List.of(
                "ALTER TABLE users MODIFY COLUMN role VARCHAR(50) NOT NULL DEFAULT 'USER'",
                "ALTER TABLE drivers MODIFY COLUMN role VARCHAR(50) NULL DEFAULT 'DRIVER'",
                "ALTER TABLE drivers MODIFY COLUMN vehicle_type VARCHAR(50) NOT NULL",
                "ALTER TABLE drivers MODIFY COLUMN availability VARCHAR(30) NOT NULL DEFAULT 'ONLINE'",
                "ALTER TABLE travel_bookings MODIFY COLUMN vehicle_type VARCHAR(50) NOT NULL",
                "ALTER TABLE travel_bookings MODIFY COLUMN status VARCHAR(50) NOT NULL DEFAULT 'REQUESTED'",
                "ALTER TABLE travel_bookings ADD COLUMN passenger_name VARCHAR(120) NULL",
                "ALTER TABLE bookings ADD COLUMN booking_number BIGINT NULL",
                "ALTER TABLE bookings ADD COLUMN booking_code VARCHAR(30) NULL",
                "ALTER TABLE travel_bookings ADD COLUMN booking_number BIGINT NULL",
                "ALTER TABLE travel_bookings ADD COLUMN booking_code VARCHAR(30) NULL",
                "ALTER TABLE vehicle_emergencies ADD COLUMN booking_number BIGINT NULL",
                "ALTER TABLE vehicle_emergencies ADD COLUMN booking_code VARCHAR(30) NULL",
                "ALTER TABLE service_requests ADD COLUMN booking_number BIGINT NULL",
                "ALTER TABLE service_requests ADD COLUMN booking_code VARCHAR(30) NULL"
        );
        for (String sql : alterStatements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ignored) {
                // Table or column may not exist on first boot before DDL or on non-MySQL dialects
            }
        }
    }

    /**
     * Clears only transactional demo data (bookings, requests, notifications, chats)
     * and resets AUTO_INCREMENT counters while keeping users, providers, helpers, and drivers intact.
     */
    private void cleanupDemoBookingsAndResetSequences() {
        List<String> statements = List.of(
                "SET FOREIGN_KEY_CHECKS = 0",
                "DELETE FROM travel_chat_messages",
                "DELETE FROM chat_messages",
                "DELETE FROM booking_notifications",
                "DELETE FROM bookings",
                "DELETE FROM travel_bookings",
                "DELETE FROM vehicle_emergencies",
                "DELETE FROM service_requests",
                "ALTER TABLE travel_chat_messages AUTO_INCREMENT = 1",
                "ALTER TABLE chat_messages AUTO_INCREMENT = 1",
                "ALTER TABLE booking_notifications AUTO_INCREMENT = 1",
                "ALTER TABLE bookings AUTO_INCREMENT = 1",
                "ALTER TABLE travel_bookings AUTO_INCREMENT = 1",
                "ALTER TABLE vehicle_emergencies AUTO_INCREMENT = 1",
                "ALTER TABLE service_requests AUTO_INCREMENT = 1",
                "SET FOREIGN_KEY_CHECKS = 1"
        );
        for (String sql : statements) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception ignored) {
                // Ignore if a table has not been initialized yet
            }
        }
    }

    private void seedUsersAndProviders() {
        // Demo User Account (Warangal)
        User demoUser = new User();
        demoUser.setName("Aarav Reddy");
        demoUser.setEmail("user@carebridge.com");
        demoUser.setPhone("9876543210");
        demoUser.setPassword(PasswordUtils.hashPassword("password123"));
        demoUser.setAddress("Hanamkonda, Warangal, Telangana, India");
        demoUser.setLatitude(18.0072);
        demoUser.setLongitude(79.5584);
        demoUser.setRole(UserRole.USER);
        userRepository.save(demoUser);

        // Demo Provider Account linked to Warangal Chowk Bike Mechanic
        User demoProviderUser = new User();
        demoProviderUser.setName("Ravi Auto & Bike Service");
        demoProviderUser.setEmail("provider@carebridge.com");
        demoProviderUser.setPhone("9845011223");
        demoProviderUser.setPassword(PasswordUtils.hashPassword("password123"));
        demoProviderUser.setAddress("Warangal Chowk, Warangal, Telangana, India");
        demoProviderUser.setLatitude(17.9698);
        demoProviderUser.setLongitude(79.5935);
        demoProviderUser.setRole(UserRole.PROVIDER);
        User savedProviderUser = userRepository.save(demoProviderUser);

        // Bike Mechanics (Warangal, Kazipet, Hanamkonda)
        ServiceProvider raviBike = buildProvider(
                savedProviderUser.getId(), "Ravi Auto & Bike Service", "9845011223", "provider@carebridge.com",
                ProviderType.VEHICLE_MECHANIC, "Bike Mechanic", 8, "Warangal",
                "Warangal, Telangana, India", 17.9698, 79.5935, true, 4.8, 250.0
        );

        ServiceProvider kazipetBike = buildProvider(
                null, "Kazipet Two-Wheeler Garage", "9845011299", "kazipetbike@carebridge.com",
                ProviderType.VEHICLE_MECHANIC, "Bike Mechanic", 6, "Kazipet",
                "Kazipet, Warangal, Telangana, India", 17.9784, 79.5150, true, 4.7, 220.0
        );

        // Car Mechanic (Subedari, Warangal)
        ServiceProvider kiranCar = buildProvider(
                null, "Kakatiya Car Mechanic Care", "9845022334", "kakatiyacar@carebridge.com",
                ProviderType.VEHICLE_MECHANIC, "Car Mechanic & Battery Jumpstart", 10, "Subedari",
                "Subedari, Warangal, Telangana, India", 18.0010, 79.5535, true, 4.7, 450.0
        );

        // Plumbers (Kothawada, Lashkar Bazaar)
        ServiceProvider maheshPlumber = buildProvider(
                null, "Srinivas Quick Plumbers", "9845033445", "srinivas@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "Plumbing", 7, "Kothawada",
                "Kothawada, Warangal, Telangana, India", 17.9652, 79.5892, true, 4.9, 299.0
        );

        ServiceProvider lashkarPlumber = buildProvider(
                null, "Lashkar Bazaar Plumbing Works", "9845033488", "lashkarplumb@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "Plumbing", 5, "Lashkar Bazaar",
                "Lashkar Bazaar, Warangal, Telangana, India", 18.0091, 79.5620, true, 4.7, 279.0
        );

        // Electricians (Kazipet, Balasamudram)
        ServiceProvider deepakElectric = buildProvider(
                null, "Kazipet Spark Electricians", "9845044556", "spark@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "Electrical", 6, "Kazipet",
                "Kazipet, Warangal, Telangana, India", 17.9784, 79.5150, true, 4.8, 249.0
        );

        ServiceProvider balaElectric = buildProvider(
                null, "Balasamudram Power Care", "9845044599", "balapower@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "Electrical", 8, "Balasamudram",
                "Balasamudram, Warangal, Telangana, India", 18.0022, 79.5661, true, 4.7, 260.0
        );

        // AC Mechanics (Hanamkonda, Nakkalagutta)
        ServiceProvider hanamkondaAc = buildProvider(
                null, "CoolCare AC Mechanics", "9845055667", "coolcare@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "AC Mechanic & Repair", 9, "Hanamkonda",
                "Hanamkonda, Warangal, Telangana, India", 18.0072, 79.5584, true, 4.9, 499.0
        );

        ServiceProvider nakkalaguttaAc = buildProvider(
                null, "Nakkalagutta CoolAir AC", "9845055688", "nakkalaguttaac@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "AC Mechanic & Appliance repair", 7, "Nakkalagutta",
                "Nakkalagutta, Warangal, Telangana, India", 18.0045, 79.5598, true, 4.8, 450.0
        );

        // Cleaning & Renovation (Subedari)
        ServiceProvider cleanHome = buildProvider(
                null, "Warangal SparkleHome Services", "9845066778", "sparkle@carebridge.com",
                ProviderType.HOME_TECHNICIAN, "Cleaning & Renovation", 5, "Subedari",
                "Subedari, Warangal, Telangana, India", 18.0010, 79.5535, true, 4.6, 599.0
        );

        // Community Helpers (Hanamkonda, Kazipet)
        ServiceProvider anitaProvider = buildProvider(
                null, "Anita Devi", "9845077889", "anita@carebridge.com",
                ProviderType.COMMUNITY_HELPER, "Community Helper - Elder assistance, Medicine pickup",
                4, "Hanamkonda", "Hanamkonda, Warangal, Telangana, India", 18.0072, 79.5584, true, 4.9, 150.0
        );

        ServiceProvider sureshProvider = buildProvider(
                null, "Suresh Goud", "9845088990", "suresh@carebridge.com",
                ProviderType.COMMUNITY_HELPER, "Community Helper - Grocery pickup, Small household work",
                3, "Kazipet", "Kazipet, Warangal, Telangana, India", 17.9784, 79.5150, true, 4.7, 120.0
        );

        List<ServiceProvider> savedProviders = providerRepository.saveAll(List.of(
                raviBike, kazipetBike, kiranCar, maheshPlumber, lashkarPlumber,
                deepakElectric, balaElectric, hanamkondaAc, nakkalaguttaAc, cleanHome,
                anitaProvider, sureshProvider
        ));

        ServiceProvider savedAnita = savedProviders.get(10);
        ServiceProvider savedSuresh = savedProviders.get(11);

        CommunityHelper h1 = new CommunityHelper();
        h1.setProviderId(savedAnita.getId());
        h1.setName(savedAnita.getName());
        h1.setPhone(savedAnita.getPhone());
        h1.setSkills("Elder assistance, Medicine pickup, MGM Hospital escort");
        h1.setLocation(savedAnita.getLocation());
        h1.setLatitude(savedAnita.getLatitude());
        h1.setLongitude(savedAnita.getLongitude());
        h1.setCharges(150.0);
        h1.setAvailability(true);
        h1.setRating(4.9);

        CommunityHelper h2 = new CommunityHelper();
        h2.setProviderId(savedSuresh.getId());
        h2.setName(savedSuresh.getName());
        h2.setPhone(savedSuresh.getPhone());
        h2.setSkills("Grocery pickup, Small household work, Parcel drop");
        h2.setLocation(savedSuresh.getLocation());
        h2.setLatitude(savedSuresh.getLatitude());
        h2.setLongitude(savedSuresh.getLongitude());
        h2.setCharges(120.0);
        h2.setAvailability(true);
        h2.setRating(4.7);

        helperRepository.saveAll(List.of(h1, h2));
    }

    private void seedWarangalDrivers() {
        driverRepository.saveAll(List.of(
                buildDriver("Raju Auto Services", "9849011101", TravelVehicleType.AUTO, "TS03 UA 4521",
                        "Hanamkonda", "Hanamkonda Chowrasta, Warangal, Telangana, India", 18.0072, 79.5584, 4.8),
                buildDriver("Venkat Station Auto", "9849011102", TravelVehicleType.AUTO, "TS03 UB 8812",
                        "Warangal Railway Station", "Warangal Railway Station, Warangal, Telangana, India", 17.9714, 79.6012, 4.7),
                buildDriver("Kiran Bike Taxi", "9849011103", TravelVehicleType.BIKE_TAXI, "TS03 EC 3390",
                        "Kazipet", "Kazipet Junction, Warangal, Telangana, India", 17.9784, 79.5150, 4.9),
                buildDriver("Naveen Quick Ride", "9849011104", TravelVehicleType.BIKE_TAXI, "TS03 ED 7124",
                        "Subedari", "Subedari, Hanamkonda, Warangal, Telangana, India", 18.0010, 79.5535, 4.8),
                buildDriver("Sri Sai Cab Warangal", "9849011105", TravelVehicleType.CAB, "TS03 TA 1905",
                        "Hanamkonda", "Nakkalagutta, Hanamkonda, Warangal, Telangana, India", 18.0045, 79.5598, 4.9),
                buildDriver("Kakatiya Cabs", "9849011106", TravelVehicleType.CAB, "TS03 TB 6420",
                        "Warangal Railway Station", "Warangal Railway Station, Warangal, Telangana, India", 17.9714, 79.6012, 4.8)
        ));
    }

    private void ensureWarangalOnlyProvidersAndHelpers() {
        List<String> allowedAreas = List.of(
                "Warangal", "Hanamkonda", "Kazipet", "Subedari",
                "Bollikunta", "Nakkalagutta", "Hunter Road", "Madikonda",
                "Balasamudram", "Kothawada", "Lashkar Bazaar"
        );
        double[][] areaCoords = new double[][]{
                {17.9689, 79.5941},
                {18.0072, 79.5584},
                {17.9784, 79.5150},
                {18.0010, 79.5535},
                {17.8942, 79.6025},
                {18.0045, 79.5598},
                {17.9882, 79.5673},
                {17.9675, 79.4882},
                {18.0022, 79.5661},
                {17.9652, 79.5892},
                {18.0091, 79.5620}
        };

        List<ServiceProvider> providers = providerRepository.findAll();
        for (int i = 0; i < providers.size(); i++) {
            ServiceProvider p = providers.get(i);
            String locLower = p.getLocation() != null ? p.getLocation().toLowerCase() : "";
            String areaLower = p.getArea() != null ? p.getArea().toLowerCase() : "";
            int matchedIdx = -1;
            for (int j = 0; j < allowedAreas.size(); j++) {
                String a = allowedAreas.get(j).toLowerCase();
                if (areaLower.contains(a) || locLower.contains(a)) {
                    matchedIdx = j;
                    break;
                }
            }
            boolean hasExternal = locLower.contains("hyderabad") || locLower.contains("bengaluru")
                    || locLower.contains("bangalore") || locLower.contains("mumbai")
                    || locLower.contains("delhi") || locLower.contains("chennai")
                    || locLower.contains("indiranagar") || locLower.contains("koramangala")
                    || locLower.contains("madhapur") || locLower.contains("gachibowli")
                    || locLower.contains("secunderabad") || locLower.contains("pune")
                    || locLower.contains("kolkata");

            if (matchedIdx < 0 || hasExternal) {
                int idx = i % allowedAreas.size();
                String areaName = allowedAreas.get(idx);
                p.setArea(areaName);
                p.setLocation(areaName + ", Warangal, Telangana, India");
                p.setLatitude(areaCoords[idx][0]);
                p.setLongitude(areaCoords[idx][1]);
                providerRepository.save(p);
            }
        }

        List<CommunityHelper> helpers = helperRepository.findAll();
        for (int i = 0; i < helpers.size(); i++) {
            CommunityHelper h = helpers.get(i);
            String locLower = h.getLocation() != null ? h.getLocation().toLowerCase() : "";
            int matchedIdx = -1;
            for (int j = 0; j < allowedAreas.size(); j++) {
                if (locLower.contains(allowedAreas.get(j).toLowerCase())) {
                    matchedIdx = j;
                    break;
                }
            }
            if (matchedIdx < 0 || locLower.contains("hyderabad") || locLower.contains("bengaluru")) {
                int idx = i % allowedAreas.size();
                String areaName = allowedAreas.get(idx);
                h.setLocation(areaName + ", Warangal, Telangana, India");
                h.setLatitude(areaCoords[idx][0]);
                h.setLongitude(areaCoords[idx][1]);
                helperRepository.save(h);
            }
        }
    }

    private void ensureDemoDriverAccount() {
        User demoDriverUser = userRepository.findByEmailIgnoreCase("driver@carebridge.com")
                .orElseGet(User::new);

        demoDriverUser.setName("Ravi Kumar");
        demoDriverUser.setEmail("driver@carebridge.com");
        demoDriverUser.setPhone("9849011105");
        demoDriverUser.setPassword(PasswordUtils.hashPassword("driver123"));
        demoDriverUser.setAddress("Warangal, Telangana, India");
        demoDriverUser.setLatitude(17.9689);
        demoDriverUser.setLongitude(79.5941);
        demoDriverUser.setRole(UserRole.DRIVER);
        User savedDriverUser = userRepository.save(demoDriverUser);

        Driver demoDriver = driverRepository.findByUserId(savedDriverUser.getId())
                .or(() -> driverRepository.findByEmailIgnoreCase("driver@carebridge.com"))
                .orElseGet(Driver::new);

        demoDriver.setUserId(savedDriverUser.getId());
        demoDriver.setName("Ravi Kumar");
        demoDriver.setEmail("driver@carebridge.com");
        demoDriver.setPassword(savedDriverUser.getPassword());
        demoDriver.setRole(UserRole.DRIVER);
        demoDriver.setPhone("9849011105");
        demoDriver.setVehicleType(TravelVehicleType.CAB);
        demoDriver.setVehicleNumber("TS 09 AB 1234");
        demoDriver.setArea("Warangal");
        demoDriver.setLocation("Warangal");
        demoDriver.setAddress("Warangal, Telangana, India");
        demoDriver.setLatitude(17.9689);
        demoDriver.setLongitude(79.5941);
        demoDriver.setAvailability(ProviderAvailability.ONLINE);
        demoDriver.setRating(4.9);
        driverRepository.save(demoDriver);
    }

    private ServiceProvider buildProvider(
            Long userId,
            String name,
            String phone,
            String email,
            ProviderType type,
            String category,
            int experience,
            String area,
            String location,
            double lat,
            double lng,
            boolean available,
            double rating,
            double charges
    ) {
        ServiceProvider p = new ServiceProvider();
        p.setUserId(userId);
        p.setName(name);
        p.setPhone(phone);
        p.setEmail(email);
        p.setProviderType(type);
        p.setServiceCategory(category);
        p.setExperience(experience);
        p.setArea(area);
        p.setLocation(location);
        p.setLatitude(lat);
        p.setLongitude(lng);
        p.setAvailability(available ? ProviderAvailability.ONLINE : ProviderAvailability.OFFLINE);
        p.setRating(rating);
        p.setVerificationStatus(VerificationStatus.VERIFIED);
        p.setCharges(charges);
        return p;
    }

    private Driver buildDriver(
            String name,
            String phone,
            TravelVehicleType type,
            String vehicleNumber,
            String area,
            String address,
            double lat,
            double lng,
            double rating
    ) {
        Driver d = new Driver();
        d.setName(name);
        d.setEmail(name.toLowerCase().replaceAll("[^a-z0-9]", "") + "@carebridge.com");
        d.setPassword(PasswordUtils.hashPassword("driver123"));
        d.setRole(UserRole.DRIVER);
        d.setPhone(phone);
        d.setVehicleType(type);
        d.setVehicleNumber(vehicleNumber);
        d.setArea(area);
        d.setLocation(area);
        d.setAddress(address);
        d.setLatitude(lat);
        d.setLongitude(lng);
        d.setAvailability(ProviderAvailability.ONLINE);
        d.setRating(rating);
        return d;
    }
}
