package com.carebridge.service;

import com.carebridge.model.enums.TravelVehicleType;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Geographic validation, landmark registry, and route calculation restricted strictly
 * to Warangal, Telangana, India.
 */
@Service
public class WarangalGeoService {

    public static final String CITY = "Warangal";
    public static final String STATE = "Telangana";
    public static final String COUNTRY = "India";

    public static final double DEFAULT_WARANGAL_LAT = 17.9689;
    public static final double DEFAULT_WARANGAL_LNG = 79.5941;

    private static final double MIN_LAT = 17.85;
    private static final double MAX_LAT = 18.12;
    private static final double MIN_LNG = 79.42;
    private static final double MAX_LNG = 79.72;
    private static final double EARTH_RADIUS_KM = 6371.0;

    private static final List<String> BLOCKED_EXTERNAL_CITIES = List.of(
            "hyderabad", "secunderabad", "gachibowli", "madhapur", "kukatpally", "hitech city",
            "banjara hills", "jubilee hills", "shamshabad", "karimnagar", "khammam", "nizamabad",
            "nalgonda", "mahabubnagar", "adilabad", "vijayawada", "visakhapatnam", "vizag",
            "tirupati", "bengaluru", "bangalore", "chennai", "mumbai", "pune", "delhi", "kolkata",
            "हैदराबाद", "सिकंदराबाद", "करीमनगर", "बेंगलुरु", "मुंबई", "दिल्ली",
            "హైదరాబాద్", "సికింద్రాబాద్", "కరీంనగర్", "ఖమ్మం", "విజయవాడ", "బెంగళూరు"
    );

