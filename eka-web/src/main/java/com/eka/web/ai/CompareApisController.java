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
@RequestMapping("/api/v1/ai/compare-apis")
@RequiredArgsConstructor
public class CompareApisController {

    private final AiFeatureService aiFeatureService;

    @PostMapping
    public ResponseEntity<AiResponse> compare(@RequestBody @Valid AiRequest request) {
        String specA = request.prompt();
        String specB = request.context() != null ? request.context().get("specB") : "";
        String result = aiFeatureService.compareApis(specA, specB);
        return ResponseEntity.ok(new AiResponse(result));
    }
}
