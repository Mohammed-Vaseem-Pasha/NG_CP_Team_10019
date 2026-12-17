package com.carebridge.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Intelligent 5-step Warangal Location Correction & Fuzzy Matching Service:
 * 1. Speech-to-text input -> 2. Normalize -> 3. Spelling/ASR fix ->
 * 4. Phonetic & Levenshtein fuzzy match against Warangal Location Dictionary ->
 * 5. Canonical Warangal place name + full search query for accurate geocoding.
 */
@Service
public class FuzzyLocationCorrectionService {

    public record DictionaryEntry(String canonicalName, String fullQuery, List<String> aliases) {}

    public record LocationCorrectionResult(
            String originalText,
            String correctedLocation,
            String searchQuery,
            boolean wasCorrected,
            double similarity
    ) {}

    private static final List<DictionaryEntry> WARANGAL_DICTIONARY = List.of(
            new DictionaryEntry("Bollikunta", "Bollikunta, Warangal, Telangana, India",
                    List.of("bollikunta", "bollywood", "boliwood", "bolly wood", "bollikunda", "bollikonta", "bolikunta", "bollykunta", "बोलिकुंटा", "బొల్లికుంట")),
            new DictionaryEntry("Vaagdevi College of Engineering", "Vaagdevi College of Engineering, Warangal, Telangana, India",
                    List.of("vaagdevi college of engineering", "vaagdevi college of engineering area", "vaagdevi college", "vaagdevi", "vag devi", "vag devi college", "vagdevi", "wagdevi", "vagdev college")),
            new DictionaryEntry("Kakatiya Medical College", "Kakatiya Medical College, Hanamkonda, Telangana, India",
                    List.of("kakatiya medical college", "kakatiya medical college area", "kakatiya medical", "kmc", "k m c", "kmc warangal", "kmc hanamkonda")),
            new DictionaryEntry("Kazipet Railway Station", "Kazipet Junction Railway Station, Hanamkonda, Telangana, India",
                    List.of("kazipet railway station", "kazipet junction railway station", "kazipet station", "kazipet junction", "kazipet jn", "kazi pet station", "qazipet station", "काज़ीपेट रेलवे स्टेशन", "కాజీపేట రైల్వే స్టేషన్")),
            new DictionaryEntry("Warangal Railway Station", "Warangal Railway Station, Warangal, Telangana, India",
                    List.of("warangal railway station", "warangal station", "warangal junction", "warangal jn", "varangal station", "वारंगल रेलवे स्टेशन", "वरंगल रेलवे स्टेशन", "వరంగల్ రైల్వే స్టేషన్")),
            new DictionaryEntry("Kakatiya University", "Kakatiya University, Hanamkonda, Telangana, India",
                    List.of("kakatiya university", "kakatiya university area", "ku warangal", "kakatiya univ", "काकतीय यूनिवर्सिटी", "కాకతీయ యూనివర్సిటీ")),
            new DictionaryEntry("Hanamkonda", "Hanamkonda, Telangana, India",
                    List.of("hanamkonda", "hanumakonda", "hanuman konda", "hanumanth konda", "hanamakonda", "hanumankonda", "हनुमकोंडा", "हनमकोंडा", "హన్మకొండ", "హనుమకొండ")),
            new DictionaryEntry("Kazipet", "Kazipet, Hanamkonda, Telangana, India",
                    List.of("kazipet", "kazi pet", "qazipet", "cazipet", "काज़ीपेट", "काजीपेट", "కాజీపేట", "కాజిపేట్")),
            new DictionaryEntry("Subedari", "Subedari, Hanamkonda, Telangana, India",
                    List.of("subedari", "subhedari", "subedhari", "subba dari", "सुबेदारी", "సుబేదారి")),
            new DictionaryEntry("Nakkalagutta", "Nakkalagutta, Hanamkonda, Telangana, India",
                    List.of("nakkalagutta", "nakkala gutta", "nakalgutta", "नक्कलगुट्टा", "నక్కలగుట్ట")),
            new DictionaryEntry("Balasamudram", "Balasamudram, Hanamkonda, Telangana, India",
                    List.of("balasamudram", "bala samudram", "balasamudra", "बालसमुद्रम", "బాలసముద్రం")),
            new DictionaryEntry("Kothawada", "Kothawada, Warangal, Telangana, India",
                    List.of("kothawada", "kotha wada", "kottawada", "कोठावाड़ा", "కొత్తవాడ")),
            new DictionaryEntry("Lashkar Bazaar", "Lashkar Bazaar, Hanamkonda, Telangana, India",
                    List.of("lashkar bazaar", "lashkar bazar", "laskar bazar", "laskar bazaar", "लश्कर बाजार", "లష్కర్ బజార్")),
            new DictionaryEntry("Mulugu Road", "Mulugu Road, Hanamkonda, Telangana, India",
                    List.of("mulugu road", "mulug road", "mulugu rd", "mulugu")),
            new DictionaryEntry("Hunter Road", "Hunter Road, Hanamkonda, Telangana, India",
                    List.of("hunter road", "hunter rd", "हंटर रोड", "హంటర్ రోడ్")),
            new DictionaryEntry("Madikonda", "Madikonda, Warangal, Telangana, India",
                    List.of("madikonda", "madi konda", "madhikonda", "మడికొండ")),
            new DictionaryEntry("Enumamula", "Enumamula, Warangal, Telangana, India",
                    List.of("enumamula", "inumamula", "enamamula", "enumula")),
            new DictionaryEntry("Dharmasagar", "Dharmasagar, Warangal, Telangana, India",
                    List.of("dharmasagar", "dharma sagar", "dharmasagaram")),
            new DictionaryEntry("Fort Warangal", "Fort Warangal, Warangal, Telangana, India",
                    List.of("fort warangal", "warangal fort", "వరంగల్ కోట")),
            new DictionaryEntry("NIT Warangal", "NIT Warangal, Kazipet, Hanamkonda, Telangana, India",
                    List.of("nit warangal", "nit", "एनआईटी वारंगल", "ఎన్ఐటి వరంగల్")),
            new DictionaryEntry("MGM Hospital", "MGM Hospital, Warangal, Telangana, India",
                    List.of("mgm hospital", "mgm", "ఎంజీఎం ఆసుపత్రి")),
            new DictionaryEntry("Warangal", "Warangal, Telangana, India",
                    List.of("warangal", "varangal", "वारंगल", "वरंगल", "వరంగల్"))
    );

