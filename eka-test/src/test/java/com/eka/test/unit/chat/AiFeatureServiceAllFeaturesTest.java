package com.eka.test.unit.chat;

import com.eka.chat.application.service.AiFeatureService;
import com.eka.common.domain.port.LlmPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class AiFeatureServiceAllFeaturesTest {
    private final LlmPort llm = (s, u) -> Flux.just("response");
    
    @Test void allFeaturesReturnNonNull() {
        var svc = new AiFeatureService(llm);
        assertNotNull(svc.generateArchitecture("test"));
        assertNotNull(svc.generateSequenceDiagram("test"));
        assertNotNull(svc.analyzeLogs("error", null));
        assertNotNull(svc.generateTests("code", null));
        assertNotNull(svc.reviewPr("title", null));
        assertNotNull(svc.compareApis("a", "b"));
        assertNotNull(svc.explainApi("spec", null));
        assertNotNull(svc.generatePostman("spec", null));
        assertNotNull(svc.summarizeRepo("repo", null));
        assertNotNull(svc.generateClient("spec", null));
    }
}
