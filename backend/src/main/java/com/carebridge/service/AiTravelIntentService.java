package com.carebridge.service;

import com.carebridge.model.enums.TravelVehicleType;
import com.carebridge.service.FuzzyLocationCorrectionService.LocationCorrectionResult;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts multilingual travel booking intents (AUTO_BOOKING, BIKE_TAXI_BOOKING, CAB_BOOKING)
 * along with fuzzy-corrected Warangal source & destination locations across English, Hindi, and Telugu.
 */
@Service
public class AiTravelIntentService {

    private final FuzzyLocationCorrectionService locationCorrectionService;

    public AiTravelIntentService(FuzzyLocationCorrectionService locationCorrectionService) {
        this.locationCorrectionService = locationCorrectionService;
    }

    public Optional<TravelExtraction> tryExtractTravel(String rawText, String fallbackUserLocation) {
        if (rawText == null || rawText.isBlank()) {
            return Optional.empty();
        }
        String lower = rawText.toLowerCase();

        // Do not hijack vehicle repair/mechanic queries as travel bookings
        if (containsAny(lower, "mechanic", "breakdown", "repair", "puncture", "flat tyre", "battery",
                "खराब", "मैकेनिक", "पाడైంది", "మెకానిక్")) {
            return Optional.empty();
        }

        TravelVehicleType vehicleType = detectTravelVehicle(lower);
        boolean hasRouteCue = containsAny(lower,
                "from ", " to ", "take me to ", "go to ", "drop me ", "ride to ", "travel to ",
                "view route", "जाना है", "से ", "तक ", "నుంచి", "నుండి", "కి ", "కు "
        );

        if (vehicleType == null && !hasRouteCue) {
            return Optional.empty();
        }
        if (vehicleType == null) {
            vehicleType = TravelVehicleType.CAB;
        }

        String travelSubType;
        if (vehicleType == TravelVehicleType.AUTO) {
            travelSubType = "AUTO_BOOKING";
        } else if (vehicleType == TravelVehicleType.BIKE_TAXI) {
            travelSubType = "BIKE_TAXI_BOOKING";
        } else {
            travelSubType = "CAB_BOOKING";
        }

        PickupDestination endpoints = extractEndpoints(rawText, fallbackUserLocation);
        String finalPickup;
        boolean pickupCorrected = false;
        if (endpoints.sourceFromCurrentLocation) {
            finalPickup = endpoints.pickup != null ? endpoints.pickup.trim() : "";
        } else {
            LocationCorrectionResult pickupFix = locationCorrectionService.correctLocation(endpoints.pickup);
            finalPickup = !pickupFix.correctedLocation().isBlank() ? pickupFix.correctedLocation() : endpoints.pickup;
            pickupCorrected = pickupFix.wasCorrected();
        }

        LocationCorrectionResult destFix = locationCorrectionService.correctLocation(endpoints.destination);
        String finalDest = !destFix.correctedLocation().isBlank() ? destFix.correctedLocation() : endpoints.destination;

        return Optional.of(new TravelExtraction(
                "TRAVEL_BOOKING",
                travelSubType,
                vehicleType,
                finalPickup,
                finalDest,
                endpoints.pickup,
                endpoints.destination,
                pickupCorrected,
                destFix.wasCorrected(),
                endpoints.sourceFromCurrentLocation
        ));
    }

    private TravelVehicleType detectTravelVehicle(String lower) {
        if (containsAny(lower, "bike taxi", "bike ride", "बाइक टैक्सी", "బైక్ టాక్సీ")
                || Pattern.compile("(?i)(?<![a-z])bike(?![a-z])").matcher(lower).find()) {
            return TravelVehicleType.BIKE_TAXI;
        }
        if (containsAny(lower, "auto", "rickshaw", "ऑटो", "ఆటో")) {
            return TravelVehicleType.AUTO;
        }
        if (containsAny(lower, "cab", "taxi", "कैब", "टैक्सी", "క్యాబ్", "టాక్సీ")) {
            return TravelVehicleType.CAB;
        }
        if (containsAny(lower, "view route", "take me to", "want to go to", "go to")) {
            return TravelVehicleType.CAB;
        }
        return null;
    }