    private static final List<WarangalPlace> WARANGAL_PLACES = List.of(
            new WarangalPlace("Kazipet Railway Station", "Kazipet Railway Station, Warangal, Telangana, India", 17.9740, 79.5110,
                    List.of("kazipet railway station", "kazipet junction railway station", "kazipet junction", "kazipet station", "काज़ीपेट रेलवे स्टेशन", "काजीपेट रेलवे स्टेशन", "కాజీపేట రైల్వే స్టేషన్")),
            new WarangalPlace("Warangal Railway Station", "Warangal Railway Station, Warangal, Telangana, India", 17.9714, 79.6012,
                    List.of("warangal railway station", "warangal station", "वारंगल रेलवे स्टेशन", "वरंगल रेलवे स्टेशन", "వరంగల్ రైల్వే స్టేషన్")),
            new WarangalPlace("Kakatiya Medical College", "Kakatiya Medical College, Hanamkonda, Warangal, Telangana, India", 17.9996, 79.5847,
                    List.of("kakatiya medical college area", "kakatiya medical college", "kmc warangal", "kmc hanamkonda", "kmc")),
            new WarangalPlace("Vaagdevi College of Engineering", "Vaagdevi College of Engineering, Warangal, Telangana, India", 17.8902, 79.5999,
                    List.of("vaagdevi college of engineering area", "vaagdevi college of engineering", "vaagdevi college", "vaagdevi", "bollikunta")),
            new WarangalPlace("Kakatiya University", "Kakatiya University, Hanamkonda, Warangal, Telangana, India", 18.0345, 79.5546,
                    List.of("kakatiya university area", "kakatiya university", "ku warangal", "काकतीय यूनिवर्सिटी", "కాకతీయ యూనివర్సిటీ")),
            new WarangalPlace("Hanamkonda", "Hanamkonda, Warangal, Telangana, India", 18.0072, 79.5584,
                    List.of("hanamkonda", "hanumakonda", "हनुमकोंडा", "हनमकोंडा", "హన్మకొండ", "హనుమకొండ")),
            new WarangalPlace("Kazipet", "Kazipet, Warangal, Telangana, India", 17.9784, 79.5150,
                    List.of("kazipet", "काज़ीपेट", "काजीपेट", "కాజీపేట", "కాజిపేట్")),
            new WarangalPlace("Subedari", "Subedari, Hanamkonda, Warangal, Telangana, India", 18.0010, 79.5535,
                    List.of("subedari", "सुबेदारी", "సుబేదారి")),
            new WarangalPlace("Nakkalagutta", "Nakkalagutta, Hanamkonda, Warangal, Telangana, India", 18.0045, 79.5598,
                    List.of("nakkalagutta", "नक्कलगुट्टा", "నక్కలగుట్ట")),
            new WarangalPlace("Balasamudram", "Balasamudram, Hanamkonda, Warangal, Telangana, India", 18.0022, 79.5661,
                    List.of("balasamudram", "बालसमुद्रम", "బాలసముద్రం")),
            new WarangalPlace("Kothawada", "Kothawada, Warangal, Telangana, India", 17.9652, 79.5892,
                    List.of("kothawada", "कोठावाड़ा", "కొత్తవాడ")),
            new WarangalPlace("Lashkar Bazaar", "Lashkar Bazaar, Hanamkonda, Warangal, Telangana, India", 18.0091, 79.5620,
                    List.of("lashkar bazaar", "lashkar bazar", "लश्कर बाजार", "లష్కర్ బజార్")),
            new WarangalPlace("Warangal Chowk", "Warangal Chowk, Warangal, Telangana, India", 17.9698, 79.5935,
                    List.of("warangal chowk", "chowk", "वारंगल चौक", "వరంగల్ చౌక్")),
            new WarangalPlace("NIT Warangal", "NIT Warangal, Kazipet, Warangal, Telangana, India", 17.9836, 79.5308,
                    List.of("nit warangal", "nit", "एनआईटी वारंगल", "ఎన్ఐటి వరంగల్")),
            new WarangalPlace("Thousand Pillar Temple", "Thousand Pillar Temple, Hanamkonda, Warangal, Telangana, India", 18.0038, 79.5747,
                    List.of("thousand pillar temple", "thousand pillar", "వెయ్యి స్తంభాల గుడి")),
            new WarangalPlace("Bhadrakali Temple", "Bhadrakali Temple, Warangal, Telangana, India", 17.9852, 79.5754,
                    List.of("bhadrakali temple", "bhadrakali", "భద్రకాళి గుడి")),
            new WarangalPlace("MGM Hospital", "MGM Hospital, Warangal, Telangana, India", 17.9779, 79.5938,
                    List.of("mgm hospital", "mgm", "ఎంజీఎం ఆసుపత్రి")),
            new WarangalPlace("Warangal Fort", "Warangal Fort, Warangal, Telangana, India", 17.9565, 79.6137,
                    List.of("warangal fort", "fort warangal", "వరంగల్ కోట")),
            new WarangalPlace("Bollikunta", "Bollikunta, Warangal, Telangana, India", 17.8942, 79.6025,
                    List.of("bollikunta", "bollywood", "బొల్లికుంట")),
            new WarangalPlace("Mulugu Road", "Mulugu Road, Hanamkonda, Warangal, Telangana, India", 18.0185, 79.5890,
                    List.of("mulugu road", "mulug road")),
            new WarangalPlace("Enumamula", "Enumamula, Warangal, Telangana, India", 17.9912, 79.6224,
                    List.of("enumamula", "inumamula")),
            new WarangalPlace("Dharmasagar", "Dharmasagar, Warangal, Telangana, India", 17.9958, 79.4391,
                    List.of("dharmasagar", "dharma sagar")),
            new WarangalPlace("Hunter Road", "Hunter Road, Hanamkonda, Warangal, Telangana, India", 17.9882, 79.5673,
                    List.of("hunter road", "హంటర్ రోడ్")),
            new WarangalPlace("Madikonda", "Madikonda, Warangal, Telangana, India", 17.9675, 79.4882,
                    List.of("madikonda", "మడికొండ")),
            new WarangalPlace("Waddepally", "Waddepally, Hanamkonda, Warangal, Telangana, India", 17.9978, 79.5462,
                    List.of("waddepally", "వడ్డేపల్లి")),
            new WarangalPlace("Naimnagar", "Naimnagar, Hanamkonda, Warangal, Telangana, India", 18.0124, 79.5638,
                    List.of("naimnagar", "నయీంనగర్")),
            new WarangalPlace("Warangal", "Warangal, Telangana, India", DEFAULT_WARANGAL_LAT, DEFAULT_WARANGAL_LNG,
                    List.of("warangal", "वारंगल", "वरंगल", "వరంగల్"))
    );

