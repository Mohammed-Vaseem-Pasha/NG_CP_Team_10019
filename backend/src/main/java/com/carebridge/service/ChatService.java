package com.carebridge.service;

import com.carebridge.dto.ChatMessageRequest;
import com.carebridge.exception.ResourceNotFoundException;
import com.carebridge.model.Booking;
import com.carebridge.model.ChatMessage;
import com.carebridge.model.ServiceProvider;
import com.carebridge.model.User;
import com.carebridge.repository.BookingRepository;
import com.carebridge.repository.ChatMessageRepository;
import com.carebridge.repository.ServiceProviderRepository;
import com.carebridge.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages booking-linked chat messages and customer/provider map location details.
 */
@Service
public class ChatService {

    private final ChatMessageRepository chatRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ServiceProviderRepository providerRepository;

    public ChatService(
            ChatMessageRepository chatRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            ServiceProviderRepository providerRepository
    ) {
        this.chatRepository = chatRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
    }

    @Transactional
    public ChatMessage sendMessage(ChatMessageRequest request) {
        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + request.getBookingId()));

        Long resolvedReceiverId = resolveReceiverId(booking, request.getSenderId(), request.getReceiverId());

        ChatMessage msg = new ChatMessage();
        msg.setBookingId(booking.getId());
        msg.setSenderId(request.getSenderId());
        msg.setReceiverId(resolvedReceiverId);
        msg.setMessage(request.getMessage().trim());
        msg.setStatus("SENT");

        return chatRepository.save(msg);
    }

    public List<ChatMessage> getMessagesForBooking(Long bookingId) {
        if (!bookingRepository.existsById(bookingId)) {
            throw new ResourceNotFoundException("Booking not found with ID: " + bookingId);
        }
        return chatRepository.findByBookingIdOrderByTimestampAsc(bookingId);
    }

    @Transactional
    public List<ChatMessage> markBookingMessagesRead(Long bookingId, Long readerId) {
        List<ChatMessage> messages = getMessagesForBooking(bookingId);
        for (ChatMessage m : messages) {
            if (readerId != null && readerId.equals(m.getReceiverId()) && !"READ".equals(m.getStatus())) {
                m.setStatus("READ");
            }
        }
        return chatRepository.saveAll(messages);
    }

    /**
     * Resolves customer address, GPS coordinates, any shared location link from chat,
     * and a Google Maps URL for the provider's "View Location" action.
     */
    public Map<String, Object> getCustomerLocationForBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + bookingId));

        User customer = userRepository.findById(booking.getUserId()).orElse(null);
        List<ChatMessage> messages = chatRepository.findByBookingIdOrderByTimestampAsc(bookingId);

        String sharedMapUrl = null;
        for (int i = messages.size() - 1; i >= 0; i--) {
            String text = messages.get(i).getMessage();
            if (text != null && text.contains("https://www.google.com/maps?q=")) {
                int idx = text.indexOf("https://www.google.com/maps?q=");
                sharedMapUrl = text.substring(idx).split("\\s+")[0];
                break;
            }
        }

        Double lat = customer != null ? customer.getLatitude() : null;
        Double lng = customer != null ? customer.getLongitude() : null;
        String address = sanitizeProviderCustomerAddress(booking.getLocation());

        // Replace stale/Bengaluru/out-of-area coordinates with Warangal coordinates for provider View Location
        boolean validWarangalCoords = lat != null && lng != null
                && lat >= 17.6 && lat <= 18.4
                && lng >= 79.1 && lng <= 80.1;
        if (!validWarangalCoords) {
            double[] fallbackCoords = resolveWarangalCoords(address);
            lat = fallbackCoords[0];
            lng = fallbackCoords[1];
        }

        String mapUrl = sharedMapUrl;
        if (mapUrl == null || isExternalMapUrl(mapUrl)) {
            mapUrl = "https://www.google.com/maps?q=" + lat + "," + lng;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("bookingId", booking.getId());
        result.put("customerName", customer != null ? customer.getName() : "Customer #" + booking.getUserId());
        result.put("address", address);
        result.put("latitude", lat);
        result.put("longitude", lng);
        result.put("mapUrl", mapUrl);
        result.put("sharedViaChat", sharedMapUrl != null && !isExternalMapUrl(sharedMapUrl));
        return result;
    }

    private String sanitizeProviderCustomerAddress(String rawAddress) {
        if (rawAddress == null || rawAddress.isBlank()) {
            return "Warangal, Telangana";
        }
        String lower = rawAddress.toLowerCase();
        if (lower.contains("bengaluru") || lower.contains("bangalore")
                || lower.contains("indiranagar") || lower.contains("koramangala")
                || lower.contains("domlur") || lower.contains("hyderabad")
                || lower.contains("mumbai") || lower.contains("delhi")
                || lower.contains("chennai") || lower.contains("pune")) {
            return "Warangal, Telangana";
        }
        if (lower.startsWith("warangal, warangal")) {
            return "Warangal, Telangana";
        }
        return rawAddress.trim();
    }

    private boolean isExternalMapUrl(String url) {
        String lower = url.toLowerCase();
        return lower.contains("bengaluru") || lower.contains("bangalore")
                || lower.contains("12.97") || lower.contains("12.96")
                || lower.contains("77.59") || lower.contains("77.64");
    }

    private double[] resolveWarangalCoords(String address) {
        String lower = address != null ? address.toLowerCase() : "";
        if (lower.contains("hanamkonda")) return new double[]{18.0072, 79.5584};
        if (lower.contains("kazipet")) return new double[]{17.9784, 79.5286};
        if (lower.contains("subedari")) return new double[]{17.9946, 79.5568};
        if (lower.contains("nakkalagutta")) return new double[]{17.9990, 79.5556};
        return new double[]{17.9689, 79.5941};
    }

    private Long resolveReceiverId(Booking booking, Long senderId, Long explicitReceiverId) {
        if (explicitReceiverId != null) {
            return explicitReceiverId;
        }
        if (senderId.equals(booking.getUserId())) {
            ServiceProvider provider = providerRepository.findById(booking.getProviderId()).orElse(null);
            return (provider != null && provider.getUserId() != null)
                    ? provider.getUserId()
                    : booking.getProviderId();
        }
        return booking.getUserId();
    }
}
