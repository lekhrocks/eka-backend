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
 * POST /api/v1/ai/summarize-repo
 *
 * Summarises a repository — what it does, key components, data flows,
 * external dependencies, and notable patterns.
 * Request body:
 *   prompt   — repo structure / key file contents / README
 *   context  — optional map; key "repository" for the repo name/URL
 */
@RestController
@RequestMapping("/api/v1/ai/summarize-repo")
@RequiredArgsConstructor
public class SummarizeRepoController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> summarize(@RequestBody @Valid AiRequest request) {
        String result = aiFeatureService.summarizeRepo(request.prompt(), request.context());
        return ResponseEntity.ok(new AiResponse(result));
    }
}
