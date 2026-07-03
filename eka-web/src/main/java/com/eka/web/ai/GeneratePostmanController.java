package com.eka.web.ai;

import com.eka.chat.application.service.AiFeatureService;
import com.eka.common.application.dto.AiRequest;
import com.eka.common.application.dto.AiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/ai/generate-postman
 *
 * Generates a Postman Collection v2.1 JSON from an API specification.
 * Request body:
 *   prompt   — the OpenAPI spec or endpoint list
 *   context  — optional map; key "baseUrl" overrides the collection server URL
 */
@RestController
@RequestMapping("/api/v1/ai/generate-postman")
@RequiredArgsConstructor
public class GeneratePostmanController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> generate(@RequestBody @Valid AiRequest request) {
        String result = aiFeatureService.generatePostman(request.prompt(), request.context());
        return ResponseEntity.ok(new AiResponse(result));
    }
}