    public List<WarangalPlace> getAllWarangalPlaces() {
        return WARANGAL_PLACES;
    }

    /**
     * Validates that a given location string belongs strictly inside Warangal, Telangana, India.
     * Returns Optional.empty() for external cities or unrecognized outside locations.
     */
    public Optional<WarangalPlace> resolveWarangalLocation(String rawLocation) {
        if (rawLocation == null || rawLocation.isBlank()) {
            return Optional.empty();
        }
        String lower = rawLocation.trim().toLowerCase();

        // Explicitly reject external cities such as Hyderabad, Karimnagar, Bengaluru, etc.
        for (String external : BLOCKED_EXTERNAL_CITIES) {
            if (lower.contains(external)) {
                return Optional.empty();
            }
        }

        // Match longest specific landmark/area alias first
        WarangalPlace bestMatch = null;
        int bestLen = 0;
        for (WarangalPlace place : WARANGAL_PLACES) {
            for (String alias : place.aliases) {
                if (lower.contains(alias.toLowerCase()) && alias.length() > bestLen) {
                    bestLen = alias.length();
                    bestMatch = place;
                }
            }
        }
        return Optional.ofNullable(bestMatch);
    }

    public boolean isCoordinateInsideWarangal(Double lat, Double lng) {
        if (lat == null || lng == null) {
            return true;
        }
        return lat >= MIN_LAT && lat <= MAX_LAT && lng >= MIN_LNG && lng <= MAX_LNG;
    }

    public RouteMetrics calculateRoute(WarangalPlace pickup, WarangalPlace destination, TravelVehicleType vehicleType) {
        double straightKm = haversineKm(pickup.latitude, pickup.longitude, destination.latitude, destination.longitude);
        double roadKm = Math.max(1.2, Math.round((straightKm * 1.28) * 10.0) / 10.0);

        double speedKmh = switch (vehicleType) {
            case BIKE_TAXI -> 28.0;
            case AUTO -> 22.0;
            case CAB -> 26.0;
        };
        int estimatedMinutes = Math.max(5, (int) Math.ceil((roadKm / speedKmh) * 60.0));

        double baseFare = switch (vehicleType) {
            case BIKE_TAXI -> 20.0;
            case AUTO -> 30.0;
            case CAB -> 50.0;
        };
        double perKm = switch (vehicleType) {
            case BIKE_TAXI -> 8.0;
            case AUTO -> 14.0;
            case CAB -> 18.0;
        };
        double estimatedFare = Math.round(baseFare + (roadKm * perKm));

        return new RouteMetrics(roadKm, estimatedMinutes, estimatedFare);
    }

    public double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public static String getOutsideWarangalMessage(String language) {
        if ("Hindi".equals(language)) {
            return "वर्तमान में CareBridge यात्रा सेवा केवल वारंगल में उपलब्ध है।";
        }
        if ("Telugu".equals(language)) {
            return "ప్రస్తుతం CareBridge ప్రయాణ సేవలు వరంగల్‌లో మాత్రమే అందుబాటులో ఉన్నాయి.";
        }
        return "Currently CareBridge travel services are available only in Warangal.";
    }

    public static class WarangalPlace {
        private final String area;
        private final String fullAddress;
        private final double latitude;
        private final double longitude;
        private final List<String> aliases;

        public WarangalPlace(String area, String fullAddress, double latitude, double longitude, List<String> aliases) {
            this.area = area;
            this.fullAddress = fullAddress;
            this.latitude = latitude;
            this.longitude = longitude;
            this.aliases = aliases;
        }

        public String getArea() { return area; }
        public String getFullAddress() { return fullAddress; }
        public double getLatitude() { return latitude; }
        public double getLongitude() { return longitude; }
    }

    public static class RouteMetrics {
        private final double distanceKm;
        private final int estimatedMinutes;
        private final double estimatedFare;

        public RouteMetrics(double distanceKm, int estimatedMinutes, double estimatedFare) {
            this.distanceKm = distanceKm;
            this.estimatedMinutes = estimatedMinutes;
            this.estimatedFare = estimatedFare;
        }

        public double getDistanceKm() { return distanceKm; }
        public int getEstimatedMinutes() { return estimatedMinutes; }
        public double getEstimatedFare() { return estimatedFare; }
    }
}
