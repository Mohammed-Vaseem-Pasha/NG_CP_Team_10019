package com.carebridge.controller;

import com.carebridge.dto.ApiResponse;
import com.carebridge.dto.IntentResponse;
import com.carebridge.dto.VoiceSupportRequest;
import com.carebridge.dto.VoiceSupportResponse;
import com.carebridge.service.VoiceProblemDetectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST endpoints for CareBridge AI Voice Support intent classification and nearby provider recommendation.
 */
@RestController
@RequestMapping("/api/voice-support")
@Tag(name = "AI Assistant & Voice Support Module", description = "Multilingual intent classification (English/Hindi/Telugu) and nearby provider matching")
public class VoiceSupportController {

    private final VoiceProblemDetectionService voiceProblemDetectionService;

    public VoiceSupportController(VoiceProblemDetectionService voiceProblemDetectionService) {
        this.voiceProblemDetectionService = voiceProblemDetectionService;
    }

    @Operation(
            summary = "Classify user voice/text intent",
            description = "Detects language (English, Hindi, Telugu), intent, serviceType, confidence, and localized response or clarification prompt"
    )
    @PostMapping("/classify")
    public ResponseEntity<ApiResponse<IntentResponse>> classifyIntent(
            @Valid @RequestBody VoiceSupportRequest request
    ) {
        IntentResponse intentResponse = voiceProblemDetectionService.classifyIntent(request.getSpokenText());
        return ResponseEntity.ok(ApiResponse.ok("Intent classified successfully", intentResponse));
    }

    @Operation(
            summary = "Analyze problem and match nearby providers",
            description = "Runs language detection, intent classification, service extraction, and returns matching nearby providers (or clarification question when confidence is low)"
    )
    @PostMapping("/analyze")
    public ResponseEntity<ApiResponse<VoiceSupportResponse>> analyzeProblem(
            @Valid @RequestBody VoiceSupportRequest request
    ) {
        VoiceSupportResponse result = voiceProblemDetectionService.analyzeAndRecommend(request);
        return ResponseEntity.ok(ApiResponse.ok(result.getResponseMessage(), result));
    }
}
