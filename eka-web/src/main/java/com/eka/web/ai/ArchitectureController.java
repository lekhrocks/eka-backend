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

@RestController
@RequestMapping("/api/v1/ai/architecture")
@RequiredArgsConstructor
public class ArchitectureController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> query(@RequestBody @Valid AiRequest request) {
        String result = aiFeatureService.generateArchitecture(request.prompt());
        return ResponseEntity.ok(new AiResponse(result));
    }
}
