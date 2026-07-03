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
 * POST /api/v1/ai/explain-api
 *
 * Explains an API endpoint or OpenAPI spec fragment in plain English.
 * Request body:
 *   prompt   — the OpenAPI spec fragment or endpoint description
 *   context  — optional map; key "endpoint" for a specific path
 */
@RestController
@RequestMapping("/api/v1/ai/explain-api")
@RequiredArgsConstructor
public class ExplainApiController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> explain(@RequestBody @Valid AiRequest request) {
        String result = aiFeatureService.explainApi(request.prompt(), request.context());
        return ResponseEntity.ok(new AiResponse(result));
    }
}