    private PickupDestination extractEndpoints(String rawText, String fallbackUserLocation) {
        // 1. English: "from <source> to <destination>" (detect "from my location to X" as GPS pickup)
        Matcher enMatcher = Pattern.compile("(?i)\\bfrom\\s+(.+?)\\s+\\bto\\b\\s+(.+?)(?:$|\\.|,|\\s+please|\\s+cab|\\s+auto|\\s+bike)").matcher(rawText);
        if (enMatcher.find()) {
            String p = enMatcher.group(1).trim();
            String d = cleanTrailingTravelWords(enMatcher.group(2).trim());
            if (isCurrentLocationPhrase(p)) {
                String gpsPickup = (fallbackUserLocation != null && !fallbackUserLocation.isBlank())
                        ? fallbackUserLocation.trim()
                        : "";
                return new PickupDestination(gpsPickup, d, true);
            }
            return new PickupDestination(p, d, false);
        }

        // 2. Hindi: "<source> से <destination> जाना" or "<source> से <destination>"
        Matcher hiMatcher = Pattern.compile("(.+?)\\s*से\\s+(.+?)(?:\\s+जाना|\\s+कैब|\\s+ऑटो|\\s+बाइक|$)").matcher(rawText);
        if (hiMatcher.find()) {
            String p = cleanLeadingTravelWords(hiMatcher.group(1).trim());
            String d = cleanTrailingTravelWords(hiMatcher.group(2).trim());
            if (isCurrentLocationPhrase(p)) {
                String gpsPickup = (fallbackUserLocation != null && !fallbackUserLocation.isBlank())
                        ? fallbackUserLocation.trim()
                        : "";
                return new PickupDestination(gpsPickup, d, true);
            }
            return new PickupDestination(p, d, false);
        }

        // 3. Telugu: "<source> నుంచి/నుండి <destination> కి/కు"
        Matcher teMatcher = Pattern.compile("(.+?)\\s*(?:నుంచి|నుండి)\\s+(.+?)(?:\\s+కి|\\s+కు|\\s+క్యాబ్|\\s+ఆటో|$)").matcher(rawText);
        if (teMatcher.find()) {
            String p = cleanLeadingTravelWords(teMatcher.group(1).trim());
            String d = cleanTrailingTravelWords(teMatcher.group(2).trim());
            if (isCurrentLocationPhrase(p)) {
                String gpsPickup = (fallbackUserLocation != null && !fallbackUserLocation.isBlank())
                        ? fallbackUserLocation.trim()
                        : "";
                return new PickupDestination(gpsPickup, d, true);
            }
            return new PickupDestination(p, d, false);
        }

        String gpsPickup = (fallbackUserLocation != null && !fallbackUserLocation.isBlank())
                ? fallbackUserLocation.trim()
                : "";

        // 4. Destination-only English: "Book a cab to X", "I want to go to X", "Take me to X", "Book a bike to X"
        Matcher destOnlyEn = Pattern.compile(
                "(?i)(?:book\\s+(?:a|an)?\\s*(?:cab|taxi|auto|rickshaw|bike(?:\\s+taxi)?)\\s+to|take\\s+me\\s+to|(?:i\\s+)?want\\s+to\\s+go\\s+to|go\\s+to|drop\\s+(?:me\\s+)?(?:to|at)|ride\\s+to|travel\\s+to|\\bto\\b)\\s+(.+?)(?:$|\\.|,|\\s+please|\\s+cab|\\s+auto|\\s+bike)"
        ).matcher(rawText);
        if (destOnlyEn.find()) {
            String dest = cleanTrailingTravelWords(destOnlyEn.group(1).trim());
            if (!dest.isBlank()) {
                return new PickupDestination(gpsPickup, dest, true);
            }
        }

        // 5. Destination-only Hindi: "<dest> जाना है" or "<dest> तक"
        Matcher destOnlyHi = Pattern.compile("(?:मुझे\\s+)?(.+?)\\s+(?:जाना है|तक(?:\\s+जाना|\\s+कैब|\\s+ऑटो|\\s+बाइक)?|के\\s+लिए\\s*(?:कैब|ऑटो|बाइक))").matcher(rawText);
        if (destOnlyHi.find()) {
            String dest = cleanLeadingTravelWords(cleanTrailingTravelWords(destOnlyHi.group(1).trim()));
            if (!dest.isBlank()) {
                return new PickupDestination(gpsPickup, dest, true);
            }
        }

        // 6. Destination-only Telugu: "<dest> కి క్యాబ్ కావాలి"
        Matcher destOnlyTe = Pattern.compile("(?:నాకు\\s+)?(.+?)\\s*(?:కి|కు)\\s*(?:క్యాబ్|ఆటో|బైక్|వెళ్ళాలి|వెళ్లాలి)").matcher(rawText);
        if (destOnlyTe.find()) {
            String dest = cleanLeadingTravelWords(cleanTrailingTravelWords(destOnlyTe.group(1).trim()));
            if (!dest.isBlank()) {
                return new PickupDestination(gpsPickup, dest, true);
            }
        }

        // 7. No destination parsed
        return new PickupDestination(gpsPickup, "", false);
    }