    private static final List<String> EXTERNAL_CITY_MARKERS = List.of(
            "hyderabad", "secunderabad", "shamshabad", "mumbai", "pune",
            "bengaluru", "bangalore", "delhi", "chennai", "kolkata",
            "karimnagar", "khammam", "vijayawada", "visakhapatnam",
            "हैदराबाद", "హైదరాబాద్"
    );

    public List<String> getWarangalDictionaryNames() {
        return WARANGAL_DICTIONARY.stream()
                .map(DictionaryEntry::canonicalName)
                .toList();
    }

    public LocationCorrectionResult correctLocation(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return new LocationCorrectionResult("", "", "", false, 0.0);
        }

        String normalized = normalizeText(rawInput);

        // Preserve explicit external cities for Travel routes outside Warangal
        for (String ext : EXTERNAL_CITY_MARKERS) {
            if (normalized.contains(ext)) {
                String clean = rawInput.trim();
                return new LocationCorrectionResult(clean, clean, clean, false, 1.0);
            }
        }

        // Step 3: Exact & phonetic alias / common ASR misrecognition match
        for (DictionaryEntry entry : WARANGAL_DICTIONARY) {
            if (normalized.equals(entry.canonicalName().toLowerCase())) {
                return new LocationCorrectionResult(rawInput.trim(), entry.canonicalName(), entry.fullQuery(), false, 1.0);
            }
            for (String alias : entry.aliases()) {
                if (normalized.equals(alias)) {
                    boolean corrected = !rawInput.trim().equalsIgnoreCase(entry.canonicalName());
                    return new LocationCorrectionResult(rawInput.trim(), entry.canonicalName(), entry.fullQuery(), corrected, 0.98);
                }
            }
        }

        // Check substring match for longer phrases (e.g., "Vag Devi College" or "Bollikunta village")
        DictionaryEntry bestSubstringEntry = null;
        int bestAliasLen = 0;
        for (DictionaryEntry entry : WARANGAL_DICTIONARY) {
            for (String alias : entry.aliases()) {
                if (alias.length() >= 4 && normalized.contains(alias) && alias.length() > bestAliasLen) {
                    bestSubstringEntry = entry;
                    bestAliasLen = alias.length();
                }
            }
        }
        if (bestSubstringEntry != null) {
            boolean corrected = !rawInput.trim().equalsIgnoreCase(bestSubstringEntry.canonicalName());
            return new LocationCorrectionResult(rawInput.trim(), bestSubstringEntry.canonicalName(), bestSubstringEntry.fullQuery(), corrected, 0.94);
        }

        // Step 4: Fuzzy string similarity check (Levenshtein + phonetic skeleton) against entire Warangal dictionary
        DictionaryEntry bestFuzzyEntry = null;
        double bestScore = 0.0;

        for (DictionaryEntry entry : WARANGAL_DICTIONARY) {
            double score = computeBestSimilarity(normalized, entry);
            if (score > bestScore) {
                bestScore = score;
                bestFuzzyEntry = entry;
            }
        }

