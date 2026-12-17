package com.carebridge.service;

import com.carebridge.dto.ChatMessageRequest;
import com.carebridge.dto.TravelBookingRequest;
import com.carebridge.dto.TravelBookingResponse;
import com.carebridge.dto.TravelRoutePreviewResponse;
import com.carebridge.dto.TravelRouteRequest;
import com.carebridge.exception.BadRequestException;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.Driver;
import com.carebridge.model.TravelBooking;
import com.carebridge.model.TravelChatMessage;
import com.carebridge.model.User;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.TravelBookingStatus;
import com.carebridge.model.enums.TravelVehicleType;
import com.carebridge.repository.DriverRepository;
import com.carebridge.repository.TravelBookingRepository;
import com.carebridge.repository.TravelChatRepository;
import com.carebridge.repository.UserRepository;
import com.carebridge.service.WarangalGeoService.WarangalPlace;
import com.carebridge.util.BookingCodeFormatter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Isolated Travel Booking & Driver Dispatch Service.
 * Uses ONLY Driver, DriverRepository, TravelBooking, TravelBookingRepository, and TravelChatRepository.
 * Does NOT interact with ServiceProvider or home-service Booking modules.
 */
@Service
public class TravelService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final WarangalGeoService geoService;
    private final DriverRepository driverRepository;
    private final TravelBookingRepository travelBookingRepository;
    private final TravelChatRepository travelChatRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public TravelService(
            WarangalGeoService geoService,
            DriverRepository driverRepository,
            TravelBookingRepository travelBookingRepository,
            TravelChatRepository travelChatRepository,
            UserRepository userRepository,
            UserService userService,
            ObjectMapper objectMapper
    ) {
        this.geoService = geoService;
        this.driverRepository = driverRepository;
        this.travelBookingRepository = travelBookingRepository;
        this.travelChatRepository = travelChatRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .build();
    }

    public List<Driver> findNearbyDrivers(TravelVehicleType vehicleType, Double refLat, Double refLng) {
        List<Driver> drivers = vehicleType != null
                ? driverRepository.findByVehicleTypeAndAvailability(vehicleType, ProviderAvailability.ONLINE)
                : driverRepository.findByAvailability(ProviderAvailability.ONLINE);

        double lat = refLat != null ? refLat : WarangalGeoService.DEFAULT_WARANGAL_LAT;
        double lng = refLng != null ? refLng : WarangalGeoService.DEFAULT_WARANGAL_LNG;

        return drivers.stream()
                .sorted(Comparator.comparingDouble(d -> haversineKm(lat, lng, d.getLatitude(), d.getLongitude())))
                .collect(Collectors.toList());
    }

    public Driver getDriverById(Long driverId) {
        return driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with ID: " + driverId));
    }

    public Driver getDriverByUserId(Long userId) {
        return driverRepository.findByUserId(userId)
                .or(() -> userRepository.findById(userId)
                        .flatMap(u -> driverRepository.findByEmailIgnoreCase(u.getEmail())))
                .or(() -> driverRepository.findById(userId)
                        .filter(d -> d.getUserId() == null))
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found for user ID: " + userId));
    }

    @Transactional
    public Driver updateDriverStatus(Long driverId, ProviderAvailability availability) {
        Driver driver = getDriverById(driverId);
        driver.setAvailability(availability);
        return driverRepository.save(driver);
    }

    @Transactional
    public Driver updateDriverProfile(Long driverId, java.util.Map<String, String> payload) {
        Driver driver = getDriverById(driverId);
        if (payload.containsKey("name") && payload.get("name") != null && !payload.get("name").isBlank()) {
            driver.setName(payload.get("name").trim());
        }
        if (payload.containsKey("phone") && payload.get("phone") != null && !payload.get("phone").isBlank()) {
            driver.setPhone(payload.get("phone").trim());
        }
        if (payload.containsKey("vehicleNumber") && payload.get("vehicleNumber") != null && !payload.get("vehicleNumber").isBlank()) {
            driver.setVehicleNumber(payload.get("vehicleNumber").trim());
        }
        if (payload.containsKey("vehicleType") && payload.get("vehicleType") != null && !payload.get("vehicleType").isBlank()) {
            try {
                driver.setVehicleType(TravelVehicleType.valueOf(payload.get("vehicleType").trim().toUpperCase()));
            } catch (IllegalArgumentException ignored) {
                // Keep existing vehicleType if unrecognized
            }
        }
        if (payload.containsKey("location") && payload.get("location") != null && !payload.get("location").isBlank()) {
            String loc = payload.get("location").trim();
            driver.setLocation(loc);
            driver.setArea(loc);
            driver.setAddress(loc);
        }
        Driver saved = driverRepository.save(driver);
        if (saved.getUserId() != null) {
            userRepository.findById(saved.getUserId()).ifPresent(u -> {
                u.setName(saved.getName());
                u.setPhone(saved.getPhone());
                u.setAddress(saved.getLocation());
                userRepository.save(u);
            });
        }
        return saved;
    }

    public TravelRoutePreviewResponse previewRoute(TravelRouteRequest request) {
        TravelVehicleType vehicleType = request.getVehicleType() != null ? request.getVehicleType() : TravelVehicleType.CAB;

        GeoPoint pickup = resolveLocationCoordinates(
                request.getPickupLocation(),
                request.getPickupLatitude(),
                request.getPickupLongitude()
        );
        GeoPoint destination = resolveLocationCoordinates(
                request.getDestinationLocation(),
                request.getDestinationLatitude(),
                request.getDestinationLongitude()
        );

        RouteEstimate metrics = calculateRouteMetrics(
                pickup,
                destination,
                vehicleType,
                request.getDistanceKm(),
                request.getEstimatedMinutes()
        );
        List<Driver> nearbyDrivers = findNearbyDrivers(vehicleType, pickup.latitude, pickup.longitude);

        TravelRoutePreviewResponse response = new TravelRoutePreviewResponse();
        response.setValid(true);
        response.setRouteAvailable(true);
        response.setMessage("Route calculated successfully");
        response.setVehicleType(vehicleType);
        response.setPickupLocation(pickup.displayName);
        response.setDestinationLocation(destination.displayName);
        response.setPickupArea(pickup.shortName);
        response.setPickupAddress(pickup.displayName);
        response.setPickupLatitude(pickup.latitude);
        response.setPickupLongitude(pickup.longitude);
        response.setDestinationArea(destination.shortName);
        response.setDestinationAddress(destination.displayName);
        response.setDestinationLatitude(destination.latitude);
        response.setDestinationLongitude(destination.longitude);
        response.setDistance(metrics.distanceKm + " km");
        response.setEstimatedTime(metrics.estimatedMinutes + " mins");
        response.setDistanceKm(metrics.distanceKm);
        response.setEstimatedMinutes(metrics.estimatedMinutes);
        response.setEstimatedFare(metrics.estimatedFare);
        response.setNearbyDrivers(nearbyDrivers);
        return response;
    }

    /**
     * Step 1 of Travel Flow: User creates a ride request (status = REQUESTED).
     * Multiple concurrent rides per user (e.g., for parents/family) are allowed.
     * Request is routed strictly to ONLINE drivers matching the requested vehicleType.
     */
    @Transactional
    public TravelBookingResponse createTravelBooking(TravelBookingRequest request) {
        User customer = userService.findUserEntity(request.getUserId());

        if (request.getPickupLocation() == null || request.getPickupLocation().isBlank()
                || request.getDestinationLocation() == null || request.getDestinationLocation().isBlank()) {
            throw new BadRequestException("Pickup and destination locations are required.");
        }

        GeoPoint pickup = resolveLocationCoordinates(
                request.getPickupLocation(),
                request.getPickupLatitude(),
                request.getPickupLongitude()
        );
        GeoPoint destination = resolveLocationCoordinates(
                request.getDestinationLocation(),
                request.getDestinationLatitude(),
                request.getDestinationLongitude()
        );

        RouteEstimate metrics = calculateRouteMetrics(
                pickup,
                destination,
                request.getVehicleType(),
                request.getDistanceKm(),
                request.getEstimatedMinutes()
        );

        Driver preferredDriver = null;
        if (request.getDriverId() != null) {
            preferredDriver = getDriverById(request.getDriverId());
            if (preferredDriver.getVehicleType() != request.getVehicleType()) {
                throw new BadRequestException("Selected driver does not match vehicle type " + request.getVehicleType());
            }
            if (preferredDriver.getAvailability() != ProviderAvailability.ONLINE) {
                throw new BadRequestException("Selected driver is currently OFFLINE.");
            }
        }

        String passengerName = (request.getPassengerName() != null && !request.getPassengerName().isBlank())
                ? request.getPassengerName().trim()
                : customer.getName();

        TravelBooking booking = new TravelBooking();
        booking.setUserId(customer.getId());
        booking.setPassengerName(passengerName);
        booking.setDriverId(preferredDriver != null ? preferredDriver.getId() : null);
        booking.setVehicleType(request.getVehicleType());
        booking.setPickupLocation(pickup.displayName);
        booking.setDestinationLocation(destination.displayName);
        booking.setPickupLatitude(pickup.latitude);
        booking.setPickupLongitude(pickup.longitude);
        booking.setDestinationLatitude(destination.latitude);
        booking.setDestinationLongitude(destination.longitude);
        booking.setDistanceKm(metrics.distanceKm);
        booking.setEstimatedMinutes(metrics.estimatedMinutes);
        booking.setEstimatedFare(metrics.estimatedFare);
        booking.setDistance(metrics.distanceKm + " km");
        booking.setEstimatedTime(metrics.estimatedMinutes + " mins");
        booking.setFare(metrics.estimatedFare);
        booking.setStatus(TravelBookingStatus.REQUESTED);
        long maxTravelNum = travelBookingRepository.findAll().stream()
                .mapToLong(tb -> tb.getBookingNumber() != null ? tb.getBookingNumber() : 0L)
                .max()
                .orElse(0L);
        long travelCount = travelBookingRepository.count();
        long travelSeq = Math.max(maxTravelNum, travelCount) + 1;
        booking.setBookingNumber(travelSeq);
        booking.setBookingCode(BookingCodeFormatter.format("TR", travelSeq));

        TravelBooking saved = travelBookingRepository.save(booking);
        return toResponse(saved, preferredDriver, customer);
    }

    /**
     * Lists incoming REQUESTED rides strictly matching the driver's vehicleType when driver is ONLINE.
     */
    public List<TravelBookingResponse> getIncomingRequestsForDriver(Long driverId) {
        Driver driver = getDriverById(driverId);
        if (driver.getAvailability() != ProviderAvailability.ONLINE) {
            return List.of();
        }

        return travelBookingRepository
                .findByVehicleTypeAndStatusOrderByCreatedTimeDesc(driver.getVehicleType(), TravelBookingStatus.REQUESTED)
                .stream()
                .filter(b -> b.getDriverId() == null || b.getDriverId().equals(driverId))
                .map(b -> toResponse(b, driver))
                .collect(Collectors.toList());
    }

    /**
     * Lists rides assigned to this driver (DRIVER_ASSIGNED, DRIVER_ARRIVED, ONGOING, COMPLETED).
     */
    public List<TravelBookingResponse> getDriverRides(Long driverId) {
        Driver driver = getDriverById(driverId);
        return travelBookingRepository.findByDriverIdOrderByCreatedTimeDesc(driverId)
                .stream()
                .filter(b -> b.getStatus() != TravelBookingStatus.REQUESTED && b.getStatus() != TravelBookingStatus.REJECTED)
                .map(b -> toResponse(b, driver))
                .collect(Collectors.toList());
    }

    @Transactional
    public TravelBookingResponse acceptRide(Long bookingId, Long driverId) {
        TravelBooking booking = travelBookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Travel booking not found with ID: " + bookingId));
        Driver driver = getDriverById(driverId);

        if (booking.getStatus() != TravelBookingStatus.REQUESTED) {
            throw new BadRequestException("Ride is no longer available (current status: " + booking.getStatus() + ")");
        }
        if (driver.getVehicleType() != booking.getVehicleType()) {
            throw new BadRequestException("Vehicle mismatch: only " + booking.getVehicleType() + " drivers can accept this ride.");
        }
        if (driver.getAvailability() != ProviderAvailability.ONLINE) {
            throw new BadRequestException("Driver must be ONLINE to accept rides.");
        }

        booking.setDriverId(driver.getId());
        booking.setStatus(TravelBookingStatus.DRIVER_ASSIGNED);
        TravelBooking saved = travelBookingRepository.save(booking);
        return toResponse(saved, driver);
    }

    @Transactional
    public TravelBookingResponse rejectRide(Long bookingId, Long driverId) {
        TravelBooking booking = travelBookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Travel booking not found with ID: " + bookingId));
        Driver driver = getDriverById(driverId);

        if (booking.getStatus() != TravelBookingStatus.REQUESTED) {
            throw new BadRequestException("Only REQUESTED rides can be rejected.");
        }

        booking.setDriverId(driver.getId());
        booking.setStatus(TravelBookingStatus.REJECTED);
        TravelBooking saved = travelBookingRepository.save(booking);
        return toResponse(saved, driver);
    }

    public List<TravelBookingResponse> getUserTravelBookings(Long userId) {
        return travelBookingRepository.findByUserIdOrderByCreatedTimeDesc(userId)
                .stream()
                .map(b -> {
                    Driver driver = b.getDriverId() != null ? driverRepository.findById(b.getDriverId()).orElse(null) : null;
                    return toResponse(b, driver);
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public TravelBookingResponse updateStatus(Long bookingId, TravelBookingStatus status) {
        TravelBooking booking = travelBookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Travel booking not found with ID: " + bookingId));
        TravelBookingStatus current = booking.getStatus();
        if (current == TravelBookingStatus.COMPLETED || current == TravelBookingStatus.REJECTED || current == TravelBookingStatus.CANCELLED) {
            throw new BadRequestException("Cannot change status of a ride that is already " + current);
        }
        if (status == TravelBookingStatus.COMPLETED
                && current != TravelBookingStatus.ONGOING
                && current != TravelBookingStatus.ON_THE_WAY) {
            throw new BadRequestException("Ride must move from Accepted to Ongoing Ride before marking Completed.");
        }
        booking.setStatus(status);
        TravelBooking updated = travelBookingRepository.save(booking);
        Driver driver = updated.getDriverId() != null ? driverRepository.findById(updated.getDriverId()).orElse(null) : null;
        return toResponse(updated, driver);
    }

    @Transactional
    public TravelChatMessage sendRideChatMessage(ChatMessageRequest request) {
        TravelBooking booking = travelBookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Travel booking not found with ID: " + request.getBookingId()));

        Long receiverId = request.getReceiverId();
        if (receiverId == null) {
            if (request.getSenderId().equals(booking.getUserId())) {
                Driver driver = booking.getDriverId() != null ? driverRepository.findById(booking.getDriverId()).orElse(null) : null;
                receiverId = (driver != null && driver.getUserId() != null) ? driver.getUserId() : (booking.getDriverId() != null ? booking.getDriverId() : 0L);
            } else {
                receiverId = booking.getUserId();
            }
        }

        TravelChatMessage msg = new TravelChatMessage();
        msg.setBookingId(booking.getId());
        msg.setSenderId(request.getSenderId());
        msg.setReceiverId(receiverId);
        msg.setMessage(request.getMessage().trim());
        msg.setStatus("SENT");
        return travelChatRepository.save(msg);
    }

    public List<TravelChatMessage> getRideChatMessages(Long bookingId) {
        if (!travelBookingRepository.existsById(bookingId)) {
            throw new ResourceNotFoundException("Travel booking not found with ID: " + bookingId);
        }
        return travelChatRepository.findByBookingIdOrderByTimestampAsc(bookingId);
    }

    private GeoPoint resolveLocationCoordinates(String locationText, Double providedLat, Double providedLng) {
        String cleanName = locationText != null ? locationText.trim() : "";

        if (providedLat != null && providedLng != null) {
            return new GeoPoint(cleanName, cleanName, providedLat, providedLng);
        }

        // Always perform fresh live geocoding using complete place queries and candidate validation first
        List<String> candidateQueries = buildCompletePlaceQueries(cleanName);
        for (String query : candidateQueries) {
            Optional<GeoPoint> geocoded = geocodeViaNominatim(query, cleanName);
            if (geocoded.isPresent()) {
                return geocoded.get();
            }
        }

        Optional<WarangalPlace> localPlace = geoService.resolveWarangalLocation(cleanName);
        if (localPlace.isPresent()) {
            WarangalPlace p = localPlace.get();
            return new GeoPoint(p.getArea(), p.getFullAddress(), p.getLatitude(), p.getLongitude());
        }

        return resolveCommonIndianFallback(cleanName);
    }

    private List<String> buildCompletePlaceQueries(String rawInput) {
        String lower = rawInput.toLowerCase().trim();
        if (lower.contains("kazipet") && (lower.contains("railway") || lower.contains("station") || lower.contains("junction"))) {
            return List.of(
                    "Kazipet Railway Station, Warangal, Telangana, India",
                    "Kazipet Junction Railway Station, Hanamkonda, Telangana, India"
            );
        }
        if (lower.contains("warangal") && (lower.contains("railway") || lower.contains("station") || lower.contains("junction"))) {
            return List.of(
                    "Warangal Railway Station, Warangal, Telangana, India",
                    "Warangal Junction, Warangal, Telangana, India"
            );
        }
        if (lower.contains("kakatiya medical") || lower.equals("kmc") || lower.contains("kmc ")) {
            return List.of(
                    "Kakatiya Medical College, Hanamkonda, Telangana, India",
                    "Kakatiya Medical College, Warangal, Telangana, India"
            );
        }
        if (lower.contains("vaagdevi")) {
            return List.of(
                    "Vaagdevi College of Engineering, Warangal, Telangana, India",
                    "Vaagdevi College of Engineering, Bollikunta, Warangal, Telangana, India"
            );
        }
        if (lower.contains("kakatiya university")) {
            return List.of("Kakatiya University, Hanamkonda, Telangana, India");
        }
        if ((lower.contains("hanamkonda") || lower.contains("hanumakonda"))
                && !lower.contains("station") && !lower.contains("college")) {
            return List.of(
                    "Hanamkonda, Warangal, Telangana, India",
                    "Hanamkonda, Telangana, India"
            );
        }
        if (lower.equals("kazipet")) {
            return List.of("Kazipet, Hanamkonda, Telangana, India", "Kazipet, Warangal, Telangana, India");
        }
        if (lower.equals("bollikunta")) {
            return List.of("Bollikunta, Warangal, Telangana, India");
        }
        if (lower.contains("mulugu")) {
            return List.of("Mulugu Road, Hanamkonda, Telangana, India");
        }
        if (lower.contains("enumamula")) {
            return List.of("Enumamula, Warangal, Telangana, India");
        }
        if (lower.contains("dharmasagar")) {
            return List.of("Dharmasagar, Warangal, Telangana, India");
        }
        if (lower.contains("fort warangal") || lower.contains("warangal fort")) {
            return List.of("Fort Warangal, Warangal, Telangana, India", "Warangal Fort, Warangal, Telangana, India");
        }
        if (lower.equals("warangal")) {
            return List.of("Warangal, Telangana, India");
        }
        if (isExplicitExternalCity(lower)) {
            return List.of(rawInput);
        }
        if (lower.contains("telangana")) {
            return lower.contains("india") ? List.of(rawInput) : List.of(rawInput + ", India");
        }
        return List.of(rawInput + ", Warangal, Telangana, India", rawInput + ", Hanamkonda, Telangana, India");
    }

    private boolean isExplicitExternalCity(String lower) {
        return lower.contains("hyderabad") || lower.contains("secunderabad") || lower.contains("shamshabad")
                || lower.contains("mumbai") || lower.contains("pune") || lower.contains("bengaluru")
                || lower.contains("bangalore") || lower.contains("delhi") || lower.contains("chennai")
                || lower.contains("kolkata") || lower.contains("karimnagar") || lower.contains("khammam")
                || lower.contains("vijayawada");
    }

    private Optional<GeoPoint> geocodeViaNominatim(String query, String requestedPlace) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://nominatim.openstreetmap.org/search?format=json&limit=8&addressdetails=1&countrycodes=in&q=" + encoded))
                    .header("User-Agent", "CareBridge-Travel-App/1.0")
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(resp.body());
                if (root.isArray() && !root.isEmpty()) {
                    for (JsonNode item : root) {
                        if (isValidGeocodedMatch(requestedPlace, item)) {
                            double lat = Double.parseDouble(item.get("lat").asText());
                            double lon = Double.parseDouble(item.get("lon").asText());
                            String resolvedDisplay = item.has("display_name") ? item.get("display_name").asText() : requestedPlace;
                            return Optional.of(new GeoPoint(requestedPlace, resolvedDisplay, lat, lon));
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return Optional.empty();
    }

    private boolean isValidGeocodedMatch(String requestedQuery, JsonNode candidate) {
        if (candidate == null || !candidate.has("lat") || !candidate.has("lon")) {
            return false;
        }
        String req = requestedQuery != null ? requestedQuery.toLowerCase().trim() : "";
        String disp = candidate.has("display_name") ? candidate.get("display_name").asText().toLowerCase() : "";
        String name = candidate.has("name") ? candidate.get("name").asText().toLowerCase() : "";
        String cls = candidate.has("class") ? candidate.get("class").asText().toLowerCase() : "";
        String type = candidate.has("type") ? candidate.get("type").asText().toLowerCase() : "";
        String combined = (name + " " + disp).trim();

        if (req.contains("kazipet") && (req.contains("railway") || req.contains("station") || req.contains("junction"))) {
            if (combined.contains("kazipet town") || combined.contains("warangal railway station")) return false;
            boolean isStation = combined.contains("railway") || combined.contains("station") || combined.contains("junction")
                    || "railway".equals(cls) || "station".equals(type) || "halt".equals(type);
            return combined.contains("kazipet") && isStation;
        }

        if (req.contains("warangal") && (req.contains("railway") || req.contains("station") || req.contains("junction"))) {
            if (combined.contains("kazipet")) return false;
            boolean isStation = combined.contains("railway") || combined.contains("station") || combined.contains("junction")
                    || "railway".equals(cls) || "station".equals(type) || "halt".equals(type);
            return combined.contains("warangal") && isStation;
        }

        if (req.contains("kakatiya medical") || req.equals("kmc") || req.contains("kmc ")) {
            if (combined.contains("kakatiya university")) return false;
            return combined.contains("kakatiya") && combined.contains("medical");
        }

        if (req.contains("vaagdevi")) {
            return combined.contains("vaagdevi");
        }

        if (req.contains("kakatiya university")) {
            if (combined.contains("kakatiya medical")) return false;
            return combined.contains("kakatiya") && combined.contains("university");
        }

        if ((req.contains("hanamkonda") || req.contains("hanumakonda"))
                && !req.contains("station") && !req.contains("railway") && !req.contains("college") && !req.contains("university")) {
            if (combined.contains("railway station") || combined.contains("warangal fort")) return false;
            return combined.contains("hanamkonda") || combined.contains("hanumakonda");
        }

        List<String> stopWords = List.of("warangal", "telangana", "india", "area", "near", "road", "the", "of", "in", "at");
        for (String token : req.replaceAll("[,.-]", " ").split("\\s+")) {
            if (token.length() > 2 && !stopWords.contains(token) && !combined.contains(token)) {
                return false;
            }
        }
        return !combined.isBlank();
    }

    private GeoPoint resolveCommonIndianFallback(String query) {
        String lower = query.toLowerCase();
        if (lower.contains("hyderabad airport") || lower.contains("rajiv gandhi") || lower.contains("shamshabad")) {
            return new GeoPoint(query, query, 17.2403, 78.4294);
        }
        if (lower.contains("hyderabad") || lower.contains("secunderabad") || lower.contains("हैदराबाद") || lower.contains("హైదరాబాద్")) {
            return new GeoPoint(query, query, 17.3850, 78.4867);
        }
        if (lower.contains("mumbai")) return new GeoPoint(query, query, 19.0760, 72.8777);
        if (lower.contains("pune")) return new GeoPoint(query, query, 18.5204, 73.8567);
        if (lower.contains("bengaluru") || lower.contains("bangalore")) return new GeoPoint(query, query, 12.9716, 77.5946);
        if (lower.contains("delhi")) return new GeoPoint(query, query, 28.6139, 77.2090);
        if (lower.contains("chennai")) return new GeoPoint(query, query, 13.0827, 80.2707);
        if (lower.contains("karimnagar")) return new GeoPoint(query, query, 18.4386, 79.1288);
        if (lower.contains("khammam")) return new GeoPoint(query, query, 17.2473, 80.1514);
        if (lower.contains("vijayawada")) return new GeoPoint(query, query, 16.5062, 80.6480);
        return new GeoPoint(query, query, WarangalGeoService.DEFAULT_WARANGAL_LAT, WarangalGeoService.DEFAULT_WARANGAL_LNG);
    }

    private RouteEstimate calculateRouteMetrics(
            GeoPoint pickup,
            GeoPoint destination,
            TravelVehicleType vehicleType,
            Double providedDistanceKm,
            Integer providedEstimatedMinutes
    ) {
        double roadKm;
        if (providedDistanceKm != null && providedDistanceKm > 0) {
            roadKm = Math.round(providedDistanceKm * 10.0) / 10.0;
        } else {
            double straightKm = haversineKm(pickup.latitude, pickup.longitude, destination.latitude, destination.longitude);
            roadKm = Math.max(1.0, Math.round((straightKm * 1.24) * 10.0) / 10.0);
        }

        int estimatedMinutes;
        if (providedEstimatedMinutes != null && providedEstimatedMinutes > 0) {
            estimatedMinutes = providedEstimatedMinutes;
        } else {
            double speedKmh = switch (vehicleType) {
                case BIKE_TAXI -> roadKm > 30 ? 45.0 : 28.0;
                case AUTO -> roadKm > 30 ? 38.0 : 24.0;
                case CAB -> roadKm > 30 ? 55.0 : 30.0;
            };
            estimatedMinutes = Math.max(5, (int) Math.ceil((roadKm / speedKmh) * 60.0));
        }

        double baseFare = switch (vehicleType) {
            case BIKE_TAXI -> 30.0;
            case AUTO -> 50.0;
            case CAB -> 100.0;
        };
        double perKm = switch (vehicleType) {
            case BIKE_TAXI -> 10.0;
            case AUTO -> 15.0;
            case CAB -> 20.0;
        };
        double estimatedFare = Math.round(baseFare + (roadKm * perKm));

        return new RouteEstimate(roadKm, estimatedMinutes, estimatedFare);
    }

    private double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    private TravelBookingResponse toResponse(TravelBooking b, Driver driver) {
        User customer = userRepository.findById(b.getUserId()).orElse(null);
        return toResponse(b, driver, customer);
    }

    private TravelBookingResponse toResponse(TravelBooking b, Driver driver, User customer) {
        TravelBookingResponse dto = new TravelBookingResponse();
        dto.setId(b.getId());
        dto.setUserId(b.getUserId());
        String resolvedCustomerName = customer != null ? customer.getName() : "Customer #" + b.getUserId();
        dto.setPassengerName(
                b.getPassengerName() != null && !b.getPassengerName().isBlank()
                        ? b.getPassengerName()
                        : resolvedCustomerName
        );
        dto.setCustomerName(resolvedCustomerName);
        dto.setCustomerPhone(customer != null ? customer.getPhone() : "-");
        dto.setDriverId(b.getDriverId());
        dto.setDriverUserId(driver != null ? driver.getUserId() : null);
        dto.setDriverName(driver != null ? driver.getName() : "Finding " + b.getVehicleType().name().replace("_", " ") + " Driver");
        dto.setDriverPhone(driver != null ? driver.getPhone() : "-");
        dto.setVehicleNumber(driver != null ? driver.getVehicleNumber() : "Pending");
        dto.setVehicleType(b.getVehicleType());
        dto.setPickupLocation(b.getPickupLocation());
        dto.setDestinationLocation(b.getDestinationLocation());
        dto.setPickupLatitude(b.getPickupLatitude());
        dto.setPickupLongitude(b.getPickupLongitude());
        dto.setDestinationLatitude(b.getDestinationLatitude());
        dto.setDestinationLongitude(b.getDestinationLongitude());
        dto.setDistanceKm(b.getDistanceKm());
        dto.setEstimatedMinutes(b.getEstimatedMinutes());
        dto.setEstimatedFare(b.getEstimatedFare());
        dto.setDistance(b.getDistance() != null ? b.getDistance() : (b.getDistanceKm() + " km"));
        dto.setEstimatedTime(b.getEstimatedTime() != null ? b.getEstimatedTime() : (b.getEstimatedMinutes() + " mins"));
        dto.setFare(b.getFare() != null ? b.getFare() : b.getEstimatedFare());
        dto.setStatus(b.getStatus());
        Long seqNum = b.getBookingNumber() != null ? b.getBookingNumber() : b.getId();
        dto.setBookingNumber(seqNum);
        dto.setBookingCode(
                b.getBookingCode() != null && !b.getBookingCode().isBlank()
                        ? b.getBookingCode()
                        : BookingCodeFormatter.format("TR", seqNum)
        );
        dto.setStatusMessage(buildStatusMessage(b, driver));
        dto.setCreatedTime(b.getCreatedTime());
        return dto;
    }

    private String buildStatusMessage(TravelBooking b, Driver driver) {
        String vehicle = b.getVehicleType().name().toLowerCase().replace("_", " ");
        String driverName = driver != null ? driver.getName() : "A nearby driver";
        return switch (b.getStatus()) {
            case REQUESTED -> "Ride requested. Waiting for a nearby " + vehicle + " driver to accept.";
            case DRIVER_ASSIGNED -> "Your " + vehicle + " driver " + driverName + " accepted your ride";
            case DRIVER_ARRIVED -> "Your " + vehicle + " driver " + driverName + " has arrived at the pickup location.";
            case ONGOING, ON_THE_WAY -> "Your ride with " + driverName + " is currently ongoing.";
            case COMPLETED -> "Ride completed. Thank you for travelling with CareBridge!";
            case REJECTED -> "Driver declined this ride request.";
            case CANCELLED -> "Ride was cancelled.";
            default -> "Booking active.";
        };
    }

    private record GeoPoint(String shortName, String displayName, double latitude, double longitude) {}
    private record RouteEstimate(double distanceKm, int estimatedMinutes, double estimatedFare) {}
}