    private boolean isCurrentLocationPhrase(String phrase) {
        if (phrase == null) return false;
        String lower = phrase.trim().toLowerCase();
        return lower.equals("my location")
                || lower.equals("current location")
                || lower.equals("my current location")
                || lower.equals("current gps location")
                || lower.equals("here")
                || lower.contains("मेरी लोकेशन")
                || lower.contains("मेरा लोकेशन")
                || lower.contains("నా లొకేషన్")
                || lower.contains("ప్రస్తుత లొకేషన్");
    }

    private String cleanLeadingTravelWords(String s) {
        return s.replaceAll("^(मुझे|నాకు|i need|book|a|an|cab|auto|bike taxi)\\s+", "").trim();
    }

    private String cleanTrailingTravelWords(String s) {
        return s.replaceAll("\\s*(जाना है|कैब बुक करो|ऑटो बुक करो|కి క్యాబ్ కావాలి|కావాలి|please|book)$", "").trim();
    }

    private boolean containsAny(String text, String... tokens) {
        for (String t : tokens) {
            if (text.contains(t)) return true;
        }
        return false;
    }

    private record PickupDestination(String pickup, String destination, boolean sourceFromCurrentLocation) {}

    public static class TravelExtraction {
        private final String intent;
        private final String travelSubType;
        private final TravelVehicleType vehicleType;
        private final String pickupLocation;
        private final String destinationLocation;
        private final String rawPickupLocation;
        private final String rawDestinationLocation;
        private final boolean pickupCorrected;
        private final boolean destinationCorrected;
        private final boolean sourceFromCurrentLocation;

        public TravelExtraction(
                String intent,
                String travelSubType,
                TravelVehicleType vehicleType,
                String pickupLocation,
                String destinationLocation
        ) {
            this(intent, travelSubType, vehicleType, pickupLocation, destinationLocation, pickupLocation, destinationLocation, false, false, false);
        }

        public TravelExtraction(
                String intent,
                String travelSubType,
                TravelVehicleType vehicleType,
                String pickupLocation,
                String destinationLocation,
                String rawPickupLocation,
                String rawDestinationLocation,
                boolean pickupCorrected,
                boolean destinationCorrected,
                boolean sourceFromCurrentLocation
        ) {
            this.intent = intent;
            this.travelSubType = travelSubType;
            this.vehicleType = vehicleType;
            this.pickupLocation = pickupLocation;
            this.destinationLocation = destinationLocation;
            this.rawPickupLocation = rawPickupLocation;
            this.rawDestinationLocation = rawDestinationLocation;
            this.pickupCorrected = pickupCorrected;
            this.destinationCorrected = destinationCorrected;
            this.sourceFromCurrentLocation = sourceFromCurrentLocation;
        }

        public String getIntent() { return intent; }
        public String getTravelSubType() { return travelSubType; }
        public TravelVehicleType getVehicleType() { return vehicleType; }
        public String getPickupLocation() { return pickupLocation; }
        public String getDestinationLocation() { return destinationLocation; }
        public String getRawPickupLocation() { return rawPickupLocation; }
        public String getRawDestinationLocation() { return rawDestinationLocation; }
        public boolean isPickupCorrected() { return pickupCorrected; }
        public boolean isDestinationCorrected() { return destinationCorrected; }
        public boolean isSourceFromCurrentLocation() { return sourceFromCurrentLocation; }
    }
}