        if (bestFuzzyEntry != null && bestScore >= 0.50) {
            boolean corrected = !rawInput.trim().equalsIgnoreCase(bestFuzzyEntry.canonicalName());
            return new LocationCorrectionResult(
                    rawInput.trim(),
                    bestFuzzyEntry.canonicalName(),
                    bestFuzzyEntry.fullQuery(),
                    corrected,
                    Math.round(bestScore * 100.0) / 100.0
            );
        }

        String trimmed = rawInput.trim();
        return new LocationCorrectionResult(trimmed, trimmed, trimmed + ", Warangal, Telangana, India", false, 0.0);
    }

    /**
     * Corrects recognized location phrases inside a full spoken sentence while keeping intent keywords intact.
     */
    public String correctFullTranscript(String rawTranscript) {
        if (rawTranscript == null || rawTranscript.isBlank()) {
            return "";
        }
        Map<String, String> replacements = new LinkedHashMap<>();
        replacements.put("(?i)\\bbollywood\\b", "Bollikunta");
        replacements.put("(?i)\\bboliwood\\b", "Bollikunta");
        replacements.put("(?i)\\bbollikunda\\b", "Bollikunta");
        replacements.put("(?i)\\bvag\\s*devi\\s*(?:college(?:\\s*of\\s*engineering)?)?\\b", "Vaagdevi College of Engineering");
        replacements.put("(?i)\\bwag\\s*devi\\s*(?:college(?:\\s*of\\s*engineering)?)?\\b", "Vaagdevi College of Engineering");
        replacements.put("(?i)\\bhanuman\\s*konda\\b", "Hanamkonda");
        replacements.put("(?i)\\bhanumanth\\s*konda\\b", "Hanamkonda");
        replacements.put("(?i)\\bhanumakonda\\b", "Hanamkonda");
        replacements.put("(?i)\\bhanamakonda\\b", "Hanamkonda");
        replacements.put("(?i)\\bk\\s*m\\s*c\\b", "Kakatiya Medical College");
        replacements.put("(?i)\\bkmc\\b", "Kakatiya Medical College");
        replacements.put("(?i)\\bkazipet\\s+station\\b", "Kazipet Railway Station");
        replacements.put("(?i)\\bwarangal\\s+station\\b", "Warangal Railway Station");
        replacements.put("(?i)\\bsubhedari\\b", "Subedari");
        replacements.put("(?i)\\binumamula\\b", "Enumamula");

        String out = rawTranscript.trim();
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            out = out.replaceAll(entry.getKey(), entry.getValue());
        }
        return out.replaceAll("\\s+", " ").trim();
    }

    private String normalizeText(String text) {
        return text.toLowerCase()
                .replaceAll("[,.;!?]+", " ")
                .replaceAll("\\b(warangal|telangana|india|area|near)\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private double computeBestSimilarity(String input, DictionaryEntry entry) {
        double maxSim = scoreStrings(input, entry.canonicalName().toLowerCase());
        for (String alias : entry.aliases()) {
            maxSim = Math.max(maxSim, scoreStrings(input, alias));
        }
        // Also compare first words for multi-word landmarks (e.g., "vag devi" vs "vaagdevi")
        String[] inputTokens = input.split("\\s+");
        String firstCanonicalToken = entry.canonicalName().toLowerCase().split("\\s+")[0];
        if (inputTokens.length > 0 && firstCanonicalToken.length() >= 4) {
            maxSim = Math.max(maxSim, scoreStrings(inputTokens[0], firstCanonicalToken) * 0.92);
        }
        return maxSim;
    }

    private double scoreStrings(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double rawSim = normalizedLevenshtein(a, b);
        double phoneticSim = normalizedLevenshtein(toPhoneticSkeleton(a), toPhoneticSkeleton(b));
        return Math.max(rawSim, phoneticSim);
    }

    private String toPhoneticSkeleton(String s) {
        return s.toLowerCase()
                .replaceAll("w", "v")
                .replaceAll("ph", "f")
                .replaceAll("[kq]", "k")
                .replaceAll("c(?=[aou])", "k")
                .replaceAll("z", "j")
                .replaceAll("aa+", "a")
                .replaceAll("ee+", "i")
                .replaceAll("oo+", "u")
                .replaceAll("([a-z])\\1+", "$1")
                .replaceAll("\\s+", "");
    }

    private double normalizedLevenshtein(String s1, String s2) {
        int maxLen = Math.max(s1.length(), s2.length());
        if (maxLen == 0) return 1.0;
        int dist = levenshteinDistance(s1, s2);
        return Math.max(0.0, 1.0 - ((double) dist / maxLen));
    }

    private int levenshteinDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[b.length()];
    }
}
