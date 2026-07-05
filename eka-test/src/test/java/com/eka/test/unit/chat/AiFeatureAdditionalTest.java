package com.eka.test.unit.chat;

import com.eka.chat.application.service.AiFeatureService;
import com.eka.common.domain.port.LlmPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiFeatureAdditionalTest {
    private final LlmPort llm = (s, u) -> Flux.just("mock response");

    @Test void explainApiWithSpec() { assertEquals("mock response", new AiFeatureService(llm).explainApi("spec", Map.of()).blockLast()); }
    @Test void explainApiWithEndpoint() { assertEquals("mock response", new AiFeatureService(llm).explainApi("spec", Map.of("endpoint", "/api")).blockLast()); }
    @Test void generatePostmanWithUrl() { assertEquals("mock response", new AiFeatureService(llm).generatePostman("spec", Map.of("baseUrl", "https://x.com")).blockLast()); }
    @Test void generatePostmanNullCtx() { assertEquals("mock response", new AiFeatureService(llm).generatePostman("spec", null).blockLast()); }
    @Test void summarizeRepo() { assertEquals("mock response", new AiFeatureService(llm).summarizeRepo("code", Map.of("repository", "org/repo")).blockLast()); }
    @Test void summarizeRepoNullCtx() { assertEquals("mock response", new AiFeatureService(llm).summarizeRepo("code", null).blockLast()); }
    @Test void analyzeLogsNullCtx() { assertEquals("mock response", new AiFeatureService(llm).analyzeLogs("error", null).blockLast()); }
    @Test void generateTestsNullCtx() { assertEquals("mock response", new AiFeatureService(llm).generateTests("code", null).blockLast()); }
    @Test void generateClientNullCtx() { assertEquals("mock response", new AiFeatureService(llm).generateClient("spec", null).blockLast()); }
    @Test void generateClientWithLang() { assertEquals("mock response", new AiFeatureService(llm).generateClient("spec", Map.of("language", "python")).blockLast()); }
    @Test void reviewPrNullDiff() { assertEquals("mock response", new AiFeatureService(llm).reviewPr("fix", null).blockLast()); }
    @Test void sequenceDiagram() { assertEquals("mock response", new AiFeatureService(llm).generateSequenceDiagram("flow").blockLast()); }
}
