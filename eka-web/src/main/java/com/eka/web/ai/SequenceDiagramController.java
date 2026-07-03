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
 * POST /api/v1/ai/sequence-diagram
 *
 * Generates a Mermaid.js sequenceDiagram block for the described flow.
 * Returns only the ```mermaid sequenceDiagram ... ``` block.
 * Request body:
 *   prompt — description of the flow to diagram
 */
@RestController
@RequestMapping("/api/v1/ai/sequence-diagram")
@RequiredArgsConstructor
public class SequenceDiagramController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> generate(@RequestBody @Valid AiRequest request) {
        String result = aiFeatureService.generateSequenceDiagram(request.prompt());
        return ResponseEntity.ok(new AiResponse(result));
    }
}
