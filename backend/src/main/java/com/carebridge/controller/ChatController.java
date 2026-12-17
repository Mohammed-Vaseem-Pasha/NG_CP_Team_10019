package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.ChatMessageRequest;
import com.carebridge.model.ChatMessage;
import com.carebridge.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for booking-linked User-Provider chat and location sharing.
 */
@RestController
@RequestMapping("/api/chat")
@Tag(name = "Chat & Location Module", description = "Booking-linked user and provider messaging plus map location sharing")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @Operation(summary = "Send chat message", description = "Sends and saves a chat message linked to a booking")
    @PostMapping("/send")
    public ResponseEntity<ApiResponse<ChatMessage>> sendMessage(@Valid @RequestBody ChatMessageRequest request) {
        ChatMessage saved = chatService.sendMessage(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Message sent", saved));
    }

    @Operation(summary = "Get booking chat history", description = "Fetches all chat messages linked to a booking ID")
    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<ApiResponse<List<ChatMessage>>> getBookingMessages(@PathVariable Long bookingId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Chat messages fetched",
                chatService.getMessagesForBooking(bookingId)
        ));
    }

    @Operation(summary = "Mark booking messages read", description = "Marks received messages on a booking as READ")
    @PatchMapping("/booking/{bookingId}/read")
    public ResponseEntity<ApiResponse<List<ChatMessage>>> markRead(
            @PathVariable Long bookingId,
            @RequestParam(required = false) Long readerId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Messages marked as read",
                chatService.markBookingMessagesRead(bookingId, readerId)
        ));
    }

    @Operation(summary = "Get customer location for booking", description = "Returns customer address, coordinates, and Google Maps link")
    @GetMapping("/booking/{bookingId}/location")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBookingLocation(@PathVariable Long bookingId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Location details fetched",
                chatService.getCustomerLocationForBooking(bookingId)
        ));
    }
}
